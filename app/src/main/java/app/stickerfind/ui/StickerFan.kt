package app.stickerfind.ui

import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import app.stickerfind.R
import kotlin.math.abs

/** A handful of stickers fanned out side by side, dealt one after another when the screen opens. */
class StickerFan @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
    private val art = listOf(R.drawable.art_lol, R.drawable.art_night_cat, R.drawable.art_heart_cat, R.drawable.art_chai, R.drawable.art_party_dog)

    init {
        clipChildren = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        // The outer ones first, so the middle one lies on top.
        for (i in listOf(0, 4, 1, 3, 2)) addView(ImageView(context).apply {
            setImageResource(art[i])
            tag = i
        })
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val h = bottom - top
        val w = right - left
        for (k in 0 until childCount) {
            val v = getChildAt(k)
            val off = v.tag as Int - 2
            val size = (h * (0.98f - 0.13f * abs(off))).toInt()
            v.measure(MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY))
            val x = w / 2 + off * minOf(w * 0.172f, h * 0.62f) - size / 2
            val y = (h - size) / 2 + abs(off) * h * 0.04f
            v.layout(x.toInt(), y.toInt(), x.toInt() + size, y.toInt() + size)
            v.rotation = off * 7f
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!ValueAnimator.areAnimatorsEnabled()) return
        for (k in 0 until childCount) {
            val v: View = getChildAt(k)
            v.scaleX = 0f
            v.scaleY = 0f
            v.animate().scaleX(1f).scaleY(1f).setStartDelay(120L + 80L * (v.tag as Int)).setDuration(420).setInterpolator(OvershootInterpolator(1.6f)).start()
        }
    }
}
