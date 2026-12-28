package app.stickerfind.ui

import android.app.Activity
import android.widget.Toast
import androidx.appcompat.content.res.AppCompatResources
import app.stickerfind.R
import app.stickerfind.ads.VideoAd
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * The question that comes before every video ad, every single time: what is watched, what it gives,
 * and a way to say no that is as easy as yes. Nothing that covers the screen appears without it.
 */
object AskVideo {
    /**
     * [body] says what is watched and what for. [onNo] is a no thanks; [onEnd] hears how a video went.
     * Someone who leaves while it is still loading hears nothing more of it.
     */
    fun ask(activity: Activity, what: VideoAd.For, body: String, onNo: () -> Unit, onEnd: (VideoAd.End) -> Unit) {
        // On its way while they read, so a yes starts soon.
        VideoAd.prepare(activity, what)
        val movie = AppCompatResources.getDrawable(activity, R.drawable.ic_movie)?.mutate()?.apply {
            setTint(Ui.color(activity, androidx.appcompat.R.attr.colorPrimary))
        }
        MaterialAlertDialogBuilder(activity)
            .setIcon(movie)
            .setTitle(R.string.video_title)
            .setMessage(body)
            .setPositiveButton(R.string.video_yes) { _, _ -> play(activity, what, onEnd) }
            .setNegativeButton(R.string.video_no) { _, _ -> onNo() }
            .show()
    }

    private fun play(activity: Activity, what: VideoAd.For, onEnd: (VideoAd.End) -> Unit) {
        var left = false
        val wait = MaterialAlertDialogBuilder(activity)
            .setMessage(R.string.video_loading)
            .setNegativeButton(android.R.string.cancel) { d, _ -> d.cancel() }
            .setOnCancelListener {
                left = true
                VideoAd.cancel(what)
            }
            .show()
        VideoAd.play(activity, what) { end ->
            if (left) return@play
            if (!activity.isDestroyed) wait.dismiss()
            onEnd(end)
        }
    }

    fun say(activity: Activity, text: String) = Toast.makeText(activity, text, Toast.LENGTH_LONG).show()
}
