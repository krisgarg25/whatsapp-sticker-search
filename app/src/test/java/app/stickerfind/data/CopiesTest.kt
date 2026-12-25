package app.stickerfind.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CopiesTest {
    private fun chunk(tag: String, data: ByteArray): ByteArray {
        val n = data.size
        val head = tag.toByteArray() + byteArrayOf(n.toByte(), (n shr 8).toByte(), (n shr 16).toByte(), (n shr 24).toByte())
        return head + data + ByteArray(n and 1)
    }

    private fun webp(vararg chunks: ByteArray): ByteArray {
        val body = chunks.fold("WEBP".toByteArray()) { a, b -> a + b }
        return "RIFF".toByteArray() + byteArrayOf(body.size.toByte(), (body.size shr 8).toByte(), 0, 0) + body
    }

    private fun sticker(
        id: Long, look: String, tags: String = "", uses: Int = 0, sound: String = "", saved: Boolean = false, modified: Long = id, indexed: Boolean = true,
    ) = Sticker(
        id = id, uri = "u$id", name = "$id", modified = modified, size = 1, text = "", alt = "", group = "", tags = tags, uses = uses,
        lastUsed = uses.toLong(), animated = false, indexed = indexed, sound = sound, saved = saved, look = look,
    )

    @Test
    fun `other metadata, same look`() {
        val picture = chunk("VP8 ", ByteArray(99) { it.toByte() })
        val a = webp(picture, chunk("EXIF", "one pack".toByteArray()))
        val b = webp(picture, chunk("EXIF", "quite another pack".toByteArray()), chunk("XMP ", ByteArray(7)))
        assertEquals(Copies.look(a), Copies.look(b))
        assertNotEquals(Copies.look(a), Copies.look(webp(chunk("VP8 ", ByteArray(99) { (it + 1).toByte() }))))
    }

    @Test
    fun `any bytes at all have a look`() {
        assertNotEquals(Copies.look(ByteArray(0)), Copies.look(byteArrayOf(1)))
        // A chunk that claims to be longer than the file.
        val lying = "RIFF    WEBPVP8 ".toByteArray() + byteArrayOf(-1, -1, -1, 0x7F, 1, 2, 3)
        assertNotEquals(Copies.look(lying), Copies.look(lying + 1))
    }

    @Test
    fun `copies are shown once, with everything said about any of them`() {
        val (out, stands) = Copies.once(
            listOf(sticker(1, "a", tags = "rahul", uses = 2), sticker(2, "b"), sticker(3, "a", tags = "party rahul", uses = 1, saved = true)),
            emptyMap(),
        )
        assertEquals(listOf(3L, 2L), out.map { it.id })
        assertEquals("rahul party", out[0].tags)
        assertEquals(3, out[0].uses)
        assertEquals(true, out[0].saved)
        assertEquals(mapOf(3L to listOf(1L, 3L)), stands)
    }

    @Test
    fun `the resized copy WhatsApp saved goes with its original`() {
        val (out, _) = Copies.once(listOf(sticker(9, "big", uses = 1), sticker(4, "small", uses = 5)), mapOf("big" to 4L))
        assertEquals(listOf(4L), out.map { it.id })
        assertEquals(6, out[0].uses)
    }

    @Test
    fun `with the original gone, its copy stays`() {
        val (out, _) = Copies.once(listOf(sticker(9, "big")), mapOf("big" to 4L))
        assertEquals(listOf(9L), out.map { it.id })
    }

    @Test
    fun `another sound makes another sticker, and an unknown look is nobody's copy`() {
        val list = listOf(sticker(1, "a"), sticker(2, "a", sound = "x"), sticker(3, "a", sound = "y"), sticker(4, ""), sticker(5, ""))
        assertSame(list, Copies.once(list, emptyMap()).first)
    }
}
