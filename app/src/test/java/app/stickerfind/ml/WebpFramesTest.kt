package app.stickerfind.ml

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebpFramesTest {
    /** A 512x512 animation of four 120 ms frames. */
    private val animated = javaClass.getResourceAsStream("/animated.webp")!!.readBytes()

    @Test
    fun readsFrameCountSizeAndLength() {
        assertTrue(WebpFrames.isAnimated(animated))
        val info = WebpFrames.info(animated)
        assertNotNull(info)
        assertEquals(4, info!!.frames)
        assertEquals(512, info.width)
        assertEquals(512, info.height)
        assertEquals(480, info.durationMs)
    }

    @Test
    fun eachFrameBecomesAWellFormedWebpOfItsOwn() {
        val parsed = WebpFrames.parse(animated)!!
        for (frame in parsed.frames) {
            val file = WebpFrames.standalone(animated, frame)
            assertEquals("RIFF", String(file, 0, 4, Charsets.US_ASCII))
            assertEquals("WEBPVP8X", String(file, 8, 8, Charsets.US_ASCII))
            // RIFF's length field counts everything after itself.
            val declared = (file[4].toInt() and 0xFF) or ((file[5].toInt() and 0xFF) shl 8) or ((file[6].toInt() and 0xFF) shl 16)
            assertEquals(file.size - 8, declared)
            assertTrue(frame.x + frame.w <= parsed.width && frame.y + frame.h <= parsed.height)
        }
    }

    @Test
    fun ignoresThingsThatAreNotAnimations() {
        assertFalse(WebpFrames.isAnimated(ByteArray(10)))
        assertNull(WebpFrames.info("RIFF....WEBPVP8 ............".toByteArray(Charsets.US_ASCII)))
    }

    @Test
    fun aFileCutOffMidwayYieldsOnlyItsCompleteFrames() {
        val whole = WebpFrames.info(animated)!!.frames
        val cut = WebpFrames.info(animated.copyOf(animated.size / 2))?.frames ?: 0
        assertTrue(cut in 1 until whole)
    }
}
