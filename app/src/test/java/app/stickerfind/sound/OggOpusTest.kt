package app.stickerfind.sound

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OggOpusTest {
    /** 20 ms mono packets, as Android's encoder makes them: first byte 0x78 is "CELT, 20 ms, one frame". */
    private fun packets(n: Int, size: Int = 120) = List(n) { i -> ByteArray(size) { k -> if (k == 0) 0xF8.toByte() else (i + k).toByte() } }

    @Test
    fun `what is written reads back at the right length`() {
        for (ms in intArrayOf(300, 1_000, 1_234, 5_000, 9_990)) {
            val samples = ms * 48L
            val b = OggOpus.write(packets((samples / 960).toInt() + 3), 312, samples)
            val info = OggOpus.read(b)!!
            assertEquals(ms.toLong(), info.durationMs)
            assertEquals(1, info.channels)
        }
    }

    @Test
    fun `timestamps never go backwards, however much padding the encoder adds`() {
        // The case WhatsApp refused on a real phone: the sound ends just before a page does, and the
        // encoder's trailing silence spills onto a page of its own.
        for (extra in 0..6) for (samples in longArrayOf(94_208, 47_688, 47_689, 48_000, 95_000, 95_687, 95_688)) {
            val b = OggOpus.write(packets(((samples + 312) / 960).toInt() + 1 + extra), 312, samples)
            val stamps = b.indices.filter { it + 14 <= b.size && String(b, it, 4, Charsets.US_ASCII) == "OggS" }
                .map { at -> (0 until 8).sumOf { (b[at + 6 + it].toLong() and 0xFF) shl (8 * it) } }
            assertEquals("$samples + $extra: $stamps", stamps.sorted(), stamps)
            assertEquals(312 + samples, stamps.last())
            assertEquals(samples * 1000 / 48_000, OggOpus.read(b)!!.durationMs)
        }
    }

    @Test
    fun `a file whose last timestamp goes back is refused`() {
        // Written by the first version of this code, on a phone, and turned down by WhatsApp.
        assertNull(OggOpus.read(javaClass.getResourceAsStream("/backwards.opus")!!.readBytes()))
    }

    @Test
    fun `packets longer than one segment survive`() {
        for (size in intArrayOf(254, 255, 256, 509, 510, 511, 1200)) {
            val b = OggOpus.write(packets(120, size), 312, 110_000)
            assertNotNull("packets of $size", OggOpus.read(b))
        }
    }

    @Test
    fun `sound cannot claim to be longer than the packets hold`() {
        val b = OggOpus.write(packets(10), 312, 1_000_000)
        assertEquals((10 * 960 - 312) * 1000L / 48_000, OggOpus.read(b)!!.durationMs)
    }

    @Test
    fun `damage is noticed`() {
        val good = OggOpus.write(packets(60), 312, 50_000)
        assertNotNull(OggOpus.read(good))
        for (at in intArrayOf(0, 30, 40, good.size / 2, good.size - 1)) {
            val bad = good.copyOf().also { it[at] = (it[at] + 1).toByte() }
            assertNull("byte $at changed", OggOpus.read(bad))
        }
        assertNull(OggOpus.read(good.copyOf(good.size - 10)))
        assertNull(OggOpus.read(ByteArray(0)))
    }

    @Test
    fun `a gap in the timestamps is refused, as WhatsApp refuses it`() {
        // Two files' worth of sound where the middle page is missing: its timestamp then jumps ahead.
        val b = OggOpus.write(packets(150), 312, 140_000)
        val starts = b.indices.filter { it + 4 <= b.size && String(b, it, 4, Charsets.US_ASCII) == "OggS" }
        assertEquals(5, starts.size)
        val cut = b.copyOfRange(0, starts[3]) + b.copyOfRange(starts[4], b.size)
        assertNull(OggOpus.read(cut))
    }

    @Test
    fun `packet lengths follow the first byte`() {
        assertEquals(960, OggOpus.packetSamples(byteArrayOf(0xF8.toByte())))
        assertEquals(1920, OggOpus.packetSamples(byteArrayOf(0xF9.toByte())))
        assertEquals(480, OggOpus.packetSamples(byteArrayOf(0x00)))
        assertEquals(2880, OggOpus.packetSamples(byteArrayOf(0x18)))
        assertEquals(960 * 3, OggOpus.packetSamples(byteArrayOf(0xFB.toByte(), 3)))
        assertEquals(0, OggOpus.packetSamples(ByteArray(0)))
    }

    @Test
    fun `the encoder's own skip is used when it gives one`() {
        val head = "OpusHead".toByteArray() + byteArrayOf(1, 1, 0x68, 0x01, 0, 0, 0, 0, 0, 0, 0)
        assertEquals(360, OggOpus.preSkipOf(head))
        assertEquals(360, OggOpus.preSkipOf("AOPUSHDR".toByteArray() + ByteArray(8) + head))
        assertEquals(312, OggOpus.preSkipOf(null))
        assertEquals(312, OggOpus.preSkipOf(ByteArray(5)))
    }

    @Test
    fun `every sound that ships is one WhatsApp takes`() {
        val sounds = File("src/main/assets/packs").walk().filter { it.extension == "opus" }.toList()
        assertTrue(sounds.size >= 22)
        for (f in sounds) {
            val info = OggOpus.read(f.readBytes())
            assertNotNull(f.name, info)
            assertEquals(f.name, 1, info!!.channels)
            assertTrue(f.name, info.durationMs in 300..10_000)
        }
    }

    @Test
    fun `other files are not mistaken for a sound`() {
        assertNull(OggOpus.read(File("src/main/assets/packs/tray.png").readBytes()))
        assertFalse(OggOpus.read(ByteArray(100)) != null)
    }
}
