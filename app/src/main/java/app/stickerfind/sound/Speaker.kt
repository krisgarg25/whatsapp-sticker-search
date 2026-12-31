package app.stickerfind.sound

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import app.stickerfind.R
import java.io.File
import java.util.Locale

/** What a spoken sticker says, and the engine's name for the voice that says it: enough to say it again another way. */
data class Said(val text: String, val voice: String)

/**
 * Has the phone's own speech engine say something, into a sound rather than out of the speaker.
 * Only voices that work on the phone itself are offered: some engines also have ones that send the
 * words to a server to be spoken, and what is typed here stays here.
 */
class Speaker(ctx: Context, private val onReady: (Speaker) -> Unit) {
    private val app = ctx.applicationContext
    private var ready = false
    private val engine: TextToSpeech = TextToSpeech(app) { status ->
        ready = status == TextToSpeech.SUCCESS
        onReady(this)
    }

    class Language(val locale: Locale, val voices: List<Voice>) {
        val name: String get() = locale.getDisplayName(locale).replaceFirstChar { it.titlecase(locale) }
    }

    /** What the phone can speak without the internet, the phone's own language first. */
    val languages: List<Language>
        get() {
            // An engine that has only just started may have nothing to say about itself yet.
            if (known.isEmpty() && ready) known = look()
            return known
        }
    private var known: List<Language> = emptyList()

    private fun look(): List<Language> {
        val usable = try {
            engine.voices.orEmpty().filter { v ->
                !v.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features.orEmpty()
            }
        } catch (e: Exception) {
            // Some engines trip over being asked.
            Log.w(TAG, "couldn't list the voices", e)
            emptyList()
        }
        val home = Locale.getDefault()
        return usable.groupBy { it.locale }
            .map { (locale, voices) -> Language(locale, distinct(voices).sortedWith(compareByDescending<Voice> { it.quality }.thenBy { it.name })) }
            .sortedWith(
                compareByDescending<Language> { it.locale == home }
                    .thenByDescending { it.locale.language == home.language }
                    .thenBy { it.name },
            )
    }

    /** Google's engine lists its standard voice twice, the second time as "en-US-language". */
    private fun distinct(voices: List<Voice>) = voices.filterNot { it.name.endsWith("-language") }.ifEmpty { voices }

    /** The last few things said, so that a voice just heard can be used, or heard again, at once. */
    private val said = object : LinkedHashMap<Said, Pcm>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Said, Pcm>) = size > MOST_KEPT
    }

    /** Says [text] with [voice]; [done] gets the sound, or null if the engine couldn't. Usually not called on the main thread. */
    fun say(text: String, voice: Voice, done: (Pcm?) -> Unit) {
        val what = Said(text, voice.name)
        synchronized(said) { said[what] }?.let {
            current = ""
            done(it)
            return
        }
        // Each has a file of its own: one given up on halfway may still be writing to its.
        val file = File(app.cacheDir, "spoken-${++count % 4}.wav")
        file.delete()
        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(id: String?) = Unit

                override fun onDone(id: String?) {
                    if (id != current) return
                    val pcm = try {
                        AudioCodec.decode(app, Uri.fromFile(file))
                    } catch (e: Throwable) {
                        Log.w(TAG, "couldn't read what was spoken", e)
                        null
                    }
                    file.delete()
                    if (pcm != null && pcm.samples.isNotEmpty()) synchronized(said) { said[what] = pcm }
                    done(pcm)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) {
                    if (id == current) done(null)
                }

                override fun onError(id: String?, code: Int) {
                    Log.w(TAG, "the speech engine gave up: $code")
                    if (id == current) done(null)
                }
            },
        )
        engine.stop()
        engine.voice = voice
        current = "say-$count"
        if (engine.synthesizeToFile(text, null, file, current) != TextToSpeech.SUCCESS) done(null)
    }

    @Volatile
    private var current = ""
    private var count = 0

    fun close() {
        current = ""
        engine.shutdown()
    }

    companion object {
        private const val TAG = "StickerSound"
        private const val MOST_KEPT = 12

        /** Something for a voice to say before any words are typed, in its own language. */
        fun greeting(ctx: Context, locale: Locale): String {
            val there = ctx.createConfigurationContext(Configuration(ctx.resources.configuration).apply { setLocale(locale) })
            // Where the app has no text in that language, the language's own name does.
            val known = Locale.forLanguageTag(there.getString(R.string.language_tag)).language == locale.language
            return if (known) there.getString(R.string.speak_sample) else locale.getDisplayLanguage(locale)
        }

        /** About as much as fits in WhatsApp's ten seconds, with some to trim. */
        const val MOST_LETTERS = 160
    }
}
