package app.stickerfind.ml

import java.io.ByteArrayOutputStream

/**
 * Writes animated WebP files, and checks them against what WhatsApp demands of a sticker that
 * another app hands it: a 512 x 512 canvas, at most 500 KB, every frame up for at least 8 ms and
 * the whole loop no longer than 10 s. Anything else it refuses or shows as a still picture.
 */
object WebpWriter {
    const val SIDE = 512
    const val MAX_ANIMATED_BYTES = 500_000
    const val MAX_STILL_BYTES = 100 * 1024
    const val MIN_FRAME_MS = 8
    const val MAX_TOTAL_MS = 10_000

    private const val FLAG_ANIMATION = 0x02
    private const val FLAG_EXIF = 0x08
    private const val FLAG_ALPHA = 0x10

    /** One frame's picture data, as the chunks that sit inside an ANMF chunk, and how long it shows. */
    class Frame(val data: ByteArray, var durationMs: Int)

    /** What stands between a file and WhatsApp's rules. Empty [problems] means it can go as it is. */
    class Verdict(val width: Int, val height: Int, val frames: Int, val bytes: Int, val problems: List<String>) {
        val ok get() = problems.isEmpty()
        val moving get() = frames > 1
        val rightSize get() = width == SIDE && height == SIDE
    }

    fun check(b: ByteArray): Verdict {
        val problems = ArrayList<String>()
        val parsed = WebpFrames.parse(b)
        val size = parsed?.let { it.width to it.height } ?: stillSize(b)
        val frames = parsed?.frames?.size ?: 1
        if (size == null) {
            problems.add("not a WebP")
            return Verdict(0, 0, 0, b.size, problems)
        }
        if (size.first != SIDE || size.second != SIDE) problems.add("${size.first}x${size.second}, not ${SIDE}x$SIDE")
        if (frames > 1) {
            if (b.size > MAX_ANIMATED_BYTES) problems.add("${b.size / 1024} KB, over ${MAX_ANIMATED_BYTES / 1000} KB")
            if (parsed!!.frames.minOf { it.durationMs } < MIN_FRAME_MS) problems.add("a frame shorter than $MIN_FRAME_MS ms")
            val total = parsed.frames.sumOf { it.durationMs }
            if (total > MAX_TOTAL_MS) problems.add("${total / 1000} s long, over ${MAX_TOTAL_MS / 1000} s")
        }
        return Verdict(size.first, size.second, frames, b.size, problems)
    }

    /** The canvas of a WebP that isn't an animation, whichever of the three layouts it uses. */
    fun stillSize(b: ByteArray): Pair<Int, Int>? {
        if (b.size < 30 || tag(b, 0) != "RIFF" || tag(b, 8) != "WEBP") return null
        return when (tag(b, 12)) {
            "VP8X" -> (1 + u24(b, 24)) to (1 + u24(b, 27))
            "VP8 " -> (u16(b, 26) and 0x3FFF) to (u16(b, 28) and 0x3FFF)
            "VP8L" -> {
                val bits = u32(b, 21)
                ((bits and 0x3FFF) + 1) to (((bits shr 14) and 0x3FFF) + 1)
            }
            else -> null
        }
    }

    /**
     * Frame lengths that keep to the rules: none under 8 ms, and a loop over 10 s is played
     * faster rather than cut short, so nothing of the animation is lost.
     */
    fun legalDurations(durations: List<Int>): List<Int> {
        val out = IntArray(durations.size) { durations[it].coerceAtLeast(MIN_FRAME_MS) }
        if (out.sum() <= MAX_TOTAL_MS) return out.toList()
        // Frames that speeding up would take under 8 ms are held at 8, and the rest share what's left.
        val held = BooleanArray(out.size)
        while (true) {
            val free = out.indices.filter { !held[it] }
            val room = MAX_TOTAL_MS - (out.size - free.size) * MIN_FRAME_MS
            val sum = free.sumOf { out[it].toLong() }
            if (free.isEmpty() || room <= 0) break
            val tooShort = free.filter { out[it].toLong() * room / sum < MIN_FRAME_MS }
            if (tooShort.isEmpty()) {
                for (i in free) out[i] = (out[i].toLong() * room / sum).toInt()
                break
            }
            for (i in tooShort) {
                held[i] = true
                out[i] = MIN_FRAME_MS
            }
        }
        return out.toList()
    }

    /**
     * The same animation on a [side] x [side] canvas, centred, with frame lengths made legal. No
     * picture data is touched, so it is instant and costs no quality, but a small sticker stays
     * its own size in the middle of a bigger see-through square. Null if it doesn't fit.
     */
    fun recanvas(b: ByteArray, side: Int = SIDE): ByteArray? {
        val parsed = WebpFrames.parse(b) ?: return null
        if (parsed.width > side || parsed.height > side) return null
        // Frame positions are stored halved, so the shift has to be even.
        val shiftX = (side - parsed.width) / 2 and 1.inv()
        val shiftY = (side - parsed.height) / 2 and 1.inv()
        val durations = legalDurations(parsed.frames.map { it.durationMs })
        val out = b.copyOf()
        var frame = 0
        var pos = 12
        while (pos + 8 <= out.size) {
            val name = tag(out, pos)
            val length = u32(out, pos + 4)
            val body = pos + 8
            if (length < 0 || length > out.size - body) break
            when (name) {
                "VP8X" -> {
                    out[body] = (out[body].toInt() or FLAG_ALPHA).toByte()
                    put24(out, body + 4, side - 1)
                    put24(out, body + 7, side - 1)
                }
                "ANMF" -> if (length >= 16 && frame < durations.size) {
                    put24(out, body, u24(out, body) + shiftX / 2)
                    put24(out, body + 3, u24(out, body + 3) + shiftY / 2)
                    put24(out, body + 12, durations[frame])
                    frame++
                }
            }
            pos = body + length + (length and 1)
        }
        return out
    }

    /**
     * The picture chunks of a still WebP (what Android's encoder produces for one bitmap), ready
     * to sit inside a frame of an animation. Null if [still] isn't one.
     */
    fun frameData(still: ByteArray): ByteArray? {
        if (still.size < 20 || tag(still, 0) != "RIFF" || tag(still, 8) != "WEBP") return null
        val out = ByteArrayOutputStream(still.size)
        var pos = 12
        while (pos + 8 <= still.size) {
            val name = tag(still, pos)
            val length = u32(still, pos + 4)
            if (length < 0 || length > still.size - pos - 8) return null
            if (name == "ALPH" || name == "VP8 " || name == "VP8L") {
                out.write(still, pos, 8 + length)
                if (length and 1 == 1) out.write(0)
            }
            pos += 8 + length + (length and 1)
        }
        return out.toByteArray().takeIf { it.isNotEmpty() }
    }

    /** How many bytes [assemble] will produce for these frames, so a budget can be checked first. */
    fun assembledSize(frames: List<Frame>, exif: ByteArray?): Int =
        12 + 18 + 14 + frames.sumOf { 24 + it.data.size } + (exif?.let { 8 + it.size + (it.size and 1) } ?: 0)

    /**
     * An endlessly looping animation of [frames], each covering the whole [width] x [height]
     * canvas and replacing the one before. [exif] is carried over from the original, since that
     * is where a sticker's pack name and maker live.
     */
    fun assemble(width: Int, height: Int, frames: List<Frame>, exif: ByteArray?): ByteArray {
        val out = ByteArrayOutputStream(assembledSize(frames, exif))
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        le32(out, assembledSize(frames, exif) - 8)
        out.write("WEBPVP8X".toByteArray(Charsets.US_ASCII))
        le32(out, 10)
        out.write(FLAG_ANIMATION or FLAG_ALPHA or if (exif != null) FLAG_EXIF else 0)
        le24(out, 0)
        le24(out, width - 1)
        le24(out, height - 1)
        out.write("ANIM".toByteArray(Charsets.US_ASCII))
        le32(out, 6)
        le32(out, 0) // see-through background
        out.write(0); out.write(0) // loop for ever
        for (f in frames) {
            out.write("ANMF".toByteArray(Charsets.US_ASCII))
            le32(out, 16 + f.data.size)
            le24(out, 0)
            le24(out, 0)
            le24(out, width - 1)
            le24(out, height - 1)
            le24(out, f.durationMs)
            out.write(0x02) // replace what's there rather than drawing over it
            out.write(f.data)
        }
        if (exif != null) {
            out.write("EXIF".toByteArray(Charsets.US_ASCII))
            le32(out, exif.size)
            out.write(exif)
            if (exif.size and 1 == 1) out.write(0)
        }
        return out.toByteArray()
    }

    /** A still WebP with [exif] added, laid out the way WhatsApp's own stickers are. */
    fun withExif(still: ByteArray, exif: ByteArray?): ByteArray {
        val size = stillSize(still)
        val data = frameData(still)
        if (exif == null || size == null || data == null) return still
        val out = ByteArrayOutputStream(still.size + exif.size + 40)
        val total = 4 + 18 + data.size + 8 + exif.size + (exif.size and 1)
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        le32(out, total)
        out.write("WEBPVP8X".toByteArray(Charsets.US_ASCII))
        le32(out, 10)
        val seeThrough = tag(data, 0) != "VP8 "
        out.write(FLAG_EXIF or if (seeThrough) FLAG_ALPHA else 0)
        le24(out, 0)
        le24(out, size.first - 1)
        le24(out, size.second - 1)
        out.write(data)
        out.write("EXIF".toByteArray(Charsets.US_ASCII))
        le32(out, exif.size)
        out.write(exif)
        if (exif.size and 1 == 1) out.write(0)
        return out.toByteArray()
    }

    /**
     * The same WebP with its EXIF block replaced by [exif] (or removed, if null), still or animated.
     * Every other chunk is copied byte for byte, so the picture is untouched.
     */
    fun replaceExif(b: ByteArray, exif: ByteArray?): ByteArray {
        if (b.size < 20 || tag(b, 0) != "RIFF" || tag(b, 8) != "WEBP") return b
        // A plain still (no VP8X header) has nowhere to say it carries EXIF; withExif adds one.
        if (tag(b, 12) != "VP8X") return if (exif == null) b else withExif(b, exif)
        val out = ByteArrayOutputStream(b.size + (exif?.size ?: 0) + 16)
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        le32(out, 0)
        out.write("WEBP".toByteArray(Charsets.US_ASCII))
        var pos = 12
        while (pos + 8 <= b.size) {
            val name = tag(b, pos)
            val length = u32(b, pos + 4)
            if (length < 0 || length > b.size - pos - 8) break
            val padded = length + (length and 1)
            if (name == "VP8X") {
                out.write(b, pos, 8)
                val flags = b[pos + 8].toInt() and 0xFF
                out.write(if (exif != null) flags or FLAG_EXIF else flags and FLAG_EXIF.inv())
                if (length > 0) out.write(b, pos + 9, length - 1)
                if (length and 1 == 1) out.write(0)
            } else if (name != "EXIF") {
                out.write(b, pos, 8 + minOf(padded, b.size - pos - 8))
            }
            pos += 8 + padded
        }
        if (exif != null) {
            out.write("EXIF".toByteArray(Charsets.US_ASCII))
            le32(out, exif.size)
            out.write(exif)
            if (exif.size and 1 == 1) out.write(0)
        }
        val bytes = out.toByteArray()
        val riff = bytes.size - 8
        bytes[4] = riff.toByte(); bytes[5] = (riff shr 8).toByte(); bytes[6] = (riff shr 16).toByte(); bytes[7] = (riff shr 24).toByte()
        return bytes
    }

    /** The body of the first chunk called [name], or null. */
    fun chunk(b: ByteArray, name: String): ByteArray? {
        if (b.size < 12 || tag(b, 0) != "RIFF" || tag(b, 8) != "WEBP") return null
        var pos = 12
        while (pos + 8 <= b.size) {
            val length = u32(b, pos + 4)
            if (length < 0 || length > b.size - pos - 8) return null
            if (tag(b, pos) == name) return b.copyOfRange(pos + 8, pos + 8 + length)
            pos += 8 + length + (length and 1)
        }
        return null
    }

    private fun tag(b: ByteArray, at: Int) = String(b, at, 4, Charsets.US_ASCII)

    private fun u16(b: ByteArray, at: Int) = (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8)

    private fun u24(b: ByteArray, at: Int) = u16(b, at) or ((b[at + 2].toInt() and 0xFF) shl 16)

    private fun u32(b: ByteArray, at: Int) = u24(b, at) or ((b[at + 3].toInt() and 0xFF) shl 24)

    private fun put24(b: ByteArray, at: Int, v: Int) {
        b[at] = v.toByte(); b[at + 1] = (v shr 8).toByte(); b[at + 2] = (v shr 16).toByte()
    }

    private fun le24(out: ByteArrayOutputStream, v: Int) {
        out.write(v and 0xFF); out.write((v shr 8) and 0xFF); out.write((v shr 16) and 0xFF)
    }

    private fun le32(out: ByteArrayOutputStream, v: Int) {
        le24(out, v); out.write((v shr 24) and 0xFF)
    }
}
