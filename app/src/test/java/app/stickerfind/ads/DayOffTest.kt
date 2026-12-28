package app.stickerfind.ads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DayOffTest {
    @Test
    fun `it lasts a day and no longer`() {
        val now = 1_800_000_000_000L
        assertFalse("never earned", DayOff.lasts(0, now))
        assertTrue(DayOff.lasts(now + DayOff.LENGTH_MS, now))
        assertTrue(DayOff.lasts(now + 1, now))
        assertFalse(DayOff.lasts(now, now))
        assertFalse("a clock set back a week doesn't stretch it", DayOff.lasts(now + DayOff.LENGTH_MS, now - 7 * DayOff.LENGTH_MS))
    }
}
