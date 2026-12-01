package app.stickerfind.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class PcmTest {
    private fun tone(ms: Int, rate: Int = 48_000, amp: Double = 0.5, startMs: Int = 0): Pcm {
        val n = ms * rate / 1000
        val start = startMs * rate / 1000
        return Pcm(ShortArray(n) { i -> if (i < start) 0 else (sin(2 * PI * 440 * i / rate) * amp * 32767).toInt().toShort() }, rate)
    }

    @Test
    fun durationAndSlicesFollowTheSampleRate() {
        val p = tone(2000)
        assertEquals(2000, p.durationMs)
        val s = p.slice(500, 1500)
        assertEquals(1000, s.durationMs)
        assertEquals(48_000, s.samples.size)
        // Out-of-range slices are clamped, not crashes.
        assertEquals(0, p.slice(3000, 4000).samples.size)
    }

    @Test
    fun cutsFadeInAndOutSoTheyDoNotClick() {
        val p = Pcm(ShortArray(4800) { 20_000 }, 48_000).faded(10)
        assertEquals(0, p.samples.first().toInt())
        assertEquals(0, p.samples.last().toInt())
        assertEquals(20_000, p.samples[2400].toInt())
    }

    @Test
    fun resamplingKeepsTheLength() {
        val p = tone(1000, rate = 96_000)
        val r = p.resampled(48_000)
        assertEquals(48_000, r.rate)
        assertTrue(abs(r.durationMs - 1000) <= 1)
    }

    @Test
    fun peaksShowWhereTheSoundIsLoud() {
        val p = tone(1000, startMs = 500)
        val peaks = p.peaks(10)
        assertEquals(10, peaks.size)
        assertTrue(peaks.take(5).all { it == 0f })
        assertTrue(peaks.drop(5).all { it > 0.45f && it <= 0.51f })
    }

    @Test
    fun theStartOfTheSoundIsFoundPastLeadingSilence() {
        assertEquals(700.0, tone(2000, startMs = 700).firstSoundMs().toDouble(), 5.0)
        assertEquals(0, Pcm(ShortArray(4800), 48_000).firstSoundMs())
    }

    @Test
    fun quietSoundsAreTurnedUpButLoudOnesAreLeftAlone() {
        val quiet = tone(200, amp = 0.1).louder()
        val peak = quiet.samples.maxOf { abs(it.toInt()) }
        assertTrue("peak $peak", peak in 12_000..32_767)
        val loud = tone(200, amp = 0.95)
        assertTrue(loud.louder() === loud)
        val silent = Pcm(ShortArray(100), 48_000)
        assertTrue(silent.louder() === silent)
    }

    @Test
    fun stereoIsAveragedToMono() {
        val m = Pcm.mono(shortArrayOf(100, 300, -200, 200, 50, 50), 6, 2)
        assertEquals(listOf<Short>(200, 0, 50), m.toList())
    }
}
