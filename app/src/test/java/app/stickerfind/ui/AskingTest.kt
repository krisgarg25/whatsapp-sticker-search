package app.stickerfind.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AskingTest {
    private val day = 24 * 60 * 60_000L
    private val now = 20_000 * day

    private fun due(sent: Int = 50, done: Boolean = false, times: Int = 0, ago: Long = 0) = Asking.due(sent, done, times, now - ago * day, now)

    @Test
    fun `only people who use it, and never again once they have been there`() {
        assertFalse(due(sent = Asking.SENT_ENOUGH - 1))
        assertTrue(due(sent = Asking.SENT_ENOUGH))
        assertFalse(due(done = true))
        assertFalse(due(done = true, times = 1, ago = 400))
    }

    @Test
    fun `further and further apart, and four times at most`() {
        assertFalse(due(times = 1, ago = 13))
        assertTrue(due(times = 1, ago = 14))
        assertFalse(due(times = 2, ago = 44))
        assertTrue(due(times = 2, ago = 45))
        assertFalse(due(times = 3, ago = 119))
        assertTrue(due(times = 3, ago = 120))
        assertFalse(due(times = 4, ago = 4000))
    }
}
