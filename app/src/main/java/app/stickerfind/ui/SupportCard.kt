package app.stickerfind.ui

import android.animation.ValueAnimator
import android.app.Activity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import app.stickerfind.R

/**
 * The sunny card that asks for a rating or a star (view_support.xml). Both open the page and nothing
 * more: what someone does there, and how many stars they give, is up to them.
 */
class SupportCard(private val activity: Activity, private val view: View, onUse: () -> Unit = {}, onClose: (() -> Unit)? = null) {
    private val stars = view.findViewById<LinearLayout>(R.id.supportStars)
    private var played = false

    init {
        repeat(5) {
            stars.addView(
                ImageView(activity).apply {
                    setImageResource(R.drawable.ic_star)
                    setColorFilter(activity.getColor(R.color.sun_deep))
                },
                LinearLayout.LayoutParams(Ui.dp(activity, 25), Ui.dp(activity, 25)),
            )
        }
        view.findViewById<View>(R.id.supportRate).setOnClickListener {
            onUse()
            Links.rate(activity)
        }
        view.findViewById<View>(R.id.supportGithub).setOnClickListener {
            onUse()
            Links.star(activity)
        }
        val close = view.findViewById<View>(R.id.supportClose)
        close.visibility = if (onClose == null) View.GONE else View.VISIBLE
        close.setOnClickListener { onClose?.invoke() }
    }

    /** The stars land one after another, once, the first time the card is seen. */
    fun play() {
        if (played || !ValueAnimator.areAnimatorsEnabled()) return
        played = true
        val all = (0 until stars.childCount).map(stars::getChildAt) + view.findViewById<View>(R.id.supportGithubStar)
        all.forEachIndexed { i, star ->
            star.scaleX = 0f
            star.scaleY = 0f
            star.rotation = -40f
            star.animate().scaleX(1f).scaleY(1f).rotation(0f).setStartDelay(250L + i * 90L).setDuration(380).setInterpolator(OvershootInterpolator(2.2f)).start()
        }
        val art = view.findViewById<View>(R.id.supportArt)
        art.scaleX = 0.6f
        art.scaleY = 0.6f
        art.animate().scaleX(1f).scaleY(1f).setDuration(420).setInterpolator(OvershootInterpolator(2f)).start()
    }
}
