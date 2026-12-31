package app.stickerfind.data

/**
 * What people look for in stickers, in every language the app speaks (assets/words/lexicon.txt). The
 * picture model knows English only, so a search in another language is put into English for it here,
 * on the phone; and a sticker that says the same thing in another of the user's languages is found too.
 *
 * One line per meaning, one column per language, in the order the first line gives. English is a
 * description for the picture model; the other columns are lists of words, separated by commas.
 */
class Lexicon(lines: List<String>) {
    /** [english] is for the picture model. [others] are other ways to say the same, to be looked for word for word. */
    data class Meaning(val english: String, val others: List<String>)

    private class Entry(val english: String, val words: Map<String, List<String>>)

    private val columns = lines.first().split('|').map { it.trim() }
    private val entries: List<Entry>

    /** Every phrase, tidied up, with the languages it belongs to and what it means in each. */
    private val phrases = HashMap<String, MutableMap<String, Entry>>()
    private var longest = 1

    init {
        entries = lines.drop(1).filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
            val cells = line.split('|')
            val words = columns.indices.associate { c ->
                val cell = cells.getOrElse(c) { "" }
                // What comes after a comma in English only helps the picture model.
                val all = if (c == 0) listOf(cell.substringBefore(',')) else cell.split(',')
                columns[c] to all.map(Search::normalize).filter { it.isNotEmpty() }
            }
            Entry(cells[0].trim(), words)
        }
        for (e in entries) {
            for ((language, words) in e.words) {
                for (w in words) {
                    phrases.getOrPut(w) { LinkedHashMap() }.putIfAbsent(language, e)
                    longest = maxOf(longest, w.count { it == ' ' } + 1)
                }
            }
        }
    }

    val languages: List<String> get() = columns

    /**
     * What [query] means to someone who types in [tongues], most used first. Words in a script of
     * their own are understood whoever types them; those in Latin letters only from the user's own
     * languages, or "gift" would be poison and "chat" a cat. Null if there is nothing to add.
     */
    fun look(query: String, tongues: List<String>): Meaning? {
        val tokens = Search.words(query)
        if (tokens.isEmpty() || tokens.size > MOST_WORDS) return null
        val order = (tongues + EN).distinct()
        entry(tokens.joinToString(" "), order)?.let { (language, e) ->
            val others = (listOf(EN) + order).distinct().flatMap { e.words[it].orEmpty() }.distinct() - tokens.joinToString(" ")
            return Meaning(if (language == EN) query else e.english, others)
        }
        val out = ArrayList<String>()
        var changed = false
        var at = 0
        while (at < tokens.size) {
            val n = (minOf(longest, tokens.size - at) downTo 1).firstOrNull { n -> entry(tokens.subList(at, at + n).joinToString(" "), order) != null }
            val found = n?.let { entry(tokens.subList(at, at + it).joinToString(" "), order) }
            if (n == null || found == null || found.first == EN) {
                out.addAll(tokens.subList(at, at + (n ?: 1)))
            } else {
                // Several things at once: the plain word for each, without the description.
                out.add(found.second.words.getValue(EN).first())
                changed = true
            }
            at += n ?: 1
        }
        if (!changed) return null
        val english = out.joinToString(" ")
        return Meaning(english, listOf(english))
    }

    private fun entry(phrase: String, tongues: List<String>): Pair<String, Entry>? {
        choose(phrases[phrase], tongues, phrase)?.let { return it }
        if (' ' in phrase || phrase.length < 4) return null
        // "gatos" for "gato", "кошку" for "кошка": the same word with another ending.
        for (stem in stems(phrase)) choose(phrases[stem], tongues, phrase)?.let { return it }
        return null
    }

    private fun stems(word: String): List<String> =
        if (isLatin(word)) {
            ENDINGS.filter { word.endsWith(it) && word.length - it.length >= 3 }.map { word.removeSuffix(it) }
        } else {
            val short = word.dropLast(1)
            listOf(short) + RUSSIAN.map { short + it } + RUSSIAN.map { word + it }
        }

    private fun choose(found: Map<String, Entry>?, tongues: List<String>, phrase: String): Pair<String, Entry>? {
        if (found == null) return null
        for (t in tongues) found[t]?.let { return t to it }
        return if (isLatin(phrase)) null else found.entries.first().let { it.key to it.value }
    }

    private fun isLatin(s: String) = s.first { it != ' ' } < '\u0250'

    companion object {
        const val EN = "en"
        private const val MOST_WORDS = 8

        /** Plurals and the like, where they are simply added to the word. */
        private val ENDINGS = listOf("s", "es", "n", "en", "e", "er", "i", "lar", "ler", "nya")
        private val RUSSIAN = listOf("а", "я", "ь")
    }
}
