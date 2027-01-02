package app.stickerfind.ml

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import java.io.ByteArrayOutputStream

/**
 * Reads individual frames out of an animated WebP. Android will play one but won't hand over
 * frame N, and a sticker's words often only appear a few frames in.
 */
object WebpFrames {
    private const val MAX_FRAMES = 150

    /** Stickers are 512 wide. Replaying an animation takes its whole canvas in memory, so one far bigger isn't tried. */
    private const val MAX_SIDE = 2048

    class Info(val width: Int, val height: Int, val frames: Int, val durationMs: Int)

    internal class Frame(
        val x: Int,
        val y: Int,
        val w: Int,
        val h: Int,
        val durationMs: Int,
        val blend: Boolean,
        val clearAfter: Boolean,
        val dataStart: Int,
        val dataLength: Int,
    )

    internal class Parsed(val width: Int, val height: Int, val frames: List<Frame>)

    fun isAnimated(b: ByteArray): Boolean =
        b.size > 21 && tag(b, 0) == "RIFF" && tag(b, 8) == "WEBP" && tag(b, 12) == "VP8X" && (b[20].toInt() and 0x02) != 0

    /**
     * Whether anything moves. Not the same as [isAnimated]: WhatsApp and other makers save many a still
     * picture as an animation of one frame (more than a third of the stickers on the phone this was
     * found on), and WhatsApp takes those neither as still nor as moving in a pack.
     */
    fun moves(b: ByteArray): Boolean = (parse(b)?.frames?.size ?: 0) > 1

    /** An animation of one frame as the plain picture it is, or null if [b] isn't one or its frame doesn't fill it. */
    fun asStill(b: ByteArray): ByteArray? {
        val p = parse(b) ?: return null
        val f = p.frames.singleOrNull() ?: return null
        if (f.x != 0 || f.y != 0 || f.w != p.width || f.h != p.height) return null
        return WebpWriter.replaceExif(standalone(b, f), WebpWriter.chunk(b, "EXIF"))
    }

    fun info(b: ByteArray): Info? = parse(b)?.let { p ->
        Info(p.width, p.height, p.frames.size, p.frames.sumOf { it.durationMs })
    }

    /**
     * A one-line account of a WebP file for diagnostics: its size, whether it moves, and which
     * chunks it carries (EXIF is where sticker-pack details live).
     */
    fun describe(b: ByteArray): String {
        if (b.size < 16 || tag(b, 0) != "RIFF" || tag(b, 8) != "WEBP") return "not WebP, ${b.size / 1024} KB"
        val chunks = LinkedHashMap<String, Int>()
        var width = 0
        var height = 0
        var pos = 12
        while (pos + 8 <= b.size) {
            val name = tag(b, pos)
            val length = u32(b, pos + 4)
            if (length < 0) break
            if (name == "VP8X" && pos + 18 <= b.size) {
                width = 1 + u24(b, pos + 12)
                height = 1 + u24(b, pos + 15)
            }
            chunks[name] = (chunks[name] ?: 0) + 1
            if (length > b.size - pos - 8) break
            pos += 8 + length + (length and 1)
        }
        val size = if (width > 0) "${width}x$height, " else ""
        val motion = info(b)?.let { "${it.frames} frames over ${it.durationMs} ms, " } ?: "still, "
        val list = chunks.entries.joinToString(" ") { (k, n) -> if (n > 1) "${k.trim()}x$n" else k.trim() }
        return "$size$motion${b.size / 1024} KB, chunks: $list"
    }

    /** The first, middle and last frames as they would appear on screen, or null if this isn't an animation we can read. */
    fun sample(b: ByteArray): List<Bitmap>? {
        val out = ArrayList<Bitmap>()
        // If a later frame can't be decoded, whatever was read before it is still worth having.
        replay(b) { i, total, screen, _ ->
            if (i == 0 || i == total / 2 || i == total - 1) out.add(screen.copy(Bitmap.Config.ARGB_8888, false))
        }
        return out.ifEmpty { null }
    }

    /** One frame of the animation at the size asked for, and how long it stays up. */
    class Still(val bitmap: Bitmap, val durationMs: Int)

    /**
     * Every frame as shown on screen, scaled so the longer side is [maxSide]. Long animations are
     * thinned to [maxFrames] by dropping frames evenly and giving their time to the ones kept.
     */
    fun all(b: ByteArray, maxSide: Int, maxFrames: Int): List<Still>? {
        val parsed = parse(b) ?: return null
        val scale = minOf(1f, maxSide.toFloat() / maxOf(parsed.width, parsed.height))
        val w = (parsed.width * scale).toInt().coerceAtLeast(1)
        val h = (parsed.height * scale).toInt().coerceAtLeast(1)
        val total = minOf(parsed.frames.size, MAX_FRAMES)
        val keepEvery = (total + maxFrames - 1) / maxFrames
        val out = ArrayList<Still>()
        var owed = 0
        val ok = replay(b) { i, _, screen, duration ->
            owed += duration
            if (i % keepEvery == keepEvery - 1 || i == total - 1) {
                out.add(Still(Bitmap.createScaledBitmap(screen, w, h, true), owed))
                owed = 0
            }
        }
        return if (ok && out.isNotEmpty()) out else null
    }

    /** Plays the animation through once, calling [onFrame] with the screen as it stands after each frame. */
    fun replay(b: ByteArray, onFrame: (index: Int, total: Int, screen: Bitmap, durationMs: Int) -> Unit): Boolean {
        val parsed = parse(b) ?: return false
        val frames = parsed.frames.take(MAX_FRAMES)
        if (frames.isEmpty()) return false

        val screen = Bitmap.createBitmap(parsed.width, parsed.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(screen)
        val erase = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
        var previous: Frame? = null
        for ((i, f) in frames.withIndex()) {
            // Each frame is a patch drawn over what's already there, so they have to be replayed in order.
            previous?.let { if (it.clearAfter) canvas.drawRect(it.x.toFloat(), it.y.toFloat(), (it.x + it.w).toFloat(), (it.y + it.h).toFloat(), erase) }
            val bytes = standalone(b, f)
            val patch = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return false
            if (!f.blend) canvas.drawRect(f.x.toFloat(), f.y.toFloat(), (f.x + f.w).toFloat(), (f.y + f.h).toFloat(), erase)
            canvas.drawBitmap(patch, f.x.toFloat(), f.y.toFloat(), null)
            patch.recycle()
            onFrame(i, frames.size, screen, f.durationMs)
            previous = f
        }
        return true
    }

    internal fun parse(b: ByteArray): Parsed? {
        if (!isAnimated(b)) return null
        var width = 0
        var height = 0
        val frames = ArrayList<Frame>()
        var pos = 12
        while (pos + 8 <= b.size) {
            val name = tag(b, pos)
            val length = u32(b, pos + 4)
            val body = pos + 8
            if (length < 0 || length > b.size - body) break
            when (name) {
                "VP8X" -> if (length >= 10) {
                    width = 1 + u24(b, body + 4)
                    height = 1 + u24(b, body + 7)
                }
                "ANMF" -> if (length >= 16) {
                    val flags = b[body + 15].toInt()
                    frames.add(
                        Frame(
                            x = 2 * u24(b, body),
                            y = 2 * u24(b, body + 3),
                            w = 1 + u24(b, body + 6),
                            h = 1 + u24(b, body + 9),
                            durationMs = u24(b, body + 12),
                            blend = flags and 0x02 == 0,
                            clearAfter = flags and 0x01 != 0,
                            dataStart = body + 16,
                            dataLength = length - 16,
                        ),
                    )
                }
            }
            pos = body + length + (length and 1)
        }
        if (width !in 1..MAX_SIDE || height !in 1..MAX_SIDE || frames.isEmpty()) return null
        // A frame has to lie on the canvas; Android won't play a file where one doesn't, either.
        if (frames.any { it.x + it.w > width || it.y + it.h > height }) return null
        return Parsed(width, height, frames)
    }

    /** Wraps one frame's image data in its own little WebP file so the system decoder will take it. */
    internal fun standalone(b: ByteArray, f: Frame): ByteArray {
        val padded = f.dataLength + (f.dataLength and 1)
        val out = ByteArrayOutputStream(30 + padded)
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        le32(out, 4 + 18 + padded)
        out.write("WEBPVP8X".toByteArray(Charsets.US_ASCII))
        le32(out, 10)
        out.write(0x10) // "has transparency"
        out.write(0); out.write(0); out.write(0)
        le24(out, f.w - 1)
        le24(out, f.h - 1)
        out.write(b, f.dataStart, f.dataLength)
        if (padded != f.dataLength) out.write(0)
        return out.toByteArray()
    }

    private fun tag(b: ByteArray, at: Int) = String(b, at, 4, Charsets.US_ASCII)

    private fun u24(b: ByteArray, at: Int) =
        (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8) or ((b[at + 2].toInt() and 0xFF) shl 16)

    private fun u32(b: ByteArray, at: Int) = u24(b, at) or ((b[at + 3].toInt() and 0xFF) shl 24)

    private fun le24(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF); out.write((v shr 8) and 0xFF); out.write((v shr 16) and 0xFF)
    }

    private fun le32(out: ByteArrayOutputStream, v: Int) {
        le24(out, v); out.write((v shr 24) and 0xFF)
    }
}
