package app.stickerfind.pack

import android.content.Context
import app.stickerfind.Prefs
import app.stickerfind.ads.VideoAd
import java.time.LocalDate

/**
 * Some of the packs that ship with the app start closed. Watching one video ad opens one at once;
 * anyone who would rather not finds it open the next day. Whoever has ads switched off never meets
 * a closed pack: the app promises them that everything works the same.
 */
object PackLock {
    fun isOpen(ctx: Context, id: String, today: Long = LocalDate.now().toEpochDay()) =
        isOpen(id in Packs.CLOSED_AT_FIRST, Prefs.adsOn(ctx) && VideoAd.exists(ctx, VideoAd.For.PACK), Prefs.packOpened(ctx, id), Prefs.packAskedDay(ctx, id), today)

    /** [videos] is whether video ads can be offered at all. [askedDay] is the day someone first tried to open the pack, or null if nobody has. Days are counted from 1970. */
    internal fun isOpen(closedAtFirst: Boolean, videos: Boolean, opened: Boolean, askedDay: Long?, today: Long) =
        !closedAtFirst || !videos || opened || (askedDay != null && today > askedDay)

    /** The wait until tomorrow begins the first time someone tries the pack, whatever they then choose. */
    fun asked(ctx: Context, id: String) {
        if (Prefs.packAskedDay(ctx, id) == null) Prefs.setPackAskedDay(ctx, id, LocalDate.now().toEpochDay())
    }

    fun open(ctx: Context, id: String) = Prefs.setPackOpened(ctx, id)
}
