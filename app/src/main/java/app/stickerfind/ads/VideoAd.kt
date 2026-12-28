package app.stickerfind.ads

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import app.stickerfind.R
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback

/**
 * A video ad that earns something. It only ever plays after the user has been told what it is for
 * and has said yes to that one video (ui/OpenPack); nothing here starts by itself.
 *
 * Main thread only.
 */
object VideoAd {
    /** How it went: watched far enough, closed before that, or there was no video to be had. */
    enum class End { EARNED, CLOSED_EARLY, NONE }

    private val ui = Handler(Looper.getMainLooper())
    private var held: RewardedAd? = null
    private var heldAt = 0L
    private var loading = false
    private var waiting: ((RewardedAd?) -> Unit)? = null

    /** Fetches one while the user reads the question, so that a yes doesn't have to wait long. */
    fun prepare(activity: Activity) {
        if (fresh() != null || loading) return
        loading = true
        Ads.whenReady(activity) { ready ->
            if (!ready) {
                loaded(null)
                return@whenReady
            }
            RewardedAd.load(
                AdRequest.Builder(activity.applicationContext.getString(R.string.ad_unit_video)).build(),
                object : AdLoadCallback<RewardedAd> {
                    // Both answers come on a thread of the library's own.
                    override fun onAdLoaded(ad: RewardedAd) {
                        ui.post { loaded(ad) }
                    }

                    override fun onAdFailedToLoad(adError: LoadAdError) {
                        Log.i(TAG, "no video: $adError")
                        ui.post { loaded(null) }
                    }
                },
            )
        }
    }

    private fun loaded(ad: RewardedAd?) {
        loading = false
        if (ad != null) {
            held = ad
            heldAt = SystemClock.elapsedRealtime()
        }
        val next = waiting
        waiting = null
        next?.invoke(ad)
    }

    private fun fresh() = held?.takeIf { SystemClock.elapsedRealtime() - heldAt < STALE_MS }

    /** Plays the video. [done] hears how it ended, once, after the video has left the screen. */
    fun play(activity: Activity, done: (End) -> Unit) {
        val ad = fresh()
        if (ad != null) {
            show(activity, ad, done)
            return
        }
        // Nobody should be left looking at a spinner because the connection is slow.
        var over = false
        val giveUp = Runnable {
            if (!over) {
                over = true
                waiting = null
                done(End.NONE)
            }
        }
        waiting = { late ->
            if (!over) {
                over = true
                ui.removeCallbacks(giveUp)
                if (late == null || activity.isFinishing || activity.isDestroyed) done(End.NONE) else show(activity, late, done)
            }
        }
        ui.postDelayed(giveUp, WAIT_MS)
        prepare(activity)
    }

    /** The user has thought better of it while the video was still on its way. */
    fun cancel() {
        waiting = null
    }

    private fun show(activity: Activity, ad: RewardedAd, done: (End) -> Unit) {
        held = null
        var earned = false
        var told = false
        fun tell(end: End) = ui.post {
            if (!told) {
                told = true
                done(end)
            }
        }
        ad.adEventCallback = object : RewardedAdEventCallback {
            override fun onAdDismissedFullScreenContent() {
                tell(if (earned) End.EARNED else End.CLOSED_EARLY)
            }

            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                Log.w(TAG, "the video won't play: ${fullScreenContentError.message}")
                tell(End.NONE)
            }
        }
        ad.show(activity) { earned = true }
    }

    private const val TAG = "VideoAd"
    private const val WAIT_MS = 12_000L

    /** Google lets a loaded one be shown for an hour. */
    private const val STALE_MS = 55 * 60_000L
}
