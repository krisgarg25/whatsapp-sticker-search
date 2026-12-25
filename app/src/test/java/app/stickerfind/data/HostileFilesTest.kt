package app.stickerfind.data

import app.stickerfind.ml.WebpFrames
import app.stickerfind.ml.WebpWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Random

/**
 * Anyone in a chat can send a sticker, and WhatsApp drops its file straight into the folder this app
 * reads. So a file made to break the reader, or just damaged, has to be shrugged off: no exception,
 * no huge allocation, and never the end of indexing for all the others.
 */
class HostileFilesTest {

    private fun le(v: Int, n: Int = 4) = ByteArray(n) { (v ushr (8 * it)).toByte() }

    private fun webp(vararg chunks: Pair<String, ByteArray>, lieAbout: String? = null, lie: Int = 0): ByteArray {
        val body = ByteArrayOutputStream()
        for ((name, data) in chunks) {
            body.write(name.toByteArray())
            body.write(le(if (name == lieAbout) lie else data.size))
            body.write(data)
            if (data.size % 2 == 1) body.write(0)
        }
        return "RIFF".toByteArray() + le(4 + body.size()) + "WEBP".toByteArray() + body.toByteArray()
    }

    private fun header(w: Int, h: Int) = byteArrayOf(0x12, 0, 0, 0) + le(w - 1, 3) + le(h - 1, 3)

    private fun frame(w: Int, h: Int, data: ByteArray = ByteArray(40)) =
        le(0, 3) + le(0, 3) + le(w - 1, 3) + le(h - 1, 3) + le(100, 3) + byteArrayOf(0) + data

    private fun readEverything(b: ByteArray) {
        StickerMeta.read(b)
        WebpFrames.isAnimated(b)
        WebpFrames.info(b)
        WebpFrames.describe(b)
        WebpFrames.parse(b)?.let { p -> p.frames.forEach { WebpFrames.standalone(b, it) } }
        WebpWriter.check(b)
        WebpWriter.chunk(b, "EXIF")
    }

    @Test
    fun `a chunk that claims to be two gigabytes long`() {
        for (lie in intArrayOf(Int.MAX_VALUE, Int.MAX_VALUE - 7, Int.MAX_VALUE - 40, -1, Int.MIN_VALUE)) {
            for (name in listOf("VP8X", "ANMF", "EXIF")) {
                val b = webp("VP8X" to header(512, 512), "ANMF" to frame(512, 512), "EXIF" to ByteArray(30), lieAbout = name, lie = lie)
                readEverything(b)
            }
        }
    }

    @Test
    fun `details nested thousands deep`() {
        val deep = "{\"sticker-pack-id\":" + "[".repeat(200_000) + "]".repeat(200_000) + "}"
        val b = webp("VP8X" to header(512, 512), "EXIF" to StickerMeta.exifFor(deep))
        readEverything(b)
        val objects = "{\"a\":".repeat(100_000) + "1" + "}".repeat(100_000)
        readEverything(webp("VP8X" to header(512, 512), "EXIF" to StickerMeta.exifFor(objects)))
    }

    @Test
    fun `an exif directory that points outside the file`() {
        val exif = StickerMeta.exifFor("{\"sticker-pack-name\":\"x\"}")
        for (at in intArrayOf(4, 14, 18)) {
            for (v in intArrayOf(0x7F, 0xFF)) {
                val bad = exif.copyOf()
                for (i in 0 until 4) bad[at + i] = v.toByte()
                readEverything(webp("VP8X" to header(512, 512), "EXIF" to bad))
            }
        }
    }

    @Test
    fun `an animation with a canvas far bigger than any sticker is not replayed`() {
        val b = webp("VP8X" to header(16384, 16384), "ANMF" to frame(16384, 16384))
        assertNull("a gigabyte of pixels", WebpFrames.parse(b))
        assertNotNull(WebpFrames.parse(webp("VP8X" to header(1024, 1024), "ANMF" to frame(1024, 1024))))
    }

    @Test
    fun `a frame that pokes out of its canvas`() {
        val poke = le(400, 3) + le(400, 3) + le(511, 3) + le(511, 3) + le(100, 3) + byteArrayOf(0) + ByteArray(40)
        assertNull(WebpFrames.parse(webp("VP8X" to header(512, 512), "ANMF" to poke)))
    }

    @Test
    fun `thousands of damaged files`() {
        val good = webp(
            "VP8X" to header(512, 512),
            "ANMF" to frame(512, 512),
            "ANMF" to frame(200, 100, ByteArray(33)),
            "EXIF" to StickerMeta.exifFor("{\"sticker-pack-name\":\"Cats\",\"emojis\":[\"x\"],\"sound-sha256\":\"abc\"}"),
        )
        readEverything(good)
        assertEquals("Cats", StickerMeta.read(good)?.packName)
        val rnd = Random(7)
        repeat(60_000) {
            var b = good.copyOf()
            repeat(1 + rnd.nextInt(6)) { b[rnd.nextInt(b.size)] = rnd.nextInt(256).toByte() }
            if (rnd.nextInt(4) == 0) b = b.copyOf(rnd.nextInt(b.size + 1))
            readEverything(b)
        }
        assertTrue(true)
    }
}
