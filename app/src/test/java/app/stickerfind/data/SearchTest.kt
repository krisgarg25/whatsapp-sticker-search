package app.stickerfind.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTest {
    private var nextId = 1L

    private fun sticker(text: String = "", alt: String = "", group: String = "", tags: String = "", people: String = "", uses: Int = 0) =
        Sticker(
            id = nextId++, uri = "u$nextId", name = "n", modified = nextId, size = 0, text = text, alt = alt,
            group = group, tags = tags, uses = uses, lastUsed = 0, animated = false, indexed = true, people = people,
        )

    private fun texts(all: List<Sticker>, q: String) = Search.query(all, q).map { it.text }

    @Test
    fun matchesWordsInAnyOrderAndIgnoresCase() {
        val all = listOf(sticker("GOOD MORNING"), sticker("good night"), sticker("OK BYE"))
        assertEquals(listOf("GOOD MORNING"), texts(all, "morning good"))
        assertEquals(listOf("GOOD MORNING"), texts(all, "morn"))
    }

    @Test
    fun everyWordMustMatch() {
        val all = listOf(sticker("GOOD MORNING"), sticker("good night"))
        assertEquals(emptyList<String>(), texts(all, "good afternoon"))
    }

    @Test
    fun tagsOutrankTextAndTextOutranksGroups() {
        val tagged = sticker(text = "a", tags = "rahul")
        val inText = sticker(text = "rahul bhai")
        val all = listOf(inText, tagged)
        assertEquals(listOf("a", "rahul bhai"), texts(all, "rahul"))

        val byGroup = sticker(text = "b", group = "Animals")
        val byText = sticker(text = "animals everywhere")
        assertEquals(listOf("animals everywhere", "b"), texts(listOf(byGroup, byText), "animal"))
    }

    @Test
    fun aNamedPersonIsFoundLikeATag() {
        val all = listOf(sticker(text = "a", people = "Rahul"), sticker(text = "rahul bhai"), sticker("OK BYE"))
        assertEquals(listOf("a", "rahul bhai"), texts(all, "rahul"))
    }

    @Test
    fun toleratesOneWrongLetter() {
        val all = listOf(sticker("happy birthday bro"), sticker("OK BYE"))
        assertEquals(listOf("happy birthday bro"), texts(all, "birthdey"))
        assertEquals(emptyList<String>(), texts(all, "xyz"))
    }

    @Test
    fun doesNotGuessAtShortWords() {
        val all = listOf(sticker("kya kar raha hai"), sticker("chai peelo"))
        assertEquals(listOf("chai peelo"), texts(all, "chai"))
    }

    @Test
    fun findsTextThatOcrReadAsDigits() {
        val all = listOf(sticker("101"), sticker("OK BYE"))
        assertEquals(listOf("101"), texts(all, "lol"))
    }

    @Test
    fun findsHindiByItsRomanSpelling() {
        val all = listOf(sticker(text = "कर रहा है", alt = "kar rahā hai"), sticker("OK BYE"))
        assertEquals(listOf("कर रहा है"), texts(all, "raha hai"))
        assertEquals(listOf("कर रहा है"), texts(all, "रहा"))
    }

    @Test
    fun emptyQueryShowsRecentlyUsedFirst() {
        val old = sticker("old").copy(modified = 1, lastUsed = 0)
        val new = sticker("new").copy(modified = 2, lastUsed = 0)
        val used = sticker("used").copy(modified = 0, lastUsed = 99)
        assertEquals(listOf("used", "new", "old"), texts(listOf(old, new, used), ""))
    }
}
