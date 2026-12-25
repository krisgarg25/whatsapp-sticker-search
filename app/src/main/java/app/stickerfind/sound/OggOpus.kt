package app.stickerfind.sound

import java.io.ByteArrayOutputStream

/**
 * Reads and writes Ogg Opus files (.opus), the form WhatsApp asks for a sticker's sound in.
 *
 * Written out here rather than left to Android's own writer because WhatsApp is strict: it turns
 * down a whole sticker pack if one sound's timestamps have a gap or its length can't be read.
 * Plain arithmetic, so it is checked by ordinary tests.
 */
object OggOpus {
    /** Opus always counts time at 48 kHz, whatever the sound was recorded at. */
    const val RATE = 48_000

    private const val HEAD = "OpusHead"
    private const val TAGS = "OpusTags"
    private const val FLAG_FIRST = 0x02
    private const val FLAG_LAST = 0x04

    /** Pages of about a second: small enough to start playing at once, few enough to cost nothing. */
    private const val PACKETS_PER_PAGE = 50

    class Info(val durationMs: Long, val channels: Int)

    /**
     * A mono .opus file of [packets], as the encoder made them. [preSkip] is how many samples the
     * encoder needs to get going, which players throw away; [samples] is how long the sound is.
     */
    fun write(packets: List<ByteArray>, preSkip: Int, samples: Long): ByteArray {
        require(packets.isNotEmpty()) { "no sound" }
        val held = packets.sumOf { packetSamples(it).toLong() }
        require(held >= preSkip + 1) { "too short" }
        // The last timestamp says where the sound ends, so players leave out the padding after it.
        val end = minOf(held, preSkip + samples)
        // Only the packet the sound ends in may run past that. With more left on after it, the last
        // page would be stamped earlier than the one before, and WhatsApp turns such a file down.
        var count = 0
        var reach = 0L
        while (reach < end) reach += packetSamples(packets[count++])
        return pages(packets.subList(0, count), preSkip, end)
    }

    private fun pages(packets: List<ByteArray>, preSkip: Int, end: Long): ByteArray {
        val out = ByteArrayOutputStream(packets.sumOf { it.size + 2 } + 256)
        var sequence = 0
        val serial = 0x53544B52 // "STKR"
        out.write(page(listOf(head(preSkip)), 0, FLAG_FIRST, serial, sequence++))
        out.write(page(listOf(tags()), 0, 0, serial, sequence++))
        var granule = 0L
        var i = 0
        while (i < packets.size) {
            val batch = ArrayList<ByteArray>()
            var segments = 0
            while (i < packets.size && batch.size < PACKETS_PER_PAGE) {
                val needs = packets[i].size / 255 + 1
                if (segments + needs > 255) break
                segments += needs
                granule += packetSamples(packets[i])
                batch.add(packets[i++])
            }
            val last = i == packets.size
            out.write(page(batch, if (last) end else granule, if (last) FLAG_LAST else 0, serial, sequence++))
        }
        return out.toByteArray()
    }

    /**
     * How long an Ogg Opus file is, or null if WhatsApp wouldn't take it: not Ogg Opus, damaged, or
     * with timestamps that don't match the sound in it.
     */
    fun read(b: ByteArray): Info? {
        if (b.size < 47 || ascii(b, 0, 4) != "OggS" || ascii(b, 28, 8) != HEAD) return null
        val channels = b[37].toInt() and 0xFF
        val preSkip = u16(b, 38)
        var at = 0
        var pageNo = 0
        var samples = 0L
        var granule = 0L
        var ended = false
        val partial = ByteArrayOutputStream()
        while (at < b.size) {
            if (ended || at + 27 > b.size || ascii(b, at, 4) != "OggS") return null
            val flags = b[at + 5].toInt()
            val before = granule
            granule = i64(b, at + 6)
            if (granule < before) return null
            val segments = b[at + 26].toInt() and 0xFF
            var body = at + 27 + segments
            val length = (0 until segments).sumOf { b[at + 27 + it].toInt() and 0xFF }
            if (body + length > b.size) return null
            if (crc(b, at, body + length - at) != u32(b, at + 22)) return null
            for (s in 0 until segments) {
                val n = b[at + 27 + s].toInt() and 0xFF
                partial.write(b, body, n)
                body += n
                if (n < 255) {
                    // The first two pages are the headers; everything after is sound.
                    if (pageNo >= 2) samples += packetSamples(partial.toByteArray())
                    partial.reset()
                }
            }
            ended = flags and FLAG_LAST != 0
            // A page's timestamp is how much sound there has been so far; only the last may say less.
            if (pageNo >= 2 && (granule > samples || (granule < samples && !ended))) return null
            at = body
            pageNo++
        }
        if (granule <= preSkip) return null
        return Info((granule - preSkip) * 1000 / RATE, channels)
    }

    /** How many 48 kHz samples an Opus packet holds, from its first byte or two (RFC 6716, 3.1). */
    fun packetSamples(p: ByteArray): Int {
        if (p.isEmpty()) return 0
        val toc = p[0].toInt() and 0xFF
        val config = toc shr 3
        val frame = when {
            config < 12 -> intArrayOf(480, 960, 1920, 2880)[config and 3]
            config < 16 -> intArrayOf(480, 960)[config and 1]
            else -> intArrayOf(120, 240, 480, 960)[config and 3]
        }
        val count = when (toc and 3) {
            0 -> 1
            1, 2 -> 2
            else -> if (p.size > 1) p[1].toInt() and 0x3F else 0
        }
        return frame * count
    }

    /** The samples to skip at the start, out of the header Android's encoder hands over; 312 is the encoder's usual. */
    fun preSkipOf(codecConfig: ByteArray?): Int {
        if (codecConfig == null) return 312
        val at = (0..codecConfig.size - 12).firstOrNull { ascii(codecConfig, it, 8) == HEAD } ?: return 312
        return u16(codecConfig, at + 10)
    }

    private fun head(preSkip: Int): ByteArray = ByteArrayOutputStream(19).apply {
        write(HEAD.toByteArray(Charsets.US_ASCII))
        write(1) // version
        write(1) // mono
        le(preSkip.toLong(), 2)
        le(RATE.toLong(), 4)
        le(0, 2) // no gain
        write(0) // one stream
    }.toByteArray()

    private fun tags(): ByteArray = ByteArrayOutputStream(32).apply {
        val vendor = "Sticker Search".toByteArray(Charsets.US_ASCII)
        write(TAGS.toByteArray(Charsets.US_ASCII))
        le(vendor.size.toLong(), 4)
        write(vendor)
        le(0, 4) // no comments
    }.toByteArray()

    private fun page(packets: List<ByteArray>, granule: Long, flags: Int, serial: Int, sequence: Int): ByteArray {
        val lacing = ByteArrayOutputStream()
        for (p in packets) {
            repeat(p.size / 255) { lacing.write(255) }
            lacing.write(p.size % 255)
        }
        val out = ByteArrayOutputStream()
        out.write("OggS".toByteArray(Charsets.US_ASCII))
        out.write(0)
        out.write(flags)
        out.le(granule, 8)
        out.le(serial.toLong(), 4)
        out.le(sequence.toLong(), 4)
        out.le(0, 4) // the checksum goes here once the rest is in
        out.write(lacing.size())
        out.write(lacing.toByteArray())
        for (p in packets) out.write(p)
        val b = out.toByteArray()
        val sum = crc(b, 0, b.size)
        for (i in 0 until 4) b[22 + i] = (sum ushr (8 * i)).toByte()
        return b
    }

    /** Ogg's own checksum, over the page with its checksum field taken as zero. */
    private fun crc(b: ByteArray, from: Int, length: Int): Int {
        var c = 0
        for (i in 0 until length) {
            val v = if (i in 22..25) 0 else b[from + i].toInt() and 0xFF
            c = (c shl 8) xor CRC[((c ushr 24) xor v) and 0xFF]
        }
        return c
    }

    private val CRC = IntArray(256) { i ->
        var r = i shl 24
        repeat(8) { r = if (r < 0) (r shl 1) xor 0x04C11DB7 else r shl 1 }
        r
    }

    private fun ByteArrayOutputStream.le(v: Long, bytes: Int) {
        for (i in 0 until bytes) write((v shr (8 * i)).toInt() and 0xFF)
    }

    private fun ascii(b: ByteArray, at: Int, n: Int) = if (at < 0 || at + n > b.size) "" else String(b, at, n, Charsets.US_ASCII)

    private fun u16(b: ByteArray, at: Int) = (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8)

    private fun u32(b: ByteArray, at: Int) = u16(b, at) or (u16(b, at + 2) shl 16)

    private fun i64(b: ByteArray, at: Int) = (u32(b, at).toLong() and 0xFFFFFFFFL) or (u32(b, at + 4).toLong() shl 32)
}
