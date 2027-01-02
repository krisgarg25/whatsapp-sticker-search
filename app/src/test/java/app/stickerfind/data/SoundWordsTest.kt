package app.stickerfind.data

import app.stickerfind.pack.Pack
import app.stickerfind.pack.Packs
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundWordsTest {
    private val assets = File("src/main/assets")
    private val words = SoundWords.parse(File(assets, "packs/words.txt").readLines())
    private val lexicon = Lexicon(File(assets, "words/lexicon.txt").readLines())

    private fun find(query: String, tongue: String) = words.filterValues { SoundWords.matches(it, query, lexicon.look(query, listOf(tongue))) }.keys

    @Test
    fun `every ready-made sound has words, and none is for a sound that isn't there`() {
        val files = Packs.SHIPPED.flatMap { id -> Pack.fromJson(File(assets, "packs/$id/pack.json").readText())!!.stickers.map { it.picture.removeSuffix(".webp") } }.toSet()
        assertEquals(files, words.keys)
        for ((file, w) in words) assertTrue(file, Search.words(w).size >= 3)
    }

    @Test
    fun `a sound is found in any of the languages`() {
        for ((tongue, query) in listOf("en" to "monday", "hi" to "सोमवार", "es" to "lunes", "de" to "montag", "ar" to "الاثنين", "ru" to "понедельник", "ta" to "திங்கள்")) {
            assertEquals("$tongue $query", setOf("monday"), find(query, tongue))
        }
        for ((tongue, query) in listOf("es" to "buenos días", "hi" to "सुप्रभात", "fr" to "bonjour", "id" to "selamat pagi")) {
            assertTrue("$tongue $query", "good-morning-sun" in find(query, tongue))
        }
        assertTrue("main-chala" in find("pinguino", "it"))
    }

    @Test
    fun `half a word is enough, every word counts, and nonsense finds nothing`() {
        assertTrue("good-night-moon" in find("good ni", "en"))
        assertFalse("good-morning-sun" in find("good night", "en"))
        assertTrue(find("qwxyz", "en").isEmpty())
        assertEquals(words.keys, find("", "en"))
    }

    @Test
    fun `a sound made here is found by its name, what it says, what was heard and the user's words`() {
        val m = Made(1, "Rahul", "p", "s", 900, false, 0, said = "chalo bhai", tags = "जन्मदिन", heard = "happy to see you")
        for (q in listOf("rahul", "chalo", "जन्मदिन", "see you")) assertTrue(q, SoundWords.matches(SoundWords.ofMade(m), q, null))
        assertFalse(SoundWords.matches(SoundWords.ofMade(m), "birthday cake", lexicon.look("birthday cake", listOf("en"))))
        assertTrue(Search.words(Made.NOTHING).isEmpty())
    }
}
