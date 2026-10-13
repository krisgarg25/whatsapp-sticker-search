package app.stickerfind.ml

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebpWriterTest {
    /** A 512x512 animation of four 120 ms frames. */
    private val animated = javaClass.getResourceAsStream("/animated.webp")!!.readBytes()

    private fun frameBytes(b: ByteArray, f: WebpFrames.Frame) = b.copyOfRange(f.dataStart, f.dataStart + f.dataLength)

    @Test
    fun aStickerThatKeepsToTheRulesPasses() {
        val verdict = WebpWriter.check(animated)
        assertTrue(verdict.problems.toString(), verdict.ok)
        assertEquals(4, verdict.frames)
        assertTrue(verdict.moving && verdict.rightSize)
    }

    @Test
    fun theWrongCanvasIsNamedAsTheProblem() {
        val bigger = WebpWriter.recanvas(animated, 640)!!
        val verdict = WebpWriter.check(bigger)
        assertFalse(verdict.ok)
        assertEquals(listOf("640x640, not 512x512"), verdict.problems)
    }

    @Test
    fun paddingMovesEveryFrameToTheMiddleAndLeavesThePictureAlone() {
        val before = WebpFrames.parse(animated)!!
        val padded = WebpWriter.recanvas(animated, 640)!!
        val after = WebpFrames.parse(padded)!!
        assertEquals(animated.size, padded.size)
        assertEquals(640, after.width)
        assertEquals(640, after.height)
        assertEquals(before.frames.size, after.frames.size)
        for ((old, new) in before.frames.zip(after.frames)) {
            assertEquals(old.x + 64, new.x)
            assertEquals(old.y + 64, new.y)
            assertEquals(old.w, new.w)
            assertEquals(old.h, new.h)
            assertEquals(old.durationMs, new.durationMs)
            assertArrayEquals(frameBytes(animated, old), frameBytes(padded, new))
        }
    }

    @Test
    fun aCanvasThatIsAlreadyTooBigCannotBePadded() {
        assertNull(WebpWriter.recanvas(animated, 256))
    }

    @Test
    fun shortFramesAreLengthenedAndLongLoopsSpedUp() {
        assertEquals(listOf(8, 8, 100), WebpWriter.legalDurations(listOf(0, 5, 100)))
        val long = WebpWriter.legalDurations(List(20) { 1000 })
        assertTrue(long.sum() <= WebpWriter.MAX_TOTAL_MS)
        assertEquals(20, long.size)
        // Sped up evenly, not cut short.
        assertTrue(long.all { it == 500 })
    }

    @Test
    fun manyTinyFramesInALongLoopStillComeOutLegal() {
        val out = WebpWriter.legalDurations(List(149) { 1 } + 60_000)
        assertTrue(out.all { it >= WebpWriter.MIN_FRAME_MS })
        assertTrue(out.sum() <= WebpWriter.MAX_TOTAL_MS)
    }

    @Test
    fun aStillFramesPictureChunksAreLiftedOutWhole() {
        val parsed = WebpFrames.parse(animated)!!
        for (f in parsed.frames) {
            val still = WebpFrames.standalone(animated, f)
            assertEquals(f.w to f.h, WebpWriter.stillSize(still))
            val data = WebpWriter.frameData(still)!!
            val original = frameBytes(animated, f)
            assertArrayEquals(original, data.copyOf(original.size))
            assertEquals(0, data.size % 2)
        }
    }

    @Test
    fun anAssembledAnimationReadsBackAsWhatWentIn() {
        val parsed = WebpFrames.parse(animated)!!
        val frames = parsed.frames.mapIndexed { i, f ->
            WebpWriter.Frame(WebpWriter.frameData(WebpFrames.standalone(animated, f))!!, 50 + i)
        }
        val exif = byteArrayOf(1, 2, 3)
        val out = WebpWriter.assemble(512, 512, frames, exif)
        assertEquals(WebpWriter.assembledSize(frames, exif), out.size)
        // RIFF's length field counts everything after itself.
        val declared = (out[4].toInt() and 0xFF) or ((out[5].toInt() and 0xFF) shl 8) or ((out[6].toInt() and 0xFF) shl 16)
        assertEquals(out.size - 8, declared)

        val back = WebpFrames.parse(out)
        assertNotNull(back)
        assertEquals(512, back!!.width)
        assertEquals(512, back.height)
        assertEquals(listOf(50, 51, 52, 53), back.frames.map { it.durationMs })
        assertTrue(back.frames.all { it.x == 0 && it.y == 0 && it.w == 512 && it.h == 512 && !it.blend })
        for ((made, read) in frames.zip(back.frames)) assertArrayEquals(made.data, frameBytes(out, read))
        assertArrayEquals(exif, WebpWriter.chunk(out, "EXIF"))
        assertTrue(WebpWriter.check(out).ok)
    }

    @Test
    fun aStillGetsItsDetailsBack() {
        val f = WebpFrames.parse(animated)!!.frames[0]
        val still = WebpFrames.standalone(animated, f)
        val exif = "pack details".toByteArray()
        val out = WebpWriter.withExif(still, exif)
        assertEquals(f.w to f.h, WebpWriter.stillSize(out))
        assertArrayEquals(exif, WebpWriter.chunk(out, "EXIF"))
        assertArrayEquals(WebpWriter.frameData(still), WebpWriter.frameData(out))
        assertEquals(out.size - 8, (out[4].toInt() and 0xFF) or ((out[5].toInt() and 0xFF) shl 8) or ((out[6].toInt() and 0xFF) shl 16))
    }

    @Test
    fun junkIsReportedNotCrashedOn() {
        assertFalse(WebpWriter.check(ByteArray(40)).ok)
        assertNull(WebpWriter.frameData(ByteArray(40)))
        assertNull(WebpWriter.recanvas(ByteArray(40)))
    }
}
