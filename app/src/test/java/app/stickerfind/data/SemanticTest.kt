package app.stickerfind.data

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.sqrt

class SemanticTest {
    private var nextId = 1L

    /** A sticker whose picture vector has the given similarity to the query (1, 0). */
    private fun sticker(name: String, similarity: Float?) = Sticker(
        id = nextId++, uri = name, name = name, modified = 0, size = 0, text = name, alt = "", group = "", tags = "",
        uses = 0, lastUsed = 0, animated = false, indexed = true,
        embed = similarity?.let { floatArrayOf(it, sqrt(1 - it * it)) },
    )

    private val query = floatArrayOf(1f, 0f)

    @Test
    fun keepsOnlyPicturesCloseToTheBestMatch() {
        val all = listOf(sticker("batman", 0.26f), sticker("robin", 0.22f), sticker("pizza", 0.19f), sticker("no vector", null))
        assertEquals(listOf("batman", "robin"), Semantic.rank(all, query).map { it.name })
    }

    @Test
    fun aQueryThatLooksLikeNothingFindsNothing() {
        val all = listOf(sticker("a", 0.16f), sticker("b", 0.15f))
        assertEquals(emptyList<String>(), Semantic.rank(all, query).map { it.name })
    }

    @Test
    fun wordMatchesComeFirstAndAreNotRepeated() {
        val a = sticker("a", 0.3f)
        val b = sticker("b", 0.25f)
        val c = sticker("c", null)
        assertEquals(listOf("c", "b", "a"), Semantic.merge(listOf(c, b), listOf(a, b)).map { it.name })
    }

    @Test
    fun facesJoinTheNearestPersonOnlyWhenCloseEnough() {
        val alice = floatArrayOf(1f, 0f, 0f)
        val bob = floatArrayOf(0f, 1f, 0f)
        assertEquals(0, FaceCluster.match(floatArrayOf(0.9f, 0f, sqrt(1 - 0.81f)), listOf(alice, bob)))
        assertEquals(1, FaceCluster.match(floatArrayOf(0.3f, 0.8f, sqrt(1 - 0.73f)), listOf(alice, bob)))
        // 0.3 from both: a stranger.
        assertEquals(-1, FaceCluster.match(floatArrayOf(0.3f, 0.3f, sqrt(1 - 0.18f)), listOf(alice, bob)))
    }

    @Test
    fun aPersonsCentreStaysUnitLengthAsFacesAreAdded() {
        val centre = FaceCluster.absorb(floatArrayOf(1f, 0f), 3, floatArrayOf(0f, 1f))
        assertEquals(1f, sqrt(centre[0] * centre[0] + centre[1] * centre[1]), 1e-5f)
        assertEquals(3f, centre[0] / centre[1], 1e-4f)
    }

    @Test
    fun chipsListNamedPeopleThenGroupsThatHaveStickers() {
        val rahul = sticker("x", null).copy(people = "Rahul", personIds = listOf(7))
        val cat = sticker("y", null).copy(group = "Animals")
        val people = listOf(Person(7, "Rahul", 1, "x", floatArrayOf(0f, 0f, 1f, 1f)))
        val chips = Chips.build(listOf(rahul, cat), people, extras = false)
        assertEquals(listOf("All", "Rahul", "People", "Animals"), chips.map { it.label })
        assertEquals(listOf("x"), listOf(rahul, cat).filter(chips[1].matches).map { it.name })
        assertEquals(listOf("x"), listOf(rahul, cat).filter(chips[2].matches).map { it.name })
    }

    @Test
    fun aSelectedWordCanOpenAGroupOrAPerson() {
        val rahul = sticker("x", null).copy(people = "Rahul", personIds = listOf(7))
        val cat = sticker("y", null).copy(group = "Animals")
        val chips = Chips.build(listOf(rahul, cat), listOf(Person(7, "Rahul", 1, "x", floatArrayOf(0f, 0f, 1f, 1f))), extras = false)
        assertEquals("All", Chips.forWord("all", chips)?.label)
        assertEquals("Animals", Chips.forWord("Animals", chips)?.label)
        assertEquals("Animals", Chips.forWord("animal", chips)?.label)
        assertEquals("Rahul", Chips.forWord(" rahul ", chips)?.label)
        assertEquals("People", Chips.forWord("person", chips)?.label)
        // An ordinary word stays an ordinary search, as does a group with nothing in it.
        assertEquals(null, Chips.forWord("good morning", chips))
        assertEquals(null, Chips.forWord("food", chips))
    }
}
