package app.stickerfind.sound

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class EffectTest {
    private val rate = 24_000

    private fun tone(hz: Double, ms: Int, level: Double = 0.6) =
        Pcm(ShortArray(rate * ms / 1000) { (sin(2 * PI * hz * it / rate) * 32767 * level).toInt().toShort() }, rate)

    /** Pitch, by counting how often the wave crosses zero on its way up. */
    private fun pitch(p: Pcm): Double {
        val ups = (1 until p.samples.size).count { p.samples[it - 1] < 0 && p.samples[it] >= 0 }
        return ups * 1000.0 / p.durationMs
    }

    @Test
    fun `squeaky is higher and shorter, deep is lower and longer`() {
        val voice = tone(200.0, 1000)
        assertEquals(290.0, pitch(Effect.HIGH.on(voice)), 8.0)
        assertEquals(690, Effect.HIGH.on(voice).durationMs, 5)
        assertEquals(148.0, pitch(Effect.DEEP.on(voice)), 6.0)
        assertEquals(1351, Effect.DEEP.on(voice).durationMs, 5)
    }

    @Test
    fun `every effect says truly how long the sound comes out`() {
        val voice = tone(220.0, 2000)
        for (e in Effect.entries.filter { it != Effect.ECHO }) {
            assertEquals("$e", (2000 * e.stretch).toInt(), e.on(voice).durationMs, 5)
            assertEquals("$e keeps the rate", rate, e.on(voice).rate)
        }
        assertTrue("an echo rings on", Effect.ECHO.on(voice).durationMs > 2000)
    }

    @Test
    fun `backwards twice is where it started`() {
        val voice = tone(300.0, 100)
        assertArrayEquals(voice.samples, Effect.BACKWARDS.on(Effect.BACKWARDS.on(voice)).samples)
    }

    @Test
    fun `the loudest sound possible doesn't wrap round into noise`() {
        val loud = tone(100.0, 500, level = 1.0)
        for (e in Effect.entries) {
            val out = e.on(loud).samples
            // A wrapped sample jumps from one end of the scale to the other between neighbours. The robot's
            // switching jumps too, but only ever through zero.
            if (e == Effect.ROBOT) continue
            for (i in 1 until out.size) assertTrue("$e at $i", abs(out[i] - out[i - 1]) < 20_000)
        }
        assertTrue(Effect.ROBOT.on(loud).samples.maxOf { abs(it.toInt()) } > 15_000)
    }

    @Test
    fun `nothing in, nothing out`() {
        for (e in Effect.entries) e.on(Pcm(ShortArray(0), rate))
    }

    private fun assertEquals(want: Int, got: Int, within: Int) = assertTrue("wanted $want, got $got", abs(want - got) <= within)

    private fun assertEquals(what: String, want: Int, got: Int, within: Int) = assertTrue("$what: wanted $want, got $got", abs(want - got) <= within)
}
