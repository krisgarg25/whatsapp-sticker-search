package app.stickerfind.ads

/**
 * Where ads go in a grid of stickers, and when it is time for another. The first comes after
 * [ROWS] full rows, then one every [EVERY]: about two screens of stickers for each ad.
 *
 * Places are counted in "spots" from 0. Positions are the grid's own, in which a placed ad takes
 * up one as well.
 */
object AdSpot {
    /** Full rows before the first: about a screenful, so it is met by scrolling, never on opening. */
    const val ROWS = 6

    /** Full rows between one ad and the next. */
    const val EVERY = 10

    /** How many ads a list of [stickers] in [columns] has room for. None may be the last thing in it. */
    fun spots(stickers: Int, columns: Int): Int {
        val first = ROWS * columns
        return if (stickers <= first) 0 else 1 + (stickers - first - 1) / (EVERY * columns)
    }

    /** The grid position of spot number [spot]. */
    fun position(spot: Int, columns: Int) = ROWS * columns + spot * (EVERY * columns + 1)

    /** Which of the first [placed] spots is at [position], or -1 for a sticker. */
    fun spotAt(position: Int, placed: Int, columns: Int): Int {
        val past = position - ROWS * columns
        val step = EVERY * columns + 1
        return if (past >= 0 && past % step == 0 && past / step < placed) past / step else -1
    }

    /** How many of the first [placed] ads stand before [position]. */
    fun before(position: Int, placed: Int, columns: Int): Int {
        val past = position - ROWS * columns
        return if (past <= 0) 0 else minOf(placed, 1 + (past - 1) / (EVERY * columns + 1))
    }

    /**
     * Whether an ad may be put in at [at] while the user is looking at positions [first] to [last].
     * Never where it would push stickers along under a finger: that is how ads get tapped by mistake.
     */
    fun mayAppear(at: Int, first: Int, last: Int) = first < 0 || last < 0 || at > last || at < first

    /** Google stops counting a native ad an hour after it was loaded. */
    const val FRESH_MS = 60 * 60_000L
    const val RETRY_MS = 60_000L

    /** Whether to ask for an ad: none yet, or the last one has gone stale, and no failure just now. */
    fun due(now: Long, loadedAt: Long?, failedAt: Long?): Boolean {
        if (failedAt != null && now - failedAt < RETRY_MS) return false
        return loadedAt == null || now - loadedAt >= FRESH_MS
    }
}
