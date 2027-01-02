package app.stickerfind.data

import android.content.Context
import android.util.Log

/**
 * Finding a sound by what it says or what it is for. A sound made here is known by its name, the
 * words it speaks (typed, or heard by the phone itself; see sound/Listener.kt) and the words the
 * user gave it; one that ships with the app by assets/packs/words.txt. Those are in English, and
 * [Lexicon] puts a search in any of the app's languages into English, so each needs describing once.
 */
object SoundWords {
    @Volatile
    private var ready: Map<String, String>? = null

    /** What is known about the ready-made sticker [file], whichever language its pack is in. */
    fun ofReady(ctx: Context, file: String): String {
        val all = ready ?: try {
            parse(ctx.assets.open("packs/words.txt").bufferedReader(Charsets.UTF_8).use { it.readLines() })
        } catch (e: Exception) {
            Log.w("SoundWords", "no words for the ready-made sounds", e)
            emptyMap()
        }.also { ready = it }
        return all[file.substringBeforeLast('.')].orEmpty()
    }

    fun parse(lines: List<String>): Map<String, String> =
        lines.filter { it.isNotBlank() && !it.startsWith("#") }.associate { it.substringBefore('|') to it.substringAfter('|') }

    fun ofMade(m: Made) = "${m.name} ${m.said} ${m.tags} ${m.heard}"

    /**
     * Whether [query] finds something described by [words]: every word typed begins one of its words,
     * or the same thing said in another language ([meaning]) is there in full.
     */
    fun matches(words: String, query: String, meaning: Lexicon.Meaning?): Boolean {
        val typed = Search.words(query)
        if (typed.isEmpty()) return true
        val known = Search.words(words).toSet()
        if (typed.all { t -> known.any { it.startsWith(t) } }) return true
        if (meaning == null) return false
        return (meaning.others + meaning.english).any { other -> Search.words(other).let { it.isNotEmpty() && known.containsAll(it) } }
    }
}
