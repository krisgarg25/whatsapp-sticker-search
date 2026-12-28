package app.stickerfind.pack

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackLockTest {
    private fun open(closedAtFirst: Boolean = true, videos: Boolean = true, opened: Boolean = false, askedDay: Long? = null, today: Long = 100) =
        PackLock.isOpen(closedAtFirst, videos, opened, askedDay, today)

    @Test
    fun `a closed pack opens with a video or the day after it was first tried`() {
        assertFalse(open())
        assertTrue(open(opened = true))
        assertFalse("still today", open(askedDay = 100))
        assertTrue("tomorrow", open(askedDay = 99))
        assertFalse("a clock set back doesn't open it", open(askedDay = 101))
    }

    @Test
    fun `whoever said no to ads never meets a closed pack`() = assertTrue(open(videos = false))

    @Test
    fun `other packs are always open`() = assertTrue(open(closedAtFirst = false))

    @Test
    fun `there is always something open`() = assertTrue((Packs.SHIPPED - Packs.CLOSED_AT_FIRST).size >= 2)
}
