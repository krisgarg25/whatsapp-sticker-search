package app.stickerfind.ui

import android.app.Activity
import app.stickerfind.R
import app.stickerfind.ads.VideoAd
import app.stickerfind.pack.Pack
import app.stickerfind.pack.PackLock

/** Opening a closed pack: with a video now, or by itself tomorrow. Saying no costs a day's wait and nothing else. */
object OpenPack {
    fun ask(activity: Activity, pack: Pack, onOpen: () -> Unit) {
        PackLock.asked(activity, pack.id)
        val n = pack.stickers.size
        fun say(text: Int) = AskVideo.say(activity, activity.getString(text, pack.title(activity)))
        fun open(text: Int) {
            PackLock.open(activity, pack.id)
            say(text)
            onOpen()
        }
        AskVideo.ask(
            activity, VideoAd.For.PACK, activity.resources.getQuantityString(R.plurals.video_body, n, n, pack.title(activity)),
            onNo = { say(R.string.video_tomorrow) },
        ) { end ->
            when (end) {
                VideoAd.End.EARNED -> open(R.string.video_opened)
                VideoAd.End.CLOSED_EARLY -> say(R.string.video_early)
                // They said yes and there was nothing to watch. That is not their fault.
                VideoAd.End.NONE -> open(R.string.video_none)
            }
        }
    }
}
