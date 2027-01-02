package app.stickerfind.pack

import android.content.Context
import android.net.Uri
import android.util.Log
import app.stickerfind.R
import app.stickerfind.data.Made
import app.stickerfind.data.MadeRepo
import app.stickerfind.ml.WebpFrames
import app.stickerfind.ml.WebpWriter
import app.stickerfind.sound.AudioCodec
import app.stickerfind.sound.StickerArt
import app.stickerfind.ui.Languages
import app.stickerfind.ui.title
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors

/**
 * The sticker packs this app offers WhatsApp: the ready-made ones that ship with it, and "My
 * sounds", which holds the sound stickers made here and follows them as they are added, renamed
 * and deleted. WhatsApp reads them through [PackProvider], but only when it is handed one.
 */
object Packs {
    const val MINE = "my-sounds"
    const val NEW_YEAR = "new-year"
    const val EVERYDAY = "everyday"
    const val DESI = "desi-memes"
    const val OFFICE = "office-memes"
    const val YAARI = "yaari-memes"

    /** The talking photo memes in each language (tools/app_memes.py). Hinglish has the desi ones. */
    private const val FUNNY = "funny-"
    val FUNNY_LANGUAGES = listOf("en", "hi", "bn", "mr", "ta", "ur", "ar", "id", "es", "pt", "tr", "fr", "de", "it", "ru")

    /** The desi memes and their two companions, in Hinglish. */
    private val HINGLISH = listOf(DESI, OFFICE, YAARI)

    /** Every pack that ships with the app. */
    val SHIPPED = listOf(NEW_YEAR) + HINGLISH + EVERYDAY + FUNNY_LANGUAGES.map { FUNNY + it }

    /**
     * The packs to show someone who reads [tongues] (most used first; see ui/Finder.kt), in order:
     * New Year's while it is on, then memes in their own languages, the ones without words, and
     * those in English. Nobody is shown fifteen languages they don't read.
     */
    fun shownTo(tongues: List<String>, newYear: Boolean): List<String> {
        val out = LinkedHashSet<String>()
        if (newYear) out.add(NEW_YEAR)
        val own = tongues.filter { it != "en" }
        for (t in own.ifEmpty { listOf("en") }) if (t == Languages.HINGLISH) out.addAll(HINGLISH) else if (t in FUNNY_LANGUAGES) out.add(FUNNY + t)
        // English alongside Hinglish: an Indian phone in English gets both, the desi ones first.
        out.add(EVERYDAY)
        out.add(FUNNY + "en")
        return out.toList()
    }

    /** These start closed for people who have ads on; see [PackLock]. */
    val CLOSED_AT_FIRST = setOf(OFFICE, YAARI)

    private const val TAG = "StickerPack"
    private const val ASSETS = "packs"

    /** Files WhatsApp may still be reading from the version before are left this long. */
    private const val KEEP_OLD_MS = 60 * 60_000L

    private val worker = Executors.newSingleThreadExecutor()

    @Volatile
    private var shipped: Map<String, Pack> = emptyMap()

    /** A pack that ships with the app. */
    fun ready(ctx: Context, id: String): Pack? {
        shipped[id]?.let { return it }
        val pack = try {
            ctx.assets.open("$ASSETS/$id/pack.json").use { Pack.fromJson(String(it.readBytes(), Charsets.UTF_8)) }
        } catch (e: Exception) {
            null
        } ?: return null
        shipped = shipped + (id to pack)
        return pack
    }

    /** The memes in other languages borrow the sounds of the desi ones, which are in the app already. */
    fun assetPath(id: String, file: String): String {
        val folder = if (id.startsWith(FUNNY) && file.endsWith(".opus")) SOUND_HOMES.getValue(file.removeSuffix(".opus")) else id
        return if (file == Pack.TRAY) "$ASSETS/$file" else "$ASSETS/$folder/$file"
    }

    private val SOUND_HOMES = mapOf(
        "aayein" to DESI, "nahiii" to DESI, "main-chala" to DESI, "kaun-hai-tu" to DESI, "phir-se-bol" to DESI,
        "mujhe-kya" to DESI, "uth-jaa" to DESI, "monday" to OFFICE, "neend" to OFFICE, "jaan-hai-tu" to YAARI,
    )

    /** "My sounds" as last put together, or null if it never has been. */
    fun mine(ctx: Context): Pack? = try {
        Pack.fromJson(File(folder(ctx), LIST).readText())
    } catch (e: Exception) {
        null
    }

    fun mineFile(ctx: Context, file: String) = File(folder(ctx), file)

    /**
     * The pack WhatsApp is asking for. "My sounds" is put together afresh if it isn't there: after the
     * app's data has been cleared, WhatsApp still has the pack and may go on asking about it.
     */
    fun find(ctx: Context, id: String): Pack? {
        if (OwnPacks.isOwn(id)) return OwnPacks.find(ctx, id)
        if (id != MINE) return ready(ctx, id)
        return mine(ctx) ?: try {
            build(ctx.applicationContext)
        } catch (e: Exception) {
            Log.w(TAG, "couldn't put the pack together", e)
            null
        }
    }

    fun all(ctx: Context): List<Pack> = listOfNotNull(mine(ctx)) + SHIPPED.mapNotNull { ready(ctx, it) } + OwnPacks.all(ctx)

    /**
     * Puts "My sounds" together from the sound stickers made here, newest first. Blocks while it
     * works. Throws if a sticker can't be brought within WhatsApp's rules, rather than offering a
     * pack that would be refused.
     */
    @Synchronized
    fun build(ctx: Context): Pack {
        MadeRepo.init(ctx)
        val dir = folder(ctx).apply { mkdirs() }
        val stickers = ArrayList<PackSticker>()
        for (m in MadeRepo.all.take(PackRules.MAX_STICKERS)) {
            try {
                stickers.add(prepare(ctx, dir, m))
            } catch (e: Exception) {
                // One that can't be read any more mustn't keep the others out. The screens say so: see [holds].
                Log.w(TAG, "left out ${m.id}", e)
                PackLog.add("left out ${m.id}: ${e.message}")
            }
        }
        mineIds = stickers.mapNotNull { it.picture.substringBefore('-').toLongOrNull() }.toSet()
        // WhatsApp takes no pack of fewer than three, so ready-made ones keep the first ones company.
        ready(ctx, EVERYDAY)?.stickers.orEmpty().take(PackRules.MIN_STICKERS - stickers.size).forEach {
            stickers.add(companion(ctx, dir, it))
        }
        val name = Languages.speaking(ctx).getString(R.string.pack_mine)
        val draft = Pack(MINE, name, "", animated = true, stickers = stickers)
        val pack = draft.copy(version = sha(draft.toJson().toByteArray()).take(16))
        val list = File(dir, LIST)
        val tmp = File(dir, "$LIST.tmp")
        tmp.writeText(pack.toJson())
        check(tmp.renameTo(list)) { "couldn't write the pack" }
        dir.listFiles()?.forEach { f ->
            if (f.name != LIST && !pack.holds(f.name) && System.currentTimeMillis() - f.lastModified() > KEEP_OLD_MS) f.delete()
        }
        return pack
    }

    /** Makes every file of "My sounds" afresh from the stickers themselves, after one turned out to be damaged. */
    @Synchronized
    fun rebuild(ctx: Context): Pack {
        folder(ctx).listFiles()?.forEach { if (it.name.endsWith(".webp") || it.name.endsWith(".opus")) it.delete() }
        return build(ctx)
    }

    /** The stickers made here have changed; if WhatsApp has been given the pack, bring it up to date. */
    fun refresh(ctx: Context) {
        val app = ctx.applicationContext
        worker.execute {
            if (mine(app) == null) return@execute
            try {
                build(app)
                app.contentResolver.notifyChange(Uri.parse("content://${PackProvider.authority(app)}/metadata"), null)
            } catch (e: Exception) {
                Log.w(TAG, "couldn't bring the pack up to date", e)
            }
        }
    }

    /** The stickers made here that are in "My sounds" as it was last put together; null if it hasn't been since the app started. */
    @Volatile
    private var mineIds: Set<Long>? = null

    /** Whether [m] is in "My sounds". Not if it couldn't be used, or if there are more than fit. */
    fun holds(m: Made) = mineIds?.contains(m.id) != false

    /** How many of [pack]'s stickers are only there to make up WhatsApp's minimum of three. */
    fun companions(pack: Pack) = pack.stickers.count { it.picture.startsWith(COMPANION) }

    // ---- putting the files in place ----

    private fun prepare(ctx: Context, dir: File, m: Made): PackSticker {
        val picture = File(m.picture).readBytes()
        val sound = File(m.sound)
        // The names say what is inside, so an unchanged sticker is never encoded twice.
        val key = sha(picture + sound.readBytes() + FORMAT).take(12)
        val webp = File(dir, "${m.id}-$key.webp")
        val opus = File(dir, "${m.id}-$key.opus")
        if (!opus.exists()) {
            val pcm = AudioCodec.decode(ctx, Uri.fromFile(sound), PackRules.MAX_SOUND_MS.toInt())
            val bytes = AudioCodec.encodeOpus(pcm)
            PackRules.soundProblem(bytes)?.let { error(it) }
            write(opus, bytes)
        }
        if (!webp.exists()) write(webp, checked(moving(picture, m.durationMs)))
        val label = m.name.trim().take(PackRules.MAX_ABOUT)
        val called = m.title(Languages.speaking(ctx))
        return PackSticker(webp.name, opus.name, called, label.ifEmpty { called }, listOf("🔊", "🎵"), m.durationMs)
    }

    private fun companion(ctx: Context, dir: File, s: PackSticker): PackSticker {
        val webp = File(dir, COMPANION + s.picture)
        val opus = File(dir, COMPANION + s.sound)
        if (!webp.exists()) write(webp, checked(moving(asset(ctx, EVERYDAY, s.picture), s.ms)))
        if (!opus.exists()) write(opus, asset(ctx, EVERYDAY, s.sound!!))
        return s.copy(picture = webp.name, sound = opus.name)
    }

    /**
     * [picture] as a moving sticker. The whole pack has to be moving for moving ones to be in it, so
     * a still one becomes an animation of two frames that look the same, as long as its sound.
     */
    fun moving(picture: ByteArray, soundMs: Int): ByteArray {
        if (WebpFrames.moves(picture)) return picture
        val data = WebpWriter.frameData(if (WebpFrames.isAnimated(picture)) StickerArt.settled(picture) else picture) ?: error("can't read the picture")
        val each = soundMs.coerceIn(1_000, WebpWriter.MAX_TOTAL_MS) / 2
        val exif = WebpWriter.chunk(picture, "EXIF")
        return WebpWriter.assemble(WebpWriter.SIDE, WebpWriter.SIDE, listOf(WebpWriter.Frame(data, each), WebpWriter.Frame(data, each)), exif)
    }

    private fun checked(picture: ByteArray): ByteArray {
        PackRules.pictureProblem(picture, animated = true)?.let { error(it) }
        return picture
    }

    private fun asset(ctx: Context, id: String, file: String) = ctx.assets.open(assetPath(id, file)).use { it.readBytes() }

    /** Written under another name first, so WhatsApp never finds a file half there. */
    private fun write(file: File, bytes: ByteArray) {
        val tmp = File(file.path + ".tmp")
        tmp.writeBytes(bytes)
        check(tmp.renameTo(file)) { "couldn't write ${file.name}" }
    }

    private fun folder(ctx: Context) = File(ctx.filesDir, "packs/$MINE")

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    private const val LIST = "pack.json"
    private const val COMPANION = "ready-"

    /** Raise this whenever the way files are written changes, so ones already on the phone are made afresh. */
    private const val FORMAT: Byte = 2
}
