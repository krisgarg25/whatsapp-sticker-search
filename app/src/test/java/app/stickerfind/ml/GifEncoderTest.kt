package app.stickerfind.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Random

/**
 * Round-trips through the JDK's own GIF reader, which stands in for whatever WhatsApp uses.
 * That reader isn't on Android's compile classpath, so it is reached by name.
 */
class GifEncoderTest {
    private val clear = 0x00000000

    /** javax.imageio's GIF reader, opened on [gif]. Methods are looked up on the public types, not the hidden implementation. */
    private class Reader(gif: ByteArray) {
        private val imageIo = Class.forName("javax.imageio.ImageIO")
        private val readerType = Class.forName("javax.imageio.ImageReader")
        private val imageType = Class.forName("java.awt.image.BufferedImage")
        private val reader: Any = (imageIo.getMethod("getImageReadersByFormatName", String::class.java).invoke(null, "gif") as Iterator<*>).next()!!

        init {
            val input = imageIo.getMethod("createImageInputStream", Any::class.java).invoke(null, ByteArrayInputStream(gif))
            readerType.getMethod("setInput", Any::class.java).invoke(reader, input)
        }

        val frames: Int get() = readerType.getMethod("getNumImages", Boolean::class.javaPrimitiveType).invoke(reader, true) as Int

        fun pixels(i: Int): IntArray {
            val img = readerType.getMethod("read", Int::class.javaPrimitiveType).invoke(reader, i)!!
            val w = imageType.getMethod("getWidth").invoke(img) as Int
            val h = imageType.getMethod("getHeight").invoke(img) as Int
            val getRgb = imageType.getMethod("getRGB", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
            return IntArray(w * h) { p -> getRgb.invoke(img, p % w, p / w) as Int }
        }

        fun delay(i: Int): String {
            val meta = readerType.getMethod("getImageMetadata", Int::class.javaPrimitiveType).invoke(reader, i)!!
            val root = Class.forName("javax.imageio.metadata.IIOMetadata").getMethod("getAsTree", String::class.java)
                .invoke(meta, "javax_imageio_gif_image_1.0") as Element
            return (root.getElementsByTagName("GraphicControlExtension").item(0) as Element).getAttribute("delayTime")
        }
    }

    private fun encode(w: Int, h: Int, frames: List<GifEncoder.Frame>) =
        ByteArrayOutputStream().also { GifEncoder.encode(w, h, frames, it) }.toByteArray()

    @Test
    fun framesComeBackPixelForPixelWithTransparencyKept() {
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        val white = 0xFFFFFFFF.toInt()
        val a = IntArray(16 * 16) { if (it % 16 < 8) red else clear }
        val b = IntArray(16 * 16) { if (it / 16 < 8) blue else white }
        val out = Reader(encode(16, 16, listOf(GifEncoder.Frame(a, 80), GifEncoder.Frame(b, 120))))
        assertEquals(2, out.frames)
        assertTrue(a.contentEquals(out.pixels(0)))
        assertTrue(b.contentEquals(out.pixels(1)))
    }

    @Test
    fun survivesABusyFrameThatOverflowsTheDictionary() {
        // 200 colours scattered at random: far more distinct runs than the 4,096 codes LZW can hold at once.
        val random = Random(7)
        val colours = IntArray(200) { 0xFF000000.toInt() or ((it % 8) * 32 shl 16) or ((it / 8 % 8) * 32 shl 8) or (it / 64 * 32 + 8) }
        val frame = IntArray(200 * 200) { colours[random.nextInt(colours.size)] }
        val out = Reader(encode(200, 200, listOf(GifEncoder.Frame(frame, 40))))
        assertTrue(frame.contentEquals(out.pixels(0)))
    }

    @Test
    fun manyColoursAreReducedToTheNearestOfAtMost255() {
        // A smooth gradient has 4,096 colours here; every pixel should land close to where it started.
        val frame = IntArray(64 * 64) { 0xFF000000.toInt() or ((it % 64) * 4 shl 16) or ((it / 64) * 4 shl 8) or 0x80 }
        val out = Reader(encode(64, 64, listOf(GifEncoder.Frame(frame, 40)))).pixels(0)
        assertTrue(out.toSet().size <= 255)
        for (i in frame.indices) {
            val dr = ((frame[i] shr 16) and 0xFF) - ((out[i] shr 16) and 0xFF)
            val dg = ((frame[i] shr 8) and 0xFF) - ((out[i] shr 8) and 0xFF)
            assertTrue("pixel $i moved too far", dr * dr + dg * dg < 24 * 24)
        }
    }

    @Test
    fun writesTimingAndEndlessLooping() {
        val frame = IntArray(4) { 0xFF112233.toInt() }
        val gif = encode(2, 2, listOf(GifEncoder.Frame(frame, 80), GifEncoder.Frame(frame, 5)))
        val reader = Reader(gif)
        assertEquals("8", reader.delay(0))
        // 5 ms is faster than players honour; it's raised to the 20 ms floor.
        assertEquals("2", reader.delay(1))
        assertTrue(String(gif, Charsets.ISO_8859_1).contains("NETSCAPE2.0"))
    }
}
