package app.stickerfind.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.io.File

/**
 * Plays sticker sounds the way WhatsApp does: three times over, then quiet. Only one sound plays at
 * a time anywhere in the app, and music playing elsewhere is turned down while it does.
 */
object Playback {
    /** WhatsApp plays a sound sticker's clip three times, matching the animation's three loops. */
    const val TIMES = 3

    private val main = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var track: AudioTrack? = null
    private var focus: AudioFocusRequest? = null
    private var onStopped: (() -> Unit)? = null
    private var tick: Runnable? = null

    /** What is playing now: a file path, or a caller's own key for a sound still being edited. */
    var playing: String? = null
        private set

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /**
     * Plays a saved clip [times] times. [onStop] is called once it finishes or is stopped, so a
     * button can change back from "stop" to "play".
     */
    fun playFile(ctx: Context, file: File, times: Int = TIMES, onStop: () -> Unit = {}): Boolean =
        play(ctx, file.path, times, onStop) { it.setDataSource(file.path) }

    /** The same for a sound that ships inside the app; [path] is where it is among the app's assets. */
    fun playAsset(ctx: Context, path: String, times: Int = TIMES, onStop: () -> Unit = {}): Boolean =
        play(ctx, path, times, onStop) { p -> ctx.assets.openFd(path).use { p.setDataSource(it.fileDescriptor, it.startOffset, it.length) } }

    private fun play(ctx: Context, key: String, times: Int, onStop: () -> Unit, source: (MediaPlayer) -> Unit): Boolean {
        stop()
        val p = MediaPlayer()
        return try {
            p.setAudioAttributes(attributes)
            source(p)
            p.prepare()
            var left = times
            p.setOnCompletionListener {
                left--
                if (left > 0) {
                    it.seekTo(0)
                    it.start()
                } else {
                    stop()
                }
            }
            player = p
            playing = key
            onStopped = onStop
            takeFocus(ctx)
            p.start()
            true
        } catch (e: Exception) {
            p.release()
            false
        }
    }

    /**
     * Plays part of a sound being edited, [times] times, telling [onPosition] where it has got to
     * (in milliseconds from the start of the whole sound) so the wave can show a moving line.
     */
    fun playPcm(
        ctx: Context,
        key: String,
        pcm: Pcm,
        trim: Trim,
        times: Int = 1,
        onPosition: (Int) -> Unit = {},
        onStop: () -> Unit = {},
    ): Boolean {
        stop()
        val clip = pcm.slice(trim.startMs, trim.endMs).faded()
        if (clip.samples.isEmpty()) return false
        val t = try {
            AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(clip.rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(clip.samples.size * 2)
                .build()
        } catch (e: Exception) {
            return false
        }
        if (t.write(clip.samples, 0, clip.samples.size) < 0) {
            t.release()
            return false
        }
        if (times > 1) t.setLoopPoints(0, clip.samples.size, times - 1)
        track = t
        playing = key
        onStopped = onStop
        takeFocus(ctx)
        val totalFrames = clip.samples.size.toLong() * times
        // By the clock too: should a phone report the head differently, playback still ends on time.
        val until = android.os.SystemClock.uptimeMillis() + clip.durationMs.toLong() * times + 400
        val r = object : Runnable {
            override fun run() {
                val tr = track ?: return
                val head = tr.playbackHeadPosition.toLong()
                // The head counts frames played in total, across every repeat.
                if (head >= totalFrames || tr.playState != AudioTrack.PLAYSTATE_PLAYING || android.os.SystemClock.uptimeMillis() > until) {
                    stop()
                    return
                }
                onPosition(trim.startMs + ((head % clip.samples.size) * 1000 / clip.rate).toInt())
                main.postDelayed(this, 30)
            }
        }
        tick = r
        t.play()
        main.postDelayed(r, 30)
        return true
    }

    fun stop() {
        tick?.let { main.removeCallbacks(it) }
        tick = null
        player?.let {
            try {
                it.stop()
            } catch (e: Exception) {
                // Not started.
            }
            it.release()
        }
        player = null
        track?.let {
            try {
                it.stop()
            } catch (e: Exception) {
                // Not started.
            }
            it.release()
        }
        track = null
        playing = null
        val done = onStopped
        onStopped = null
        dropFocus()
        done?.invoke()
    }

    private var audio: AudioManager? = null

    private fun takeFocus(ctx: Context) {
        val am = ctx.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio = am
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change -> if (change == AudioManager.AUDIOFOCUS_LOSS) main.post { stop() } }
            .build()
        focus = req
        am.requestAudioFocus(req)
    }

    private fun dropFocus() {
        val req = focus ?: return
        audio?.abandonAudioFocusRequest(req)
        focus = null
    }
}
