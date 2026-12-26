package app.stickerfind.ads

/** Where the one ad goes in the sticker grid, and when it is time for another. */
object AdSpot {
    /** Full rows of stickers before it: about a screenful, so it is met by scrolling, never on opening. */
    const val ROWS = 6

    /** The ad's position in a grid of [stickers] in [columns], or -1 for a list too short to interrupt. */
    fun of(stickers: Int, columns: Int): Int {
        val at = ROWS * columns
        return if (stickers >= at) at else -1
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
