package app.stickerfind.ui

import android.app.Activity
import app.stickerfind.R
import app.stickerfind.ads.DayOff
import app.stickerfind.ads.VideoAd

/** A day without ads among the stickers, for one video. */
object AskDayOff {
    fun ask(activity: Activity, onStart: () -> Unit) {
        AskVideo.ask(activity, VideoAd.For.DAY_OFF, activity.getString(R.string.day_off_body), onNo = {}) { end ->
            if (end == VideoAd.End.CLOSED_EARLY) {
                AskVideo.say(activity, activity.getString(R.string.day_off_early))
            } else {
                // No video to be had is no reason to go back on it.
                DayOff.start(activity)
                AskVideo.say(activity, activity.getString(R.string.day_off_on))
                onStart()
            }
        }
    }
}
