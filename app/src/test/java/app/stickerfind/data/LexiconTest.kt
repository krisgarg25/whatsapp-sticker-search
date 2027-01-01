package app.stickerfind.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LexiconTest {
    private val lines = File("src/main/assets/words/lexicon.txt").readLines()
    private val lexicon = Lexicon(lines)

    private fun english(query: String, vararg tongues: String) = lexicon.look(query, tongues.toList())?.english

    @Test
    fun `every line has a word in every language`() {
        val columns = lexicon.languages
        assertEquals(16, columns.size)
        for (line in lines.drop(1)) {
            val cells = line.split('|')
            assertEquals(line, columns.size, cells.size)
            cells.forEachIndexed { i, c -> assertTrue("${columns[i]} is empty in: $line", c.split(',').all { it.isNotBlank() }) }
        }
        val first = lines.drop(1).map { it.substringBefore('|') }
        assertEquals("no meaning twice", first.size, first.toSet().size)
    }

    @Test
    fun `a search in the user's language reaches the picture model in English`() {
        assertEquals("crying", english("llorando", "es"))
        assertEquals("cat", english("gato", "es"))
        assertEquals("cat", english("बिल्ली", "hi"))
        assertEquals("angry", english("gussa", "en", "hi-Latn"))
        assertEquals("good morning", english("доброе утро", "ru"))
        assertEquals("good morning", english("Buenos días!", "es"))
        assertEquals("happy birthday", english("இனிய பிறந்தநாள்".substringAfter(' '), "ta"))
        assertEquals("cat", english("kucing", "id"))
        assertEquals("i love you", english("Seni seviyorum", "tr"))
        assertEquals("love", english("حُبّ", "ar"))
        assertEquals("tea", english("چائے", "ur"))
    }

    @Test
    fun `several words are put into English one by one`() {
        assertEquals("cat crying", english("gato llorando", "es"))
        assertEquals("dog sleeping", english("собака спит", "ru"))
        // What isn't known stays as it was typed.
        assertEquals("batman angry", english("batman gussa", "hi-Latn"))
    }

    @Test
    fun `other endings of a word are still that word`() {
        assertEquals("cat", english("gatos", "es"))
        assertEquals("cat", english("кошку", "ru"))
        assertEquals("elephant", english("elefantes", "pt"))
        assertEquals("cat", english("kucingnya", "id"))
        assertNull(english("casado", "es"))
    }

    @Test
    fun `a word that means something else in another language is left alone`() {
        // French for cat, but only to someone who types French.
        assertEquals("cat", english("chat", "fr", "en"))
        assertNull(english("chat", "en"))
        assertNull(english("batman", "en", "hi-Latn"))
        assertNull(english("", "en"))
    }

    @Test
    fun `an English search also finds the same thing in the user's other languages`() {
        val m = lexicon.look("good morning", listOf("en", "hi", "hi-Latn"))!!
        assertEquals("good morning", m.english)
        assertTrue("suprabhat" in m.others && Search.normalize("सुप्रभात") in m.others)
        assertTrue("buongiorno" !in m.others && "good morning" !in m.others)
    }

    /** The examples in tools/find_pages.py: what the website says to type has to work. */
    @Test
    fun `the searches the website shows find what they say`() {
        val crying = mapOf(
            "es" to "gato llorando", "pt" to "gato chorando", "id" to "kucing nangis", "ar" to "قطة تبكي", "hi" to "रोती बिल्ली",
            "tr" to "kedi ağlıyor", "ur" to "روتی بلی", "fr" to "chat pleure", "de" to "Katze weinen", "it" to "gatto piange",
        )
        for ((l, q) in crying) assertEquals("$l: $q", setOf("crying", "cat"), english(q, l).orEmpty().split(' ').toSet())
        assertEquals(setOf("crying", "cat"), english("ro rahi billi", "ur", "hi-Latn").orEmpty().split(' ').toSet())
        val coffee = mapOf("es" to "café", "pt" to "café", "id" to "kopi", "ar" to "قهوة", "tr" to "kahve", "fr" to "café", "de" to "Kaffee", "it" to "caffè")
        for ((l, q) in coffee) assertEquals("$l: $q", "coffee", english(q, l))
    }
}
