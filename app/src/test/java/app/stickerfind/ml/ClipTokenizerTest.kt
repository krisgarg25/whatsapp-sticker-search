package app.stickerfind.ml

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Expected ids come from tools/shrink_words.py, whose own tokenizer gives the reference's ids (Hugging
 * Face `tokenizers`) for all of these texts with the full vocabulary.
 */
class ClipTokenizerTest {
    private val tokenizer = ClipTokenizer(
        File("src/main/assets/models/clip_vocab.txt").readLines(Charsets.UTF_8),
        File("src/main/assets/models/clip_merges.txt").readLines(Charsets.UTF_8),
    )

    private fun ids(text: String) = tokenizer.encode(text).takeWhile { it != 0L }.map { it.toInt() }

    @Test
    fun matchesTheReferenceTokenizer() {
        assertEquals(listOf(33584, 320, 1125, 539, 7223, 33585), ids("a photo of batman"))
        assertEquals(listOf(33584, 320, 11270, 539, 7622, 268, 786, 256, 33585), ids("A sticker of  Spider-Man!"))
        assertEquals(listOf(33584, 6828, 1794, 568, 1710, 33585), ids("crying baby's face"))
        assertEquals(listOf(33584, 886, 1119, 273, 271, 273, 275, 33585), ids("good morning 2024"))
        assertEquals(listOf(33584, 847, 713, 33585), ids("don't"))
        assertEquals(
            listOf(33584, 1642, 2857, 13093, 2076, 5868, 24902, 835, 639, 32319, 33585),
            ids("supercalifragilisticexpialidocious"),
        )
    }

    @Test
    fun handlesAccentsAndHindi() {
        assertEquals(listOf(33584, 71, 3459, 19293, 86, 7255, 81, 730, 1408, 33585), ids("héllo wörld :)"))
        assertEquals(
            listOf(33584, 3124, 499, 19389, 3124, 363, 13343, 3124, 373, 13343, 3124, 366, 3124, 373, 7410, 486, 33585),
            ids("क्या हाल है"),
        )
    }

    @Test
    fun padsToTheModelsFixedLengthAndKeepsTheEndToken() {
        val short = tokenizer.encode("cat")
        assertEquals(77, short.size)
        assertEquals(0L, short.last())

        val long = tokenizer.encode("cat ".repeat(200))
        assertEquals(77, long.size)
        assertEquals(33585L, long.last())
    }
}
