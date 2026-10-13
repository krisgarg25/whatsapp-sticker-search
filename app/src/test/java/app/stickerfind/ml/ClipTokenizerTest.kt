package app.stickerfind.ml

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Expected ids come from the reference tokenizer (Hugging Face `tokenizers`) run on the same tokenizer.json. */
class ClipTokenizerTest {
    private val tokenizer = ClipTokenizer(
        File("src/main/assets/models/clip_vocab.txt").readLines(Charsets.UTF_8),
        File("src/main/assets/models/clip_merges.txt").readLines(Charsets.UTF_8),
    )

    private fun ids(text: String) = tokenizer.encode(text).takeWhile { it != 0L }.map { it.toInt() }

    @Test
    fun matchesTheReferenceTokenizer() {
        assertEquals(listOf(49406, 320, 1125, 539, 7223, 49407), ids("a photo of batman"))
        assertEquals(listOf(49406, 320, 11270, 539, 7622, 268, 786, 256, 49407), ids("A sticker of  Spider-Man!"))
        assertEquals(listOf(49406, 6828, 1794, 568, 1710, 49407), ids("crying baby's face"))
        assertEquals(listOf(49406, 886, 1119, 273, 271, 273, 275, 49407), ids("good morning 2024"))
        assertEquals(listOf(49406, 847, 713, 49407), ids("don't"))
        assertEquals(
            listOf(49406, 1642, 2857, 13093, 2076, 5868, 26850, 835, 639, 38466, 49407),
            ids("supercalifragilisticexpialidocious"),
        )
    }

    @Test
    fun handlesAccentsAndHindi() {
        assertEquals(listOf(49406, 71, 3459, 19293, 86, 31762, 730, 1408, 49407), ids("héllo wörld :)"))
        assertEquals(
            listOf(49406, 22067, 19389, 37299, 13343, 29446, 13343, 30881, 29446, 7410, 486, 49407),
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
        assertEquals(49407L, long.last())
    }
}
