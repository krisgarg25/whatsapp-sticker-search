package app.stickerfind

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import android.util.Log
import app.stickerfind.data.Repo
import app.stickerfind.data.Sticker
import app.stickerfind.index.Indexer
import app.stickerfind.ml.GifEncoder
import app.stickerfind.ml.WebpFrames
import app.stickerfind.ml.WebpWriter
import app.stickerfind.sound.StickerArt
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Gets a sticker out of the app: staged where another app may read it, in a form that app will take. */
object Outbox {
    /** WhatsApp only treats a WebP handed to its message box as a sticker (not a photo) under this type. */
    const val WA_STICKER = "image/webp.wasticker"
    const val GIF = "image/gif"
    private const val TAG = "StickerSend"
    private const val DIR = "send/sticker"
    private const val FIT_DIR = "send/fit"
    private const val FINE_FILE = "send/fine.txt"
    private const val DAY_MS = 24 * 60 * 60 * 1000L
    private const val GIF_SIDE = 384

    /** How a sound sticker is sent: untouched, so WhatsApp recognises it and puts its sound back. */
    const val SOUND_NOTE = "original file, a sound sticker, sent untouched so WhatsApp can add its sound"
    private const val GIF_FRAMES = 60
    private val MIME_BY_EXT = mapOf(
        "webp" to "image/webp",
        "png" to "image/png",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "gif" to GIF,
    )

    /** A sticker ready to hand over: where to read it, what it is being offered as, and what was done to it. */
    class Parcel(val uri: Uri, val mime: String, val file: File, val note: String)

    /** The file to send as a WhatsApp sticker, and a few words on how it differs from the original. */
    private class Fitted(val file: File, val note: String)

    /**
     * The forms to try, best first, for a sticker of [plain] type. Still stickers go under
     * WhatsApp's sticker type. Animated ones go under it too by default, so WhatsApp takes them as
     * a sticker with no GIF preview or "send as" question; GIF and the plain image stay as fallbacks.
     * A sound sticker always goes as a sticker first, whatever the setting: as a GIF it would lose
     * its sound for certain.
     */
    fun formsFor(animated: Boolean, animatedAs: String, plain: String, sound: Boolean = false): List<String> =
        if (sound) {
            listOf(WA_STICKER, plain, GIF)
        } else if (animated) {
            when (animatedAs) {
                Prefs.AS_GIF -> listOf(GIF, WA_STICKER, plain)
                Prefs.AS_WEBP -> listOf(plain, WA_STICKER, GIF)
                else -> listOf(WA_STICKER, plain, GIF)
            }
        } else {
            listOf(WA_STICKER, plain, "image/png")
        }.distinct()

    /**
     * Picks the best form of [s] that a box accepting [accepted] will take, converting if needed.
     * Null if it takes none. Does file work, so call off the main thread.
     */
    fun prepare(ctx: Context, s: Sticker, accepted: Array<String>, targetPackage: String?): Parcel? {
        val file = stage(ctx, s)
        val plain = plainMime(file)
        val stickerTypeOk = plain in STILL_TYPES &&
            (targetPackage?.startsWith("com.whatsapp") == true || WA_STICKER in accepted)
        for (form in formsFor(s.animated, Prefs.animatedAs(ctx), plain, s.hasSound)) {
            if (form == WA_STICKER && !stickerTypeOk) continue
            if (accepted.none { ClipDescription.compareMimeTypes(form, it) }) continue
            // A conversion that fails just means trying the next form, not failing the send.
            var note = "original file"
            val out = try {
                when (form) {
                    WA_STICKER -> fitted(ctx, s, file).also { note = it.note }.file
                    plain -> file
                    GIF -> gif(ctx, s, file).also { note = "made into a GIF" }
                    else -> png(ctx, s, file).also { note = "made into a PNG" }
                }
            } catch (e: Exception) {
                null
            } ?: continue
            Log.i(TAG, "${s.name} as $form ($note): ${describe(out)}")
            if (out != file && form == WA_STICKER) Repo.sent(s, out.readBytes())
            return Parcel(uri(ctx, out), form, out, note)
        }
        return null
    }

    /**
     * The sticker as WhatsApp will accept it: the original where that already keeps to its rules,
     * otherwise a fitted copy (see [StickerFit]), which is kept so the next send is instant.
     */
    private fun fitted(ctx: Context, s: Sticker, original: File, gentle: Boolean = false): Fitted {
        val webp = original.extension.lowercase() == "webp"
        // A PNG or JPEG only counts as a sticker once it is a WebP, whatever the fitting switch says.
        if (webp && !Prefs.fit(ctx) || plainMime(original) !in STILL_TYPES) return Fitted(original, "original file")
        // WhatsApp finds a sound sticker's sound by the fingerprint of the file, so changing a single
        // byte would make it arrive silent. WhatsApp made these itself, to its own rules.
        if (s.hasSound) return Fitted(original, SOUND_NOTE)
        val enlarge = Prefs.enlargeSmall(ctx)
        // One at a time per sticker: a send must not start the same work a warm-up is halfway through.
        synchronized(locks.getOrPut(s.id) { Any() }) {
            val out = fitFile(ctx, s, enlarge)
            if (out.length() > 0 && out.lastModified() >= s.modified) {
                out.setLastModified(System.currentTimeMillis())
                return Fitted(out, "fitted for WhatsApp")
            }
            val fit = if (webp) StickerFit.fit(original.readBytes(), enlarge, gentle) else StickerFit.fromPicture(original.readBytes())
            return when (fit) {
                StickerFit.Fit.AsIs -> Fitted(original, "original file, already fits")
                is StickerFit.Fit.Failed -> Fitted(original, "original file, couldn't be fitted (${fit.why})")
                is StickerFit.Fit.Made -> {
                    val tmp = File(out.path + ".tmp")
                    tmp.writeBytes(fit.bytes)
                    out.delete()
                    if (tmp.renameTo(out)) Fitted(out, fit.how) else Fitted(original, "original file")
                }
            }
        }
    }

    private val STILL_TYPES = setOf("image/webp", "image/png", "image/jpeg")

    /** The sticker as a file another app may read, brought within WhatsApp's rules. Call off the main thread. */
    fun forSharing(ctx: Context, s: Sticker): Uri = uri(ctx, fitted(ctx, s, stage(ctx, s)).file)

    /**
     * The sticker within WhatsApp's rules for a pack, or null if it can't be brought there. A
     * WhatsApp sound sticker comes without its sound: that stays inside WhatsApp.
     */
    fun forPack(ctx: Context, s: Sticker): ByteArray? {
        val file = stage(ctx, s)
        val ready = if (s.hasSound || !Prefs.fit(ctx)) {
            when (val fit = if (file.extension.lowercase() == "webp") StickerFit.fit(file.readBytes(), enlarge = true) else StickerFit.fromPicture(file.readBytes())) {
                StickerFit.Fit.AsIs -> file.readBytes()
                is StickerFit.Fit.Made -> fit.bytes
                is StickerFit.Fit.Failed -> return null
            }
        } else {
            fitted(ctx, s, file).file.readBytes()
        }
        // An animation of a single frame belongs in neither kind of pack.
        val bytes = StickerArt.settled(ready)
        if (WebpFrames.isAnimated(bytes) || bytes.size <= WebpWriter.MAX_STILL_BYTES) return bytes
        // Fine for sending, but a pack takes no still over 100 KB.
        return (StickerFit.fromPicture(bytes) as? StickerFit.Fit.Made)?.bytes
    }

    private val locks = ConcurrentHashMap<Long, Any>()

    /** Tells the library of resized copies made before it kept track of them, so WhatsApp's copies of those are known too. True if there were any. */
    fun noteFitted(ctx: Context): Boolean {
        val known = Repo.sentFrom()
        var any = false
        val byId = Repo.everything.associateBy { it.id }
        for (f in File(ctx.cacheDir, FIT_DIR).listFiles().orEmpty()) {
            val id = Regex("^sticker(\\d+)(-exact)?\\.webp$").find(f.name)?.groupValues?.get(1)?.toLongOrNull() ?: continue
            if (id in known) continue
            val s = byId[id] ?: continue
            try {
                Repo.sent(s, f.readBytes())
                any = true
            } catch (e: Exception) {
                // Gone since, or half written; it is noted when it is sent.
            }
        }
        return any
    }

    private fun fitFile(ctx: Context, s: Sticker, enlarge: Boolean) =
        File(File(ctx.cacheDir, FIT_DIR).apply { mkdirs() }, "sticker${s.id}${if (enlarge) "" else "-exact"}.webp")

    private val warmer = Executors.newSingleThreadExecutor { r ->
        Thread(r, "sticker-warm").apply { priority = Thread.MIN_PRIORITY }
    }

    /** Starts getting [s] ready as soon as it is picked, so it is waiting by the time it's wanted. */
    fun warm(ctx: Context, s: Sticker) {
        val app = ctx.applicationContext
        warmer.execute {
            try {
                fitted(app, s, stage(app, s))
            } catch (e: Exception) {
                // The send itself will try again and report what went wrong.
            }
        }
    }

    /** How a run of [prepareAll] went. */
    class Prepared(val total: Int, val fine: Int, val fitted: Int, val failed: Int)

    private val preparing = AtomicBoolean(false)

    /**
     * Fits every sticker that needs it, so none is slow the first time it is sent. Returns null if
     * a run is already going. Does a lot of file and picture work: call off the main thread.
     * [gentle] is for running unasked: one sticker at a time on a background-priority thread,
     * stopping whenever the user is doing something or stickers are still being read.
     */
    fun prepareAll(ctx: Context, gentle: Boolean = false, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): Prepared? {
        if (!preparing.compareAndSet(false, true)) return null
        try {
            val app = ctx.applicationContext
            val enlarge = Prefs.enlargeSmall(app)
            val all = Repo.all.filter { it.name.substringAfterLast('.', "webp").lowercase() == "webp" }
            val known = fineList(app)
            val knownBefore = known.size
            var fine = 0
            var made = 0
            var failed = 0
            for ((i, s) in all.withIndex()) {
                onProgress(i, all.size)
                if (gentle) {
                    waitForQuiet()
                    // Unasked-for work stops at the first sign of heat or a low battery; the next run carries on.
                    if (!comfortable(app)) break
                }
                if (s.hasSound || fineKey(s) in known) {
                    fine++
                    continue
                }
                val out = fitFile(app, s, enlarge)
                if (out.length() > 0 && out.lastModified() >= s.modified) {
                    made++
                    continue
                }
                val started = android.os.SystemClock.elapsedRealtime()
                try {
                    // Checked from the bytes, so stickers that already fit are never copied anywhere.
                    if (WebpWriter.check(read(app, s)).ok) {
                        fine++
                        // Remembered, so the next run doesn't read every one of them all over again.
                        known.add(fineKey(s))
                        continue
                    }
                    if (fitted(app, s, stage(app, s), gentle).file == out) made++ else failed++
                } catch (e: Exception) {
                    failed++
                }
                // Fitting an animation is heavy; resting as long as it took keeps the phone cool.
                if (gentle) Thread.sleep((android.os.SystemClock.elapsedRealtime() - started).coerceIn(50, 2_000))
            }
            if (known.size != knownBefore) saveFineList(app, known)
            onProgress(all.size, all.size)
            Log.i(TAG, "prepared ${all.size}: $fine fine, $made fitted, $failed failed")
            return Prepared(all.size, fine, made, failed)
        } finally {
            preparing.set(false)
        }
    }

    /** [prepareAll] quietly in the background, if the user hasn't turned that off. */
    fun prepareQuietly(ctx: Context) {
        val app = ctx.applicationContext
        if (!Prefs.fit(app) || !Prefs.prepareAhead(app) || preparing.get()) return
        // Its own thread: a whole library takes minutes, and a just-picked sticker mustn't queue behind it.
        Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            prepareAll(app, gentle = true)
        }, "sticker-prepare").start()
    }

    private val held = java.util.concurrent.atomic.AtomicInteger(0)

    /** The sticker sheet calls this as it opens and closes; unasked-for work waits while it's up. */
    fun holdBackground(on: Boolean) {
        if (on) held.incrementAndGet() else held.updateAndGet { maxOf(0, it - 1) }
    }

    private fun waitForQuiet() {
        while (held.get() > 0 || Indexer.state.value.running) Thread.sleep(500)
    }

    private fun comfortable(ctx: Context): Boolean {
        val power = ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        if (power.currentThermalStatus >= android.os.PowerManager.THERMAL_STATUS_LIGHT || power.isPowerSaveMode) return false
        val battery = ctx.getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager
        return battery.isCharging || battery.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) !in 1 until 30
    }

    /** Stickers already known to keep to WhatsApp's rules, as "id:modified", so they aren't read again. */
    private fun fineList(ctx: Context): MutableSet<String> = try {
        File(ctx.cacheDir, FINE_FILE).readLines().toMutableSet()
    } catch (e: Exception) {
        HashSet()
    }

    private fun saveFineList(ctx: Context, keys: Set<String>) {
        try {
            File(ctx.cacheDir, FINE_FILE).apply { parentFile?.mkdirs() }.writeText(keys.joinToString("\n"))
        } catch (e: Exception) {
            // Only a shortcut; the next run checks them again.
        }
    }

    private fun fineKey(s: Sticker) = "${s.id}:${s.modified}"

    private fun read(ctx: Context, s: Sticker): ByteArray =
        (ctx.contentResolver.openInputStream(Uri.parse(s.uri)) ?: error("no stream")).use { it.readBytes() }

    /** How much room the fitted copies take, for the settings screen. */
    fun fittedBytes(ctx: Context): Long = File(ctx.cacheDir, FIT_DIR).listFiles()?.sumOf { it.length() } ?: 0L

    fun clearFitted(ctx: Context) {
        File(ctx.cacheDir, FIT_DIR).listFiles()?.forEach { it.delete() }
    }

    /**
     * Puts the sticker on the clipboard for pasting into a chat. A still one is offered under the
     * sticker type first and as an ordinary WebP second, so whatever does the pasting can take the
     * best one the chat box accepts. Call off the main thread.
     */
    fun copy(ctx: Context, s: Sticker) {
        val file = stage(ctx, s)
        val plain = plainMime(file)
        val asGif = try {
            if (s.animated && !s.hasSound && Prefs.animatedAs(ctx) == Prefs.AS_GIF) gif(ctx, s, file) else null
        } catch (e: Exception) {
            null
        }
        val clip = when {
            asGif != null -> ClipData(ClipDescription("Sticker", arrayOf(GIF)), ClipData.Item(uri(ctx, asGif)))
            // WhatsApp refuses a pasted sticker that isn't exactly 512 x 512, so paste the fitted one.
            plain == "image/webp" -> ClipData(ClipDescription("Sticker", arrayOf(WA_STICKER, plain)), ClipData.Item(uri(ctx, fitted(ctx, s, file).file)))
            else -> ClipData(ClipDescription("Sticker", arrayOf(plain)), ClipData.Item(uri(ctx, file)))
        }
        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
    }

    /** One line for the settings screen about what [s] is, for working out why a send went wrong. */
    fun describe(ctx: Context, s: Sticker): String = try {
        describe(stage(ctx, s))
    } catch (e: Exception) {
        "unreadable"
    }

    fun describe(file: File): String = try {
        if (file.extension.lowercase() == "webp") WebpFrames.describe(file.readBytes()) else "${file.extension.uppercase()}, ${file.length() / 1024} KB"
    } catch (e: Exception) {
        "unreadable"
    }

    /** Copies the sticker somewhere our FileProvider can lend to the chat app. */
    private fun stage(ctx: Context, s: Sticker): File {
        val ext = s.name.substringAfterLast('.', "webp").lowercase()
        val out = File(dir(ctx), "sticker${s.id}.$ext")
        if (out.length() != s.size || out.lastModified() < s.modified) {
            val input = ctx.contentResolver.openInputStream(Uri.parse(s.uri)) ?: error("no stream")
            input.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
        }
        return out
    }

    /** The animation re-made as a GIF, kept so a second send of the same sticker is instant. */
    private fun gif(ctx: Context, s: Sticker, source: File): File? {
        val out = File(dir(ctx), "sticker${s.id}.gif")
        if (out.length() > 0 && out.lastModified() >= source.lastModified()) return out
        val frames = WebpFrames.all(source.readBytes(), GIF_SIDE, GIF_FRAMES) ?: return null
        val w = frames[0].bitmap.width
        val h = frames[0].bitmap.height
        val tmp = File(dir(ctx), "sticker${s.id}.gif.tmp")
        tmp.outputStream().buffered().use { stream ->
            GifEncoder.encode(
                w,
                h,
                frames.map { f -> GifEncoder.Frame(IntArray(w * h).also { f.bitmap.getPixels(it, 0, w, 0, 0, w, h) }, f.durationMs) },
                stream,
            )
        }
        out.delete()
        return if (tmp.renameTo(out)) out else null
    }

    private fun png(ctx: Context, s: Sticker, source: File): File? {
        val out = File(dir(ctx), "sticker${s.id}.png")
        if (out.length() > 0 && out.lastModified() >= source.lastModified()) return out
        val bmp = Thumbs.decode(ctx, Uri.fromFile(source), 512) ?: return null
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return out
    }

    private fun dir(ctx: Context) = File(ctx.cacheDir, DIR).apply { mkdirs() }

    private fun uri(ctx: Context, file: File): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)

    private fun plainMime(file: File) = MIME_BY_EXT[file.extension.lowercase()] ?: "image/webp"

    fun prune(ctx: Context) {
        val now = System.currentTimeMillis()
        dir(ctx).listFiles()?.forEach { if (it.isFile && it.lastModified() < now - DAY_MS) it.delete() }
        // Videos and sounds made for sharing a sound sticker; the app that took them has its own copy.
        File(ctx.cacheDir, "send/share").listFiles()?.forEach { if (it.isFile && it.lastModified() < now - DAY_MS) it.delete() }
        // Fitted copies take real work to make, so they stay until they've gone unused for a good while.
        File(ctx.cacheDir, FIT_DIR).listFiles()?.forEach { if (it.lastModified() < now - 60 * DAY_MS) it.delete() }
    }
}
