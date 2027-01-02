package app.stickerfind.ui

import android.content.Context
import app.stickerfind.Prefs
import app.stickerfind.data.Repo

/**
 * When to ask for a rating or a star as the app opens: only people who use it, a few times at most,
 * further and further apart, and never again once they have been to the Play Store or GitHub from here.
 */
object Asking {
    /** Stickers sent before the first time. */
    const val SENT_ENOUGH = 10
    private const val DAY_MS = 24 * 60 * 60_000L

    /** How long after the time before. There are as many askings as there are numbers here. */
    private val GAPS_DAYS = listOf(0, 14, 45, 120)

    fun due(ctx: Context, now: Long = System.currentTimeMillis()) =
        due(Repo.everything.sumOf { it.uses }, Prefs.starDone(ctx), Prefs.starTimes(ctx), Prefs.starLast(ctx), now)

    internal fun due(sent: Int, done: Boolean, times: Int, last: Long, now: Long): Boolean {
        if (done || sent < SENT_ENOUGH || times >= GAPS_DAYS.size) return false
        // A clock that was set back would otherwise keep it away for good, or bring it at once.
        return times == 0 || now - last >= GAPS_DAYS[times] * DAY_MS
    }
}
