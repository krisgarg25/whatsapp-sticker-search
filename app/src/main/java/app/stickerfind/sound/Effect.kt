package app.stickerfind.sound

import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Ways to change a voice before it goes on a sticker. All plain arithmetic on the samples, so they
 * work on any phone and nothing leaves it.
 */
enum class Effect {
    NONE, HIGH, DEEP, FAST, ECHO, ROBOT, BACKWARDS;

    /** How much longer (over 1) or shorter the sound comes out: a trimmed part has to move along with it. */
    val stretch: Double
        get() = when (this) {
            HIGH -> 1 / 1.45
            DEEP -> 1 / 0.74
            FAST -> 1 / 1.25
            else -> 1.0
        }

    fun on(p: Pcm): Pcm = when (this) {
        NONE -> p
        // Played faster or slower, which moves the pitch with it, as a tape would.
        HIGH, DEEP, FAST -> Pcm(p.samples, (p.rate / stretch).toInt()).resampled(p.rate)
        ECHO -> echo(p)
        ROBOT -> robot(p)
        BACKWARDS -> Pcm(p.samples.reversedArray(), p.rate)
    }

    private fun echo(p: Pcm): Pcm {
        val gap = p.rate * ECHO_MS / 1000
        val out = ShortArray(p.samples.size + gap * ECHOES)
        for (i in out.indices) {
            var v = 0f
            var level = 1f
            for (n in 0..ECHOES) {
                val at = i - gap * n
                if (at in p.samples.indices) v += p.samples[at] * level
                level *= ECHO_LEVEL
            }
            // The copies add up; brought down a little so loud ones don't crackle.
            out[i] = (v * 0.8f).toInt().coerceIn(-32768, 32767).toShort()
        }
        return Pcm(out, p.rate)
    }

    /** The voice switched on and off by a low hum, the classic film robot. */
    private fun robot(p: Pcm): Pcm = Pcm(
        ShortArray(p.samples.size) { i ->
            val hum = sin(2 * PI * ROBOT_HZ * i / p.rate)
            val gate = min(1.0, 0.15 + 1.1 * (if (hum > 0) hum else -hum))
            (p.samples[i] * hum.compareTo(0.0) * gate).toInt().coerceIn(-32768, 32767).toShort()
        },
        p.rate,
    )

    private companion object {
        const val ECHO_MS = 190
        const val ECHOES = 3
        const val ECHO_LEVEL = 0.45f
        const val ROBOT_HZ = 48.0
    }
}
