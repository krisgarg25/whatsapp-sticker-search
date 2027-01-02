package app.stickerfind.ml

import java.text.Normalizer

/**
 * CLIP's byte-pair tokenizer. [vocab] is one token per line in id order and [merges] is one
 * "left right" pair per line in priority order (both in assets/models). The rarest pieces have been
 * left out (tools/shrink_words.py); a word that needs one is spelled with smaller ones.
 */
class ClipTokenizer(vocab: List<String>, merges: List<String>) {
    private val ids = HashMap<String, Int>(vocab.size * 2)
    private val ranks = HashMap<String, Int>(merges.size * 2)
    private val byteSymbols = byteTable()
    private val cache = HashMap<String, List<Int>>()

    init {
        vocab.forEachIndexed { i, token -> ids[token] = i }
        merges.forEachIndexed { i, pair -> ranks[pair] = i }
    }

    /** The marks for where a text starts and ends are the last two pieces. The model finds the end by its being the highest. */
    val start = vocab.size - 2
    val end = vocab.size - 1

    /** Start token, the text, end token, then zero padding out to [length]. */
    fun encode(text: String, length: Int = CONTEXT): LongArray {
        val clean = Normalizer.normalize(text, Normalizer.Form.NFC).replace(SPACES, " ").lowercase()
        val tokens = ArrayList<Int>()
        tokens.add(start)
        for (piece in PIECES.findAll(clean)) tokens.addAll(bpe(piece.value))
        val body = tokens.take(length - 1)
        return LongArray(length) { i ->
            when {
                i < body.size -> body[i].toLong()
                i == body.size -> end.toLong()
                else -> 0L
            }
        }
    }

    private fun bpe(word: String): List<Int> = cache.getOrPut(word) {
        val symbols = word.toByteArray(Charsets.UTF_8).mapTo(ArrayList()) { byteSymbols[it.toInt() and 0xFF] }
        if (symbols.isEmpty()) return@getOrPut emptyList()
        symbols[symbols.lastIndex] = symbols.last() + END_OF_WORD
        while (symbols.size > 1) {
            var best = -1
            var bestRank = Int.MAX_VALUE
            for (i in 0 until symbols.size - 1) {
                val rank = ranks[symbols[i] + " " + symbols[i + 1]] ?: continue
                if (rank < bestRank) {
                    bestRank = rank
                    best = i
                }
            }
            if (best < 0) break
            val left = symbols[best]
            val right = symbols[best + 1]
            var i = 0
            while (i < symbols.size - 1) {
                if (symbols[i] == left && symbols[i + 1] == right) {
                    symbols[i] = left + right
                    symbols.removeAt(i + 1)
                }
                i++
            }
        }
        symbols.map { ids[it] ?: end }
    }

    /** GPT-2's byte-to-printable-character table, which CLIP's vocabulary is written in. */
    private fun byteTable(): Array<String> {
        val printable = (0x21..0x7E) + (0xA1..0xAC) + (0xAE..0xFF)
        val table = arrayOfNulls<String>(256)
        for (b in printable) table[b] = String(Character.toChars(b))
        var next = 256
        for (b in 0..255) {
            if (table[b] == null) table[b] = String(Character.toChars(next++))
        }
        return Array(256) { table[it]!! }
    }

    companion object {
        const val CONTEXT = 77
        private const val END_OF_WORD = "</w>"
        private val SPACES = Regex("\\s+")
        private val PIECES = Regex("'s|'t|'re|'ve|'m|'ll|'d|[\\p{L}]+|[\\p{N}]|[^\\s\\p{L}\\p{N}]+")
    }
}
