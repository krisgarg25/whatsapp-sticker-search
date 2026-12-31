package app.stickerfind.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.view.View
import android.view.animation.OvershootInterpolator
import app.stickerfind.R

/**
 * The sunny card that asks for a rating, a star or a word to a friend (view_support.xml). Each opens the page and nothing
 * more: what someone does there, and how many stars they give, is up to them.
 */
class SupportCard(private val activity: Activity, private val view: View, onUse: () -> Unit = {}, onClose: (() -> Unit)? = null) {
    private var played = false

    init {
        view.findViewById<View>(R.id.supportRate).setOnClickListener {
            onUse()
            Links.rate(activity)
        }
        view.findViewById<View>(R.id.supportTell).setOnClickListener {
            onUse()
            Links.share(activity)
        }
        view.findViewById<View>(R.id.supportGithub).setOnClickListener {
            onUse()
            Links.star(activity)
        }
        val close = view.findViewById<View>(R.id.supportClose)
        close.visibility = if (onClose == null) View.GONE else View.VISIBLE
        close.setOnClickListener { onClose?.invoke() }
    }

    /** The thumb goes up and the button gives a small nudge, once, the first time the card is seen. */
    fun play() {
        if (played || !ValueAnimator.areAnimatorsEnabled()) return
        played = true
        val art = view.findViewById<View>(R.id.supportArt)
        art.scaleX = 0.4f
        art.scaleY = 0.4f
        art.rotation = -30f
        art.animate().scaleX(1f).scaleY(1f).rotation(8f).setStartDelay(200).setDuration(450).setInterpolator(OvershootInterpolator(2.4f)).start()
        val rate = view.findViewById<View>(R.id.supportRate)
        rate.animate().scaleX(1.04f).scaleY(1.04f).setStartDelay(900).setDuration(140)
            .withEndAction { rate.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(260).setInterpolator(OvershootInterpolator(3f)).start() }
            .start()
    }
}
