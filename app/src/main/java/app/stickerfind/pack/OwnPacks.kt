package app.stickerfind.pack

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import app.stickerfind.Outbox
import app.stickerfind.data.Sticker
import app.stickerfind.ml.WebpFrames
import app.stickerfind.sound.StickerArt
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest

/**
 * Packs the user puts together from stickers in this app: a search, a person, or ones picked by
 * hand. Once WhatsApp has one it sits in WhatsApp's own tray, so its stickers can be sent without
 * this app, its keyboard or its helper.
 *
 * Each pack keeps its own copies, so it goes on working when the chat a sticker came from is
 * deleted.
 */
object OwnPacks {
    private const val TAG = "StickerPack"
    private const val PREFIX = "own-"
    private const val LIST = "pack.json"
    private const val TRAY_SIDE = 96

    /** How long a still picture's two identical frames last, in a pack that has to be all moving. */
    private const val STILL_MS = 6_000

    class TooFew(val usable: Int) : Exception("only $usable usable stickers")

    fun isOwn(id: String) = id.startsWith(PREFIX)

    /** The same name always means the same pack, so making it again adds to it. */
    fun idFor(name: String) = PREFIX + sha(name.trim().lowercase().toByteArray()).take(12)

    fun all(ctx: Context): List<Pack> =
        root(ctx).listFiles { f -> f.isDirectory && isOwn(f.name) }.orEmpty().sortedBy { it.lastModified() }.mapNotNull { find(ctx, it.name) }

    fun find(ctx: Context, id: String): Pack? = try {
        // The id becomes a folder name, and WhatsApp is who sends it: nothing but the form made here will do.
        if (!Regex("$PREFIX[0-9a-f]{12}").matches(id)) null else Pack.fromJson(File(folder(ctx, id), LIST).readText())
    } catch (e: Exception) {
        null
    }

    fun file(ctx: Context, id: String, file: String) = File(folder(ctx, id), file)

    fun bytes(ctx: Context, id: String): Long = folder(ctx, id).listFiles()?.sumOf { it.length() } ?: 0L

    fun delete(ctx: Context, id: String) {
        if (isOwn(id)) folder(ctx, id).deleteRecursively()
    }

    /**
     * Puts [stickers] into the pack called [name], ahead of any already in it, up to the most WhatsApp
     * takes. Slow the first time: call off the main thread. [onProgress] hears how many are done, and
     * returning false from it stops the work. Throws [TooFew] if fewer than three can be used.
     */
    @Synchronized
    fun add(ctx: Context, name: String, stickers: List<Sticker>, onProgress: (Int) -> Boolean): Pack? {
        val id = idFor(name)
        val before = find(ctx, id)
        val dir = folder(ctx, id)
        val fresh = !dir.exists()
        dir.mkdirs()
        try {
            val new = ArrayList<PackSticker>()
            for ((i, s) in stickers.take(PackRules.MAX_STICKERS).withIndex()) {
                if (!onProgress(i)) {
                    if (fresh) dir.deleteRecursively()
                    return null
                }
                try {
                    val bytes = Outbox.forPack(ctx, s) ?: continue
                    val moving = WebpFrames.isAnimated(bytes)
                    PackRules.pictureProblem(bytes, moving)?.let { error(it) }
                    val file = File(dir, "${sha(bytes).take(16)}-${if (moving) "m" else "s"}.webp")
                    if (!file.exists()) write(file, bytes)
                    val words = s.text.ifBlank { s.tags.ifBlank { s.people.ifBlank { s.about } } }.lineSequence().joinToString(" ").trim()
                    new.add(PackSticker(file.name, null, words.take(40), words.take(PackRules.MAX_ABOUT), listOf(emojiFor(s))))
                } catch (e: Exception) {
                    // One that can't be read any more mustn't keep the others out.
                    Log.w(TAG, "left out ${s.name}: ${e.message}")
                }
            }
            val listed = (new + before?.stickers.orEmpty()).distinctBy { it.picture.substringBefore('-') }.take(PackRules.MAX_STICKERS)
            if (listed.size < PackRules.MIN_STICKERS) throw TooFew(listed.size)
            // WhatsApp wants a pack all moving or all still.
            val animated = listed.any { it.picture.endsWith("-m.webp") }
            val all = if (!animated) listed else listed.mapNotNull { s ->
                try {
                    moving(dir, s)
                } catch (e: Exception) {
                    Log.w(TAG, "left out ${s.picture}: ${e.message}")
                    null
                }
            }
            if (all.size < PackRules.MIN_STICKERS) throw TooFew(all.size)
            write(File(dir, Pack.TRAY), tray(File(dir, all[0].picture).readBytes()))
            val draft = Pack(id, name.trim(), "", animated, all)
            val pack = draft.copy(version = sha(draft.toJson().toByteArray()).take(16))
            write(File(dir, LIST), pack.toJson().toByteArray())
            dir.listFiles()?.forEach { if (it.name != LIST && !pack.holds(it.name)) it.delete() }
            return pack
        } catch (e: Throwable) {
            if (fresh) dir.deleteRecursively()
            throw e
        }
    }

    /** A still one beside moving ones becomes an animation of two frames that look the same. */
    private fun moving(dir: File, s: PackSticker): PackSticker {
        if (s.picture.endsWith("-m.webp")) return s
        val file = File(dir, s.picture.replace("-s.webp", "-m.webp"))
        if (!file.exists()) {
            val bytes = Packs.moving(File(dir, s.picture).readBytes(), STILL_MS)
            PackRules.pictureProblem(bytes, animated = true)?.let { error(it) }
            write(file, bytes)
        }
        return s.copy(picture = file.name)
    }

    /** The pack's little picture in WhatsApp's tray: its first sticker. */
    private fun tray(picture: ByteArray): ByteArray {
        val src = StickerArt.firstFrame(picture) ?: BitmapFactory.decodeByteArray(picture, 0, picture.size) ?: error("can't read the first sticker")
        val out = Bitmap.createBitmap(TRAY_SIDE, TRAY_SIDE, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, null, RectF(0f, 0f, TRAY_SIDE.toFloat(), TRAY_SIDE.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    /** WhatsApp finds a pack's stickers by these. */
    private fun emojiFor(s: Sticker) = when (s.group) {
        "Animals" -> "🐾"
        "Food" -> "🍽️"
        "Kids" -> "👶"
        "Characters" -> "🦸"
        "Words" -> "💬"
        else -> "🙂"
    }

    /** Written under another name first, so WhatsApp never finds a file half there. */
    private fun write(file: File, bytes: ByteArray) {
        val tmp = File(file.path + ".tmp")
        tmp.writeBytes(bytes)
        check(tmp.renameTo(file)) { "couldn't write ${file.name}" }
    }

    private fun root(ctx: Context) = File(ctx.filesDir, "packs")

    private fun folder(ctx: Context, id: String) = File(root(ctx), id)

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
}
