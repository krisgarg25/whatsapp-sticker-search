package app.stickerfind.sound

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.Process
import kotlin.math.sqrt

/**
 * Records from the microphone into memory, for at most [maxMs]. Nothing is written anywhere until
 * the user keeps the recording, and the microphone is only open between [start] and [stop].
 *
 * [onLevel] gets how loud the last moment was (0 to 1) and how long the recording is so far, about
 * twenty times a second, on the main thread. [onFull] is called if the time runs out.
 */
class Recorder(
    private val maxMs: Int,
    private val onLevel: (level: Float, elapsedMs: Int) -> Unit,
    private val onFull: () -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var running = false
    private var thread: Thread? = null
    private var record: AudioRecord? = null
    private var data = ShortArray(RATE * 2)
    private var size = 0

    val recording get() = running

    /** False if the microphone couldn't be opened (no permission, or another app has it). */
    @SuppressLint("MissingPermission") // The caller asks for the microphone first; without it this returns false.
    fun start(): Boolean {
        if (running) return true
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) return false
        val r = try {
            AudioRecord(MediaRecorder.AudioSource.MIC, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, RATE / 5 * 2))
        } catch (e: Exception) {
            return false
        }
        if (r.state != AudioRecord.STATE_INITIALIZED) {
            r.release()
            return false
        }
        try {
            r.startRecording()
        } catch (e: Exception) {
            r.release()
            return false
        }
        if (r.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            r.release()
            return false
        }
        record = r
        size = 0
        data = ShortArray(RATE * (maxMs / 1000 + 1))
        running = true
        thread = Thread({ loop(r) }, "sticker-record").apply { start() }
        return true
    }

    private fun loop(r: AudioRecord) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val chunk = ShortArray(RATE / 20)
        val limit = (maxMs.toLong() * RATE / 1000).toInt()
        while (running) {
            val n = r.read(chunk, 0, chunk.size)
            if (n <= 0) continue
            val take = minOf(n, limit - size)
            if (take > 0) {
                synchronized(this) {
                    if (size + take > data.size) data = data.copyOf(size + take)
                    System.arraycopy(chunk, 0, data, size, take)
                    size += take
                }
            }
            var sum = 0.0
            for (i in 0 until n) sum += chunk[i].toDouble() * chunk[i]
            // Speech sits around -20 dBFS; scaled so normal talking fills most of the meter.
            val level = (sqrt(sum / n) / 32768 * 4).toFloat().coerceIn(0f, 1f)
            val elapsed = (size * 1000L / RATE).toInt()
            main.post { onLevel(level, elapsed) }
            if (size >= limit) {
                running = false
                main.post { onFull() }
            }
        }
    }

    /** Stops and returns what was recorded (possibly nothing). Safe to call twice. */
    fun stop(): Pcm {
        running = false
        thread?.join(500)
        thread = null
        record?.let {
            try {
                it.stop()
            } catch (e: Exception) {
                // Already stopped.
            }
            it.release()
        }
        record = null
        return synchronized(this) { Pcm(data.copyOf(size), RATE) }
    }

    companion object {
        /** CD rate, which every phone's microphone path supports and AAC encodes directly. */
        const val RATE = 44_100
    }
}
