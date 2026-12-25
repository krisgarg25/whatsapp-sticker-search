package app.stickerfind.index

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StrikesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file get() = File(folder.root, "reading")

    /** A new object stands for the app starting afresh. */
    private fun start() = Strikes(file)

    @Test
    fun `a sticker that brings the app down is tried three times and then left`() {
        repeat(Strikes.MOST) { assertTrue(start().begin(7)) }
        val s = start()
        assertFalse(s.begin(7))
        // The next one starts with a clean slate.
        assertTrue(s.begin(8))
    }

    @Test
    fun `being closed halfway now and then doesn't add up`() {
        repeat(10) { i ->
            val s = start()
            assertTrue(s.begin(i.toLong()))
            if (i % 2 == 0) s.done()
        }
        repeat(5) {
            val s = start()
            assertTrue(s.begin(3))
            s.done()
        }
    }

    @Test
    fun `a note that makes no sense is ignored`() {
        file.writeText("hello")
        assertTrue(start().begin(1))
        file.writeText("1")
        assertTrue(start().begin(1))
    }
}
