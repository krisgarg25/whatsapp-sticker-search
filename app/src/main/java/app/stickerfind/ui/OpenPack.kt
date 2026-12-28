package app.stickerfind.ui

import android.app.Activity
import android.widget.Toast
import androidx.appcompat.content.res.AppCompatResources
import app.stickerfind.R
import app.stickerfind.ads.VideoAd
import app.stickerfind.pack.Pack
import app.stickerfind.pack.PackLock
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Asks, every single time, whether the user wants to watch a video ad to open a pack: what they do,
 * what they get, and that they can leave it. Saying no costs a day's wait and nothing else.
 */
object OpenPack {
    fun ask(activity: Activity, pack: Pack, onOpen: () -> Unit) {
        PackLock.asked(activity, pack.id)
        // On its way while they read, so a yes starts soon.
        VideoAd.prepare(activity)
        val n = pack.stickers.size
        val movie = AppCompatResources.getDrawable(activity, R.drawable.ic_movie)?.mutate()?.apply {
            setTint(Ui.color(activity, androidx.appcompat.R.attr.colorPrimary))
        }
        MaterialAlertDialogBuilder(activity)
            .setIcon(movie)
            .setTitle(R.string.video_title)
            .setMessage(activity.resources.getQuantityString(R.plurals.video_body, n, n, pack.name))
            .setPositiveButton(R.string.video_yes) { _, _ -> play(activity, pack, onOpen) }
            .setNegativeButton(R.string.video_no) { _, _ -> say(activity, activity.getString(R.string.video_tomorrow, pack.name)) }
            .show()
    }

    private fun play(activity: Activity, pack: Pack, onOpen: () -> Unit) {
        var left = false
        val wait = MaterialAlertDialogBuilder(activity)
            .setMessage(R.string.video_loading)
            .setNegativeButton(android.R.string.cancel) { d, _ -> d.cancel() }
            .setOnCancelListener {
                left = true
                VideoAd.cancel()
            }
            .show()
        VideoAd.play(activity) { end ->
            if (left) return@play
            if (!activity.isDestroyed) wait.dismiss()
            when (end) {
                VideoAd.End.EARNED -> {
                    PackLock.open(activity, pack.id)
                    say(activity, activity.getString(R.string.video_opened, pack.name))
                    onOpen()
                }
                VideoAd.End.CLOSED_EARLY -> say(activity, activity.getString(R.string.video_early, pack.name))
                // They said yes and there was nothing to watch. That is not their fault.
                VideoAd.End.NONE -> {
                    PackLock.open(activity, pack.id)
                    say(activity, activity.getString(R.string.video_none, pack.name))
                    onOpen()
                }
            }
        }
    }

    private fun say(activity: Activity, text: String) = Toast.makeText(activity, text, Toast.LENGTH_LONG).show()
}
