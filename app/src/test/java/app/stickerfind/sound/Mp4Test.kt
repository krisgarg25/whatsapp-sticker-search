package app.stickerfind.sound

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Mp4Test {
    private fun box(type: String, vararg inside: ByteArray): ByteArray {
        val body = inside.fold(ByteArray(0)) { a, b -> a + b }
        val size = body.size + 8
        return ByteArrayOutputStream().apply {
            for (i in 3 downTo 0) write(size shr (8 * i))
            write(type.toByteArray())
            write(body)
        }.toByteArray()
    }

    private val sound = box("mdat", ByteArray(40) { it.toByte() })

    private fun file(vararg tracks: ByteArray) = box("ftyp", ByteArray(8)) + box("moov", box("mvhd", ByteArray(20)), *tracks) + sound

    @Test
    fun `the edit list goes and nothing else moves`() {
        val b = file(box("trak", box("tkhd", ByteArray(12)), box("edts", box("elst", ByteArray(16))), box("mdia", ByteArray(5))))
        assertTrue(Mp4.hasEditList(b))
        val out = Mp4.withoutEditList(b)
        assertEquals(b.size, out.size)
        assertFalse(Mp4.hasEditList(out))
        assertEquals("only the box's name", 4, b.indices.count { b[it] != out[it] })
        assertEquals(1, Regex("free").findAll(String(out, Charsets.ISO_8859_1)).count())
    }

    @Test
    fun `one in every track, after a track without`() {
        val edts = box("edts", ByteArray(4))
        assertFalse(Mp4.hasEditList(Mp4.withoutEditList(file(box("trak", box("tkhd")), box("trak", edts), box("trak", edts)))))
    }

    @Test
    fun `anything else is left exactly as it was`() {
        for (b in listOf(file(box("trak", box("mdia"))), sound, ByteArray(0), ByteArray(7), "OggS and so on, nothing like it".toByteArray(), file(box("trak")).copyOf(50))) {
            assertArrayEquals(b, Mp4.withoutEditList(b))
        }
    }
}
