package app.stickerfind.sound

/** The one thing about an .m4a that Android's writer does and WhatsApp can't take. */
object Mp4 {
    /**
     * [b] without its edit list, the note telling players to skip the encoder's first few
     * milliseconds. Android adds one to every .m4a, and WhatsApp can't tell how long a sound with
     * one is, so it turns it down. The box is marked as unused space, so nothing else has to move.
     */
    fun withoutEditList(b: ByteArray): ByteArray {
        val moov = find(b, 0, b.size, "moov") ?: return b
        val out = b.copyOf()
        var at = moov.first
        while (true) {
            val track = find(b, at, moov.second, "trak") ?: return out
            find(b, track.first, track.second, "edts")?.let { "free".toByteArray(Charsets.US_ASCII).copyInto(out, it.first - 4) }
            at = track.second
        }
    }

    fun hasEditList(b: ByteArray): Boolean = !withoutEditList(b).contentEquals(b)

    /** Where the contents of the first box called [type] between [from] and [to] start and end. */
    private fun find(b: ByteArray, from: Int, to: Int, type: String): Pair<Int, Int>? {
        var at = from
        while (at + 8 <= to) {
            var size = u32(b, at)
            var head = 8
            if (size == 1L) {
                if (at + 16 > to) return null
                size = (u32(b, at + 8) shl 32) or u32(b, at + 12)
                head = 16
            } else if (size == 0L) {
                size = (to - at).toLong()
            }
            if (size < head || size > to - at) return null
            // A long size leaves the name where it is, but the contents start later.
            if (String(b, at + 4, 4, Charsets.US_ASCII) == type) return if (head == 8) at + 8 to at + size.toInt() else null
            at += size.toInt()
        }
        return null
    }

    private fun u32(b: ByteArray, at: Int): Long {
        var v = 0L
        for (i in 0 until 4) v = (v shl 8) or (b[at + i].toLong() and 0xFF)
        return v
    }
}
