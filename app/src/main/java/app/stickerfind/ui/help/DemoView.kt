package app.stickerfind.ui.help

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.ViewOutlineProvider
import kotlin.math.min

/**
 * Plays a [Scene]: a feature shown at work on a small drawn phone. It loops for as long as it is on
 * screen. With [still], or when the phone is set to show no animations, it holds the scene's most
 * telling moment instead.
 */
class DemoView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val stage = Stage(context)
    private var began = 0L

    var scene: Scene? = null
        set(value) {
            if (field === value) return
            field = value
            began = SystemClock.uptimeMillis()
            invalidate()
        }

    var still = false
        set(value) {
            field = value
            began = SystemClock.uptimeMillis()
            invalidate()
        }

    init {
        // What it shows is said in words right beside it.
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) =
                outline.setRoundRect(0, 0, view.width, view.height, 24 * resources.displayMetrics.density)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (w * Stage.H / Stage.W).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val s = scene ?: return
        val moving = !still && ValueAnimator.areAnimatorsEnabled()
        val t = if (moving) ((SystemClock.uptimeMillis() - began) % (s.seconds * 1000).toLong()) / 1000f else s.poster
        canvas.save()
        canvas.scale(width / Stage.W, width / Stage.W)
        stage.begin(canvas)
        // Shown small, it looks closer at the phone.
        if (still) canvas.scale(s.zoom, s.zoom, Stage.W / 2, Stage.H * 0.52f)
        s.run { stage.draw(t) }
        // A soft blink between one showing and the next.
        if (moving) stage.curtain(1f - min(1f, min(t, s.seconds - t) / 0.28f))
        canvas.restore()
        if (moving) postInvalidateOnAnimation()
    }
}
