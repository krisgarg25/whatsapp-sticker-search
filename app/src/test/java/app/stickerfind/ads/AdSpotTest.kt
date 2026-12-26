package app.stickerfind.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdSpotTest {
    @Test
    fun `one ad after six full rows`() {
        assertEquals(24, AdSpot.of(stickers = 500, columns = 4))
        assertEquals(18, AdSpot.of(stickers = 18, columns = 3))
    }

    @Test
    fun `a short list has none`() {
        assertEquals(-1, AdSpot.of(stickers = 23, columns = 4))
        assertEquals(-1, AdSpot.of(stickers = 0, columns = 4))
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
