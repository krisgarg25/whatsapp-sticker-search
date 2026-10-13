package app.stickerfind.ml

import java.io.OutputStream

/**
 * Writes an animated GIF with a transparent background. Gboard hands its animated stickers to
 * WhatsApp as GIFs, so this is how ours go too. Android has no GIF writer of its own.
 */
object GifEncoder {
    /** Pixels as ARGB, row by row. Anything less than half opaque becomes fully transparent. */
    class Frame(val argb: IntArray, val delayMs: Int)

    private const val TRANSPARENT = 255
    private const val MAX_SAMPLES = 60_000

    fun encode(width: Int, height: Int, frames: List<Frame>, out: OutputStream) {
        require(frames.isNotEmpty() && frames.all { it.argb.size == width * height })
        val palette = buildPalette(frames)
        val nearest = IntArray(1 shl 15) { -1 } // answers per 15-bit colour, filled in as they come up

        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        short(out, width)
        short(out, height)
        out.write(0xF7) // one shared table of 256 colours
        out.write(TRANSPARENT)
        out.write(0)
        for (i in 0 until 256) {
            val c = if (i < palette.size) palette[i] else 0
            out.write((c shr 16) and 0xFF)
            out.write((c shr 8) and 0xFF)
            out.write(c and 0xFF)
        }
        // Loop for ever.
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x03, 0x01, 0x00, 0x00, 0x00))

        val indices = ByteArray(width * height)
        for (frame in frames) {
            for (i in indices.indices) {
                val p = frame.argb[i]
                indices[i] = if ((p ushr 24) < 128) {
                    TRANSPARENT.toByte()
                } else {
                    val key = ((p shr 9) and 0x7C00) or ((p shr 6) and 0x03E0) or ((p shr 3) and 0x001F)
                    var at = nearest[key]
                    if (at < 0) {
                        at = closest(palette, p)
                        nearest[key] = at
                    }
                    at.toByte()
                }
            }
            // Each frame replaces the last outright, with index 255 see-through.
            out.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x09))
            short(out, (frame.delayMs / 10).coerceAtLeast(2)) // players treat anything faster as a mistake
            out.write(TRANSPARENT)
            out.write(0)
            out.write(0x2C)
            short(out, 0)
            short(out, 0)
            short(out, width)
            short(out, height)
            out.write(0)
            lzw(indices, out)
        }
        out.write(0x3B)
    }

    /** Up to 255 colours that best cover the opaque pixels, by repeatedly halving the widest spread (median cut). */
    internal fun buildPalette(frames: List<Frame>): IntArray {
        var opaque = 0L
        for (f in frames) for (p in f.argb) if ((p ushr 24) >= 128) opaque++
        if (opaque == 0L) return intArrayOf(0)
        val step = ((opaque + MAX_SAMPLES - 1) / MAX_SAMPLES).toInt().coerceAtLeast(1)
        val samples = IntArray((opaque / step).toInt() + 1)
        var n = 0
        var seen = 0L
        for (f in frames) {
            for (p in f.argb) {
                if ((p ushr 24) < 128) continue
                if (seen++ % step == 0L && n < samples.size) samples[n++] = p and 0xFFFFFF
            }
        }

        // Each box is a run [start, end) of the sample array.
        val starts = ArrayList<Int>().apply { add(0) }
        val ends = ArrayList<Int>().apply { add(n) }
        val scratch = IntArray(n)
        while (starts.size < TRANSPARENT) {
            var pick = -1
            var pickShift = 0
            var pickScore = 0L
            for (b in starts.indices) {
                val size = ends[b] - starts[b]
                if (size < 2) continue
                var widest = 0
                var shift = 0
                for (s in intArrayOf(16, 8, 0)) {
                    var lo = 255
                    var hi = 0
                    for (i in starts[b] until ends[b]) {
                        val v = (samples[i] shr s) and 0xFF
                        if (v < lo) lo = v
                        if (v > hi) hi = v
                    }
                    if (hi - lo > widest) {
                        widest = hi - lo
                        shift = s
                    }
                }
                val score = widest.toLong() * size
                if (score > pickScore) {
                    pickScore = score
                    pick = b
                    pickShift = shift
                }
            }
            if (pick < 0) break // every box is a single colour
            val start = starts[pick]
            val end = ends[pick]
            // Order the box along its widest channel (a counting sort), then cut at the middle.
            val counts = IntArray(257)
            for (i in start until end) counts[((samples[i] shr pickShift) and 0xFF) + 1]++
            for (i in 1..256) counts[i] += counts[i - 1]
            for (i in start until end) {
                val v = (samples[i] shr pickShift) and 0xFF
                scratch[start + counts[v]++] = samples[i]
            }
            System.arraycopy(scratch, start, samples, start, end - start)
            // Cut at the edge of a run of equal values nearest the middle, so the two halves never
            // share a value. (The box spans at least two values, so one such edge always exists.)
            val middle = (start + end) / 2
            val cut = (samples[middle] shr pickShift) and 0xFF
            var below = middle
            while (below > start && ((samples[below - 1] shr pickShift) and 0xFF) == cut) below--
            var above = middle
            while (above < end && ((samples[above] shr pickShift) and 0xFF) == cut) above++
            val mid = if (below > start && (above >= end || middle - below <= above - middle)) below else above
            ends[pick] = mid
            starts.add(mid)
            ends.add(end)
        }

        return IntArray(starts.size) { b ->
            var r = 0L
            var g = 0L
            var bl = 0L
            val size = (ends[b] - starts[b]).coerceAtLeast(1)
            for (i in starts[b] until ends[b]) {
                r += (samples[i] shr 16) and 0xFF
                g += (samples[i] shr 8) and 0xFF
                bl += samples[i] and 0xFF
            }
            ((r / size).toInt() shl 16) or ((g / size).toInt() shl 8) or (bl / size).toInt()
        }
    }

    private fun closest(palette: IntArray, rgb: Int): Int {
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        var best = 0
        var bestDistance = Int.MAX_VALUE
        for (i in palette.indices) {
            val dr = r - ((palette[i] shr 16) and 0xFF)
            val dg = g - ((palette[i] shr 8) and 0xFF)
            val db = b - (palette[i] and 0xFF)
            val d = dr * dr + dg * dg + db * db
            if (d < bestDistance) {
                bestDistance = d
                best = i
            }
        }
        return best
    }

    /** GIF's flavour of LZW over 8-bit indices, written as length-prefixed blocks of at most 255 bytes. */
    private fun lzw(pixels: ByteArray, out: OutputStream) {
        val minCode = 8
        val clear = 1 shl minCode
        val end = clear + 1
        out.write(minCode)

        val block = ByteArray(255)
        var blockLength = 0
        var bits = 0
        var bitCount = 0
        fun emit(code: Int, size: Int) {
            bits = bits or (code shl bitCount)
            bitCount += size
            while (bitCount >= 8) {
                block[blockLength++] = bits.toByte()
                if (blockLength == 255) {
                    out.write(255)
                    out.write(block, 0, 255)
                    blockLength = 0
                }
                bits = bits ushr 8
                bitCount -= 8
            }
        }

        // The dictionary: (prefix code, next byte) -> code, in an open-addressed table.
        val tableSize = 8209
        val keys = IntArray(tableSize) { -1 }
        val values = IntArray(tableSize)
        var next = end + 1
        var codeSize = minCode + 1

        emit(clear, codeSize)
        var prefix = pixels[0].toInt() and 0xFF
        for (i in 1 until pixels.size) {
            val c = pixels[i].toInt() and 0xFF
            val key = (prefix shl 8) or c
            var slot = (key * 31 and 0x7FFFFFFF) % tableSize
            var found = -1
            while (keys[slot] != -1) {
                if (keys[slot] == key) {
                    found = values[slot]
                    break
                }
                slot = if (slot + 1 == tableSize) 0 else slot + 1
            }
            if (found >= 0) {
                prefix = found
                continue
            }
            emit(prefix, codeSize)
            if (next >= 4095) {
                // Dictionary full: tell the reader to start over, and do the same.
                emit(clear, codeSize)
                keys.fill(-1)
                next = end + 1
                codeSize = minCode + 1
            } else {
                if (next >= (1 shl codeSize)) codeSize++
                keys[slot] = key
                values[slot] = next++
            }
            prefix = c
        }
        emit(prefix, codeSize)
        emit(end, codeSize)
        if (bitCount > 0) emit(0, 8 - bitCount)
        if (blockLength > 0) {
            out.write(blockLength)
            out.write(block, 0, blockLength)
        }
        out.write(0)
    }

    private fun short(out: OutputStream, v: Int) {
        out.write(v and 0xFF)
        out.write((v shr 8) and 0xFF)
    }
}
