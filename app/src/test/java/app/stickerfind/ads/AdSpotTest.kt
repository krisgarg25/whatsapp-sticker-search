package app.stickerfind.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdSpotTest {
    @Test
    fun `first after six full rows, then every ten`() {
        // Three across: after 18 stickers, then after every 30 more.
        assertEquals(18, AdSpot.position(0, columns = 3))
        assertEquals(18 + 30 + 1, AdSpot.position(1, columns = 3))
        assertEquals(18 + 60 + 2, AdSpot.position(2, columns = 3))
    }

    @Test
    fun `a short list has none, and none is ever the last thing in a list`() {
        assertEquals(0, AdSpot.spots(stickers = 0, columns = 3))
        assertEquals(0, AdSpot.spots(stickers = 18, columns = 3))
        assertEquals(1, AdSpot.spots(stickers = 19, columns = 3))
        assertEquals(1, AdSpot.spots(stickers = 48, columns = 3))
        assertEquals(2, AdSpot.spots(stickers = 49, columns = 3))
        assertEquals(33, AdSpot.spots(stickers = 1000, columns = 3))
    }

    @Test
    fun `every sticker is in the grid exactly once, in order, whatever number of ads is placed`() {
        for (columns in 3..5) for (stickers in listOf(10, 19, 60, 333)) for (placed in 0..AdSpot.spots(stickers, columns)) {
            val seen = ArrayList<Int>()
            var ads = 0
            for (position in 0 until stickers + placed) {
                val spot = AdSpot.spotAt(position, placed, columns)
                if (spot >= 0) {
                    assertEquals(ads++, spot)
                    assertEquals(position, AdSpot.position(spot, columns))
                    // Always at the start of a row, or it would leave a hole in the one before.
                    assertEquals(0, seen.size % columns)
                } else {
                    seen.add(position - AdSpot.before(position, placed, columns))
                }
            }
            assertEquals(placed, ads)
            assertEquals((0 until stickers).toList(), seen)
        }
    }

    @Test
    fun `never put in where the user is looking`() {
        assertFalse(AdSpot.mayAppear(at = 24, first = 8, last = 35))
        assertFalse(AdSpot.mayAppear(at = 24, first = 0, last = 24))
        assertTrue(AdSpot.mayAppear(at = 24, first = 0, last = 23))
        assertTrue(AdSpot.mayAppear(at = 24, first = 40, last = 70))
        assertTrue(AdSpot.mayAppear(at = 24, first = -1, last = -1))
    }

    @Test
    fun `an ad is kept for an hour and a failure is left alone for a minute`() {
        val now = 10 * AdSpot.FRESH_MS
        assertTrue(AdSpot.due(now, loadedAt = null, failedAt = null))
        assertFalse(AdSpot.due(now, loadedAt = now - AdSpot.FRESH_MS + 1, failedAt = null))
        assertTrue(AdSpot.due(now, loadedAt = now - AdSpot.FRESH_MS, failedAt = null))
        assertFalse(AdSpot.due(now, loadedAt = null, failedAt = now - AdSpot.RETRY_MS + 1))
        assertTrue(AdSpot.due(now, loadedAt = null, failedAt = now - AdSpot.RETRY_MS))
    }
}
