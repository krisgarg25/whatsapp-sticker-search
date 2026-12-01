package app.stickerfind.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrimTest {
    @Test
    fun aFreshSoundStartsWhereItBecomesAudibleForAsLongAsIsAllowed() {
        // A 30 s song that starts 2 s in: 10 s from just before the music.
        assertEquals(Trim(1940, 11940), Trim.initial(30_000, 10_000, 2000))
        // A 3 s recording: all of it.
        assertEquals(Trim(0, 3000), Trim.initial(3000, 10_000, 0))
        // An animated sticker allows only 5 s.
        assertEquals(Trim(0, 5000), Trim.initial(30_000, 5000, 0))
    }

    @Test
    fun aSoundThatOnlyStartsAtTheVeryEndStillLeavesSomethingToPlay() {
        val t = Trim.initial(4000, 10_000, 3990)
        assertTrue(t.lengthMs >= Trim.MIN_MS)
        assertEquals(4000, t.endMs)
    }

    @Test
    fun movingKeepsTheLengthAndStaysInside() {
        val t = Trim(0, 4000)
        assertEquals(Trim(3000, 7000), Trim.moved(t, 3000, 20_000))
        assertEquals(Trim(16_000, 20_000), Trim.moved(t, 19_000, 20_000))
        assertEquals(Trim(0, 4000), Trim.moved(t, -500, 20_000))
    }

    @Test
    fun anEdgeCannotMakeItLongerThanTheLimitOrShorterThanTheMinimum() {
        val t = Trim(2000, 6000)
        assertEquals(Trim(2000, 12_000), Trim.resized(t, null, 15_000, 30_000, 10_000))
        assertEquals(Trim(2000, 2000 + Trim.MIN_MS), Trim.resized(t, null, 2100, 30_000, 10_000))
        assertEquals(Trim(0, 6000), Trim.resized(t, -800, null, 30_000, 10_000))
        assertEquals(Trim(6000 - Trim.MIN_MS, 6000), Trim.resized(t, 5990, null, 30_000, 10_000))
        // Dragging the start far left is held at the limit from the end.
        assertEquals(Trim(16_000, 26_000), Trim.resized(Trim(20_000, 26_000), 1000, null, 30_000, 10_000))
    }

    @Test
    fun aTighterLimitShortensTheWindowFromItsEnd() {
        assertEquals(Trim(1000, 6000), Trim.fitted(Trim(1000, 9000), 30_000, 5000))
        assertEquals(Trim(1000, 3000), Trim.fitted(Trim(1000, 3000), 30_000, 5000))
    }
}
