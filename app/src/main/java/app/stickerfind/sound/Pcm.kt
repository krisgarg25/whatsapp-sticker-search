package app.stickerfind.sound

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * A sound held in memory: mono, 16-bit, at [rate] samples a second. Everything the sound maker
 * does (trimming, drawing the wave, playing a preview) works on this, and only the finished clip
 * is encoded.
 */
class Pcm(val samples: ShortArray, val rate: Int) {
    val durationMs: Int get() = if (rate <= 0) 0 else (samples.size * 1000L / rate).toInt()

    fun indexAt(ms: Int): Int = (ms.toLong() * rate / 1000).toInt().coerceIn(0, samples.size)

    fun slice(startMs: Int, endMs: Int): Pcm {
        val a = indexAt(startMs)
        val b = indexAt(endMs).coerceAtLeast(a)
        return Pcm(samples.copyOfRange(a, b), rate)
    }

    /** Short fades at both ends, so a clip cut out of the middle of a sound never starts or ends on a click. */
    fun faded(ms: Int = FADE_MS): Pcm {
        val out = samples.copyOf()
        val n = min(out.size / 2, (ms.toLong() * rate / 1000).toInt())
        for (i in 0 until n) {
            val g = i.toFloat() / n
            out[i] = (out[i] * g).toInt().toShort()
            val j = out.size - 1 - i
            out[j] = (out[j] * g).toInt().toShort()
        }
        return Pcm(out, rate)
    }

    /** The same sound at [target] samples a second, by straight-line interpolation (fine for short clips). */
    fun resampled(target: Int): Pcm {
        if (target == rate || samples.isEmpty()) return this
        val n = max(1, (samples.size.toLong() * target / rate).toInt())
        val out = ShortArray(n)
        val step = rate.toDouble() / target
        for (i in 0 until n) {
            val pos = i * step
            val a = pos.toInt().coerceAtMost(samples.size - 1)
            val b = (a + 1).coerceAtMost(samples.size - 1)
            val f = pos - a
            out[i] = (samples[a] * (1 - f) + samples[b] * f).toInt().toShort()
        }
        return Pcm(out, target)
    }

    /** The loudest sample in each of [bins] equal parts of the sound, from 0 to 1: what the wave drawing shows. */
    fun peaks(bins: Int): FloatArray {
        val out = FloatArray(max(0, bins))
        if (samples.isEmpty() || bins <= 0) return out
        for (b in 0 until bins) {
            val from = (samples.size.toLong() * b / bins).toInt()
            val to = max(from + 1, (samples.size.toLong() * (b + 1) / bins).toInt()).coerceAtMost(samples.size)
            var peak = 0
            for (i in from until to) {
                val v = abs(samples[i].toInt())
                if (v > peak) peak = v
            }
            out[b] = peak / 32768f
        }
        return out
    }

    /** Where the sound proper starts: the first moment it rises above a whisper. 0 if it never does. */
    fun firstSoundMs(threshold: Float = 0.04f): Int {
        val limit = (threshold * 32768).toInt()
        for (i in samples.indices) {
            if (abs(samples[i].toInt()) >= limit) return (i * 1000L / rate).toInt()
        }
        return 0
    }

    /**
     * Turns a quiet sound up so its loudest moment sits just under full scale, up to [maxGain]
     * times louder. Phone recordings often come out timid next to WhatsApp's own sounds.
     */
    fun louder(maxGain: Float = 4f): Pcm {
        var peak = 0
        for (s in samples) peak = max(peak, abs(s.toInt()))
        if (peak == 0) return this
        val gain = min(maxGain, 0.89f * 32767f / peak)
        if (gain <= 1.02f) return this
        return Pcm(ShortArray(samples.size) { (samples[it] * gain).toInt().coerceIn(-32768, 32767).toShort() }, rate)
    }

    companion object {
        const val FADE_MS = 12

        /** Rates every AAC encoder takes; anything else is resampled to 48 kHz first. */
        val AAC_RATES = setOf(8000, 11025, 12000, 16000, 22050, 24000, 32000, 44100, 48000)

        /** Interleaved samples of [channels] channels, averaged down to one. */
        fun mono(interleaved: ShortArray, count: Int, channels: Int): ShortArray {
            if (channels <= 1) return interleaved.copyOf(count)
            val frames = count / channels
            return ShortArray(frames) { f ->
                var sum = 0
                for (c in 0 until channels) sum += interleaved[f * channels + c]
                (sum / channels).toShort()
            }
        }
    }
}

/**
 * The part of a sound that plays: where it starts and ends, in milliseconds. Pure arithmetic, so the
 * trimming rules can be checked without a phone.
 */
data class Trim(val startMs: Int, val endMs: Int) {
    val lengthMs: Int get() = endMs - startMs

    companion object {
        /** No clip shorter than this is worth sending. */
        const val MIN_MS = 300

        /**
         * Where a fresh sound starts out: from the moment it becomes audible, for as long as is
         * allowed or as the sound lasts.
         */
        fun initial(totalMs: Int, maxMs: Int, firstSoundMs: Int): Trim {
            // A moment before it, so the very start of the sound isn't clipped.
            val start = (firstSoundMs - 60).coerceIn(0, max(0, totalMs - min(totalMs, MIN_MS)))
            return Trim(start, min(totalMs, start + maxMs))
        }

        /** The window moved as a whole, so its start sits at [startMs], kept inside the sound. */
        fun moved(t: Trim, startMs: Int, totalMs: Int): Trim {
            val len = t.lengthMs
            val s = startMs.coerceIn(0, max(0, totalMs - len))
            return Trim(s, s + len)
        }

        /** One edge dragged: the window keeps at least [MIN_MS] and at most [maxMs], inside the sound. */
        fun resized(t: Trim, startMs: Int?, endMs: Int?, totalMs: Int, maxMs: Int): Trim {
            val minLen = min(MIN_MS, totalMs)
            var s = startMs ?: t.startMs
            var e = endMs ?: t.endMs
            s = s.coerceIn(0, totalMs)
            e = e.coerceIn(0, totalMs)
            if (startMs != null) {
                s = s.coerceIn(max(0, e - maxMs), max(0, e - minLen))
            } else {
                e = e.coerceIn(min(totalMs, s + minLen), min(totalMs, s + maxMs))
            }
            return Trim(s, e)
        }

        /** A sound of [totalMs] with a limit of [maxMs]: the window shrunk to fit if the limit got tighter. */
        fun fitted(t: Trim, totalMs: Int, maxMs: Int): Trim {
            val s = t.startMs.coerceIn(0, totalMs)
            val e = t.endMs.coerceIn(s, min(totalMs, s + maxMs))
            return Trim(s, e)
        }
    }
}
