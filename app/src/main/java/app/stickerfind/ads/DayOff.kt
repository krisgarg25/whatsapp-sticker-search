package app.stickerfind.ads

import android.content.Context
import app.stickerfind.Prefs

/** A day without ads among the stickers, earned by watching one video. */
object DayOff {
    const val LENGTH_MS = 24 * 60 * 60_000L

    fun now(ctx: Context) = lasts(Prefs.adsRestUntil(ctx), System.currentTimeMillis())

    /** A clock that has been set back can't make the day longer than a day. */
    internal fun lasts(until: Long, now: Long) = until - now in 1..LENGTH_MS

    fun start(ctx: Context) {
        Prefs.setAdsRestUntil(ctx, System.currentTimeMillis() + LENGTH_MS)
        Ads.rest()
    }
}
