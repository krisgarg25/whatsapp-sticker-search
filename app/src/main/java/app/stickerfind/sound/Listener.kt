package app.stickerfind.sound

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.annotation.RequiresApi
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Writes down the words in a sound, so that it can be searched for by them. Done by the phone's own
 * speech recognition, and only the kind that works on the phone itself: the sound goes nowhere. It
 * knows the languages the user has downloaded for it, and each of theirs is tried in turn.
 * Needs Android 13, where a file can be listened to instead of the microphone. Main thread only.
 */
object Listener {
    private const val TAG = "Listener"
    private const val RATE = 16_000

    /** One sound, one language. Some engines never answer. */
    private const val GIVE_UP_MS = 15_000L
    private const val MOST_LANGUAGES = 3

    /** The service was busy or went away; it is usually back in a moment. */
    private val PASSING = setOf(SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_SERVER_DISCONNECTED, SpeechRecognizer.ERROR_TOO_MANY_REQUESTS)

    private val ui by lazy { Handler(Looper.getMainLooper()) }
    private val io = Executors.newSingleThreadExecutor()
    private var busy = false

    /** Whether this phone can do it at all. */
    fun exists(ctx: Context) = Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)

    /** Android asks for the microphone permission for any speech recognition, though the microphone stays off. */
    fun allowed(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** [done] hears the words in [sound], "" if there are none, or null if it couldn't be listened to. [tongues] are the user's languages. */
    fun hear(ctx: Context, sound: File, tongues: List<String>, done: (String?) -> Unit) {
        if (Build.VERSION.SDK_INT < 33 || busy || !exists(ctx) || !allowed(ctx)) return done(null)
        busy = true
        val app = ctx.applicationContext
        val answer = { words: String? ->
            busy = false
            done(words)
        }
        io.execute {
            val raw = File(app.cacheDir, "listen.pcm")
            val ok = try {
                val pcm = AudioCodec.decode(app, Uri.fromFile(sound)).resampled(RATE)
                val bytes = ByteBuffer.allocate(pcm.samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                bytes.asShortBuffer().put(pcm.samples)
                raw.writeBytes(bytes.array())
                true
            } catch (e: Exception) {
                Log.w(TAG, "can't read the sound", e)
                false
            }
            ui.post {
                // One recogniser from beginning to end. They share a connection to the phone's service, and
                // closing one takes it away from the next, whose answer is then lost.
                val r = if (ok) open(app) else null
                if (r == null) return@post answer(null)
                languages(app, r, tongues) { found ->
                    each(r, raw, found, null, 0f) { words ->
                        r.destroy()
                        raw.delete()
                        answer(words)
                    }
                }
            }
        }
    }

    /** The user's languages the phone can already understand without the internet. */
    @RequiresApi(33)
    private fun languages(app: Context, r: SpeechRecognizer, tongues: List<String>, then: (List<String>) -> Unit) {
        var over = false
        fun end(list: List<String>) {
            if (over) return
            over = true
            then(list)
        }
        ui.postDelayed({ end(emptyList()) }, GIVE_UP_MS)
        try {
            r.checkRecognitionSupport(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH),
                app.mainExecutor,
                object : RecognitionSupportCallback {
                    override fun onSupportResult(s: RecognitionSupport) = end(choose(s.installedOnDeviceLanguages, tongues, Locale.getDefault()))

                    override fun onError(error: Int) {
                        Log.i(TAG, "no list of languages: $error")
                        end(emptyList())
                    }
                },
            )
        } catch (e: Exception) {
            Log.w(TAG, "can't ask for languages", e)
            end(emptyList())
        }
    }

    /** One of [installed] for each of [tongues], in that order; the user's own country first where there are several. */
    internal fun choose(installed: List<String>, tongues: List<String>, home: Locale): List<String> = tongues
        // Hinglish is spoken Hindi.
        .map { it.substringBefore('-') }.distinct()
        .mapNotNull { t ->
            val same = installed.filter { Locale.forLanguageTag(it.replace('_', '-')).language == t }
            same.firstOrNull { Locale.forLanguageTag(it.replace('_', '-')).country == home.country } ?: same.firstOrNull()
        }
        .take(MOST_LANGUAGES)

    /** Tries [left] one after another and keeps what was understood with the most confidence. */
    @RequiresApi(33)
    private fun each(r: SpeechRecognizer, raw: File, left: List<String>, best: String?, sure: Float, done: (String?) -> Unit) {
        if (left.isEmpty()) return done(best)
        one(r, raw, left.first(), again = true) { words, confidence ->
            // The first of two equals wins: that is the language the user uses more.
            val better = words != null && (best.isNullOrEmpty() || words.isNotEmpty() && confidence > sure)
            each(r, raw, left.drop(1), if (better) words else best, if (better) confidence else sure, done)
        }
    }

    @RequiresApi(33)
    private fun one(r: SpeechRecognizer, raw: File, language: String, again: Boolean, done: (String?, Float) -> Unit) {
        val fd = try {
            ParcelFileDescriptor.open(raw, ParcelFileDescriptor.MODE_READ_ONLY)
        } catch (e: Exception) {
            return done(null, 0f)
        }
        var over = false
        fun end(words: String?, confidence: Float) {
            if (over) return
            over = true
            fd.close()
            // Not from within its own answer: it isn't ready for the next one until it has finished giving this.
            ui.post { done(words, confidence) }
        }
        r.setRecognitionListener(
            object : RecognitionListener {
                /** What has been understood so far. Some phones (a Galaxy S25 for one) say it only here, and end with an empty answer. */
                private var soFar = ""

                override fun onResults(results: Bundle) {
                    val words = heard(results).ifEmpty { soFar }
                    end(words, results.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull() ?: 0f)
                }

                override fun onError(error: Int) {
                    if (again && !over && error in PASSING) {
                        over = true
                        fd.close()
                        ui.postDelayed({ one(r, raw, language, again = false, done) }, 500)
                        return
                    }
                    val nothingSaid = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    if (!nothingSaid) Log.i(TAG, "$language: error $error")
                    end(soFar.ifEmpty { if (nothingSaid) "" else null }, 0f)
                }

                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onPartialResults(partialResults: Bundle?) {
                    heard(partialResults).let { if (it.isNotEmpty()) soFar = it }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            },
        )
        ui.postDelayed({
            if (!over) r.cancel()
            end(null, 0f)
        }, GIVE_UP_MS)
        try {
            r.startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, fd)
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, RATE),
            )
        } catch (e: Exception) {
            Log.w(TAG, "can't listen", e)
            end(null, 0f)
        }
    }

    private fun heard(answer: Bundle?) = answer?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()

    @RequiresApi(31)
    private fun open(app: Context): SpeechRecognizer? = try {
        SpeechRecognizer.createOnDeviceSpeechRecognizer(app)
    } catch (e: Exception) {
        Log.w(TAG, "no recogniser on this phone", e)
        null
    }
}
