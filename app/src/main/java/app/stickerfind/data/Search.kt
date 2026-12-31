package app.stickerfind.data

import java.text.Normalizer
import kotlin.math.abs

object Search {
    /** Accents on Latin and Cyrillic letters, and Arabic's vowel marks, hamzas and stretching. */
    private val ACCENTS = Regex("[\\u0300-\\u036f\\u0640\\u064b-\\u065f\\u0670]")
    private val SEPARATORS = Regex("[^\\p{L}\\p{M}\\p{N}]+")

    /** Letters people type one for the other: Arabic's and Urdu's own forms of the same letter, and a few European ones. */
    private val SAME = mapOf(
        'ى' to "ي", 'ی' to "ي", 'ک' to "ك", 'ہ' to "ه", 'ھ' to "ه", 'ۃ' to "ه", 'ة' to "ه", 'ں' to "ن",
        'ß' to "ss", 'ı' to "i", 'œ' to "oe", 'æ' to "ae", 'ø' to "o",
    )

    /** Lowercase, strip accents, and collapse anything that isn't a letter or digit to one space. */
    fun normalize(s: String): String {
        val plain = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(ACCENTS, "").replace(SEPARATORS, " ").trim()
        if (plain.none { it in SAME }) return plain
        return buildString { for (c in plain) append(SAME[c] ?: c) }
    }

    fun words(s: String): List<String> = normalize(s).split(' ').filter { it.isNotEmpty() }

    private val LOOKALIKES = mapOf('0' to 'o', '1' to 'l', '3' to 'e', '4' to 'a', '5' to 's', '7' to 't', '8' to 'b')

    /**
     * OCR often reads chunky lettering as digits ("LOL" comes back as "101"). Returns the
     * letter spelling of every word that has digits in it, with a leading space, or "".
     */
    fun digitsAsLetters(normalized: String): String {
        val out = StringBuilder()
        for (w in normalized.split(' ')) {
            if (w.none { it in LOOKALIKES }) continue
            out.append(' ').append(w.map { LOOKALIKES[it] ?: it }.joinToString(""))
        }
        return out.toString()
    }

    /**
     * Every word of [q] has to match the sticker somewhere. Tags outrank recognised text, which
     * outranks picture labels; a near-miss spelling still matches but ranks last, since OCR on
     * stickers is noisy.
     */
    fun query(all: List<Sticker>, q: String, limit: Int = 300): List<Sticker> {
        val tokens = words(q)
        if (tokens.isEmpty()) {
            return all.sortedWith(compareByDescending<Sticker> { it.lastUsed }.thenByDescending { it.modified })
                .take(limit)
        }
        val scored = ArrayList<Pair<Sticker, Int>>()
        for (s in all) {
            var total = 0
            var matched = true
            for (t in tokens) {
                val sc = score(s, t)
                if (sc == 0) {
                    matched = false
                    break
                }
                total += sc
            }
            if (matched) scored.add(s to total + minOf(s.uses, 20) * 2)
        }
        return scored
            .sortedWith(
                compareByDescending<Pair<Sticker, Int>> { it.second }
                    .thenByDescending { it.first.lastUsed }
                    .thenByDescending { it.first.modified },
            )
            .take(limit)
            .map { it.first }
    }

    /** Stickers with every word of [phrase] on them or in their tags, spelled out in full: for words the user didn't type, a guess isn't enough. */
    fun exactly(all: List<Sticker>, phrase: String): List<Sticker> {
        val tokens = words(phrase)
        if (tokens.isEmpty()) return emptyList()
        return all.filter { s -> tokens.all { it in s.textWords || it in s.tagWords } }
    }

    private fun score(s: Sticker, t: String): Int {
        var best = 0
        for (w in s.tagWords) {
            val sc = when {
                w == t -> 120
                w.startsWith(t) -> 100
                w.contains(t) -> 80
                else -> 0
            }
            if (sc > best) best = sc
        }
        if (best > 0) return best

        for (w in s.textWords) {
            if (w.startsWith(t)) return if (w.length == t.length) 70 else 60
        }
        if (s.textNorm.contains(t)) return 40

        for (w in s.labelWords) {
            if (w.startsWith(t)) return 20
        }

        // Short words are one typo away from too many other words ("chai" vs "hai") to guess at.
        if (t.length >= 5) {
            val max = if (t.length >= 8) 2 else 1
            for (w in s.tagWords) if (w.length >= 5 && near(w, t, max)) return 25
            for (w in s.textWords) if (w.length >= 5 && near(w, t, max)) return 25
        }
        return 0
    }

    private fun near(a: String, b: String, max: Int): Boolean =
        abs(a.length - b.length) <= max && editDistance(a, b) <= max

    private fun editDistance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val tmp = prev
            prev = cur
            cur = tmp
        }
        return prev[b.length]
    }
}
