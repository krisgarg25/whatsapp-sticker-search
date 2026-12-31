package app.stickerfind.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import app.stickerfind.R
import app.stickerfind.sound.Pcm
import app.stickerfind.sound.Trim
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * A sound's wave with the part that will play picked out. Drag the highlighted window to move it,
 * drag either edge to make it shorter or longer (never past [maxMs]), or tap elsewhere to move it
 * there. A line shows where playback has got to.
 *
 * A long sound (a song, say) would leave a 10 s window a sliver, so then the wave shows about three
 * windows' worth around the chosen part, following it as it is dragged, and a strip along the bottom
 * shows the whole sound: tap or drag there to jump anywhere in it.
 */
class WaveView(ctx: Context) : View(ctx) {
    /** The sound being trimmed. The wave is worked out from it for whatever part is in view. */
    var source: Pcm? = null
        set(value) {
            field = value
            totalMs = value?.durationMs ?: 0
            overview = value?.peaks(OVERVIEW_BINS) ?: FloatArray(0)
            viewStart = 0
            cacheKey = ""
            fitView(centre = true)
            invalidate()
        }

    var totalMs = 0
        private set

    var maxMs = 10_000
        set(value) {
            if (field == value) return
            field = value
            cacheKey = ""
            fitView(centre = true)
            invalidate()
        }

    var trim = Trim(0, 0)
        set(value) {
            field = value
            describe()
            fitView(centre = false)
            invalidate()
        }

    /** Where playback is, in ms from the start of the sound; negative when nothing is playing. */
    var playheadMs = -1
        set(value) {
            field = value
            invalidate()
        }

    /** The user changed the window; [done] is true when they let go. */
    var onTrim: (Trim, done: Boolean) -> Unit = { _, _ -> }

    private val density = resources.displayMetrics.density
    private val primary = Ui.color(ctx, androidx.appcompat.R.attr.colorPrimary)
    private val dim = Ui.color(ctx, com.google.android.material.R.attr.colorOnSurfaceVariant)
    private val track = Ui.color(ctx, com.google.android.material.R.attr.colorSurfaceContainerHighest)
    private val onPrimary = Ui.color(ctx, com.google.android.material.R.attr.colorOnPrimary)
    private val onSurface = Ui.color(ctx, com.google.android.material.R.attr.colorOnSurface)
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
    }
    private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    private enum class Drag { NONE, START, END, MOVE, OVERVIEW }

    private var drag = Drag.NONE
    private var grabOffsetMs = 0

    /** The part of the sound in view, in ms. */
    private var viewStart = 0
    private val viewSpan get() = if (long) min(totalMs, maxMs * 3) else totalMs
    private val long get() = totalMs > maxMs * 3

    private var overview = FloatArray(0)
    private var visible = FloatArray(0)
    private var cacheKey = ""

    init {
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    private val pad get() = 14 * density
    private val stripH get() = if (long) 18 * density else 0f
    private val waveBottom get() = height - 4 * density - stripH

    private fun xOf(ms: Int): Float =
        if (viewSpan <= 0) pad else pad + (width - 2 * pad) * (ms - viewStart) / viewSpan.toFloat()

    private fun msAt(x: Float): Int =
        if (width <= 2 * pad) 0 else (viewStart + (x - pad) / (width - 2 * pad) * viewSpan).toInt().coerceIn(0, totalMs)

    /** Along the whole-sound strip at the bottom. */
    private fun stripX(ms: Int): Float = if (totalMs <= 0) pad else pad + (width - 2 * pad) * ms / totalMs.toFloat()

    private fun stripMsAt(x: Float): Int =
        if (width <= 2 * pad) 0 else ((x - pad) / (width - 2 * pad) * totalMs).toInt().coerceIn(0, totalMs)

    /**
     * Keeps the chosen part in view, with some room either side. [centre] puts it in the middle,
     * for when it has jumped somewhere new.
     */
    private fun fitView(centre: Boolean) {
        if (!long) {
            viewStart = 0
            return
        }
        val span = viewSpan
        val margin = span / 10
        var s = viewStart
        if (centre || trim.endMs < s || trim.startMs > s + span) {
            s = (trim.startMs + trim.endMs) / 2 - span / 2
        } else if (trim.startMs < s + margin) {
            s = trim.startMs - margin
        } else if (trim.endMs > s + span - margin) {
            s = trim.endMs + margin - span
        }
        viewStart = s.coerceIn(0, max(0, totalMs - span))
    }

    /** The wave for what is in view, one value per bar, worked out again only when the view moves. */
    private fun visiblePeaks(count: Int): FloatArray {
        val p = source ?: return FloatArray(0)
        val key = "$viewStart:$viewSpan:$count"
        if (key != cacheKey) {
            cacheKey = key
            visible = p.slice(viewStart, viewStart + viewSpan).peaks(count)
        }
        return visible
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        val radius = 14 * density
        fill.color = track
        rect.set(0f, 0f, width.toFloat(), h)
        canvas.drawRoundRect(rect, radius, radius, fill)
        if (totalMs <= 0) return
        val top = 4 * density
        val bottom = waveBottom

        val left = xOf(trim.startMs)
        val right = xOf(trim.endMs)
        // The chosen part, tinted.
        fill.color = primary and 0x00FFFFFF or 0x2E000000
        rect.set(left, top, right, bottom)
        canvas.drawRoundRect(rect, 10 * density, 10 * density, fill)

        // One bar per few pixels, louder taller.
        val step = 4 * density
        val count = max(1, ((width - 2 * pad) / step).toInt())
        val peaks = visiblePeaks(count)
        bar.strokeWidth = 2.4f * density
        val mid = (top + bottom) / 2
        val room = (bottom - top) / 2 - 8 * density
        for (i in 0 until min(count, peaks.size)) {
            val x = pad + i * step + step / 2
            val half = max(1.2f * density, room * kotlin.math.sqrt(peaks[i]))
            val inside = x in left..right
            bar.color = if (inside) primary else dim and 0x00FFFFFF or 0x66000000
            canvas.drawLine(x, mid - half, x, mid + half, bar)
        }

        // The window's frame and its two grips.
        frame.color = primary
        rect.set(left, top, right, bottom)
        canvas.drawRoundRect(rect, 10 * density, 10 * density, frame)
        val gripW = 8 * density
        for (x in floatArrayOf(left, right)) {
            handlePaint.color = primary
            rect.set(x - gripW / 2, top, x + gripW / 2, bottom)
            canvas.drawRoundRect(rect, gripW / 2, gripW / 2, handlePaint)
            handlePaint.color = onPrimary
            handlePaint.strokeWidth = 1.5f * density
            canvas.drawLine(x, mid - 8 * density, x, mid + 8 * density, handlePaint)
        }

        if (playheadMs >= 0) {
            val x = xOf(playheadMs)
            bar.color = onSurface
            bar.strokeWidth = 2 * density
            canvas.drawLine(x, top + 2 * density, x, bottom - 2 * density, bar)
        }

        if (long) drawStrip(canvas, h)
    }

    /** The whole sound, small: the part in view outlined, the chosen part filled. */
    private fun drawStrip(canvas: Canvas, h: Float) {
        val top = h - stripH
        val bottom = h - 6 * density
        val mid = (top + bottom) / 2
        val stripStep = 3 * density
        val n = max(1, ((width - 2 * pad) / stripStep).toInt())
        bar.strokeWidth = 1.6f * density
        for (i in 0 until n) {
            val x = pad + i * stripStep
            val ms = (i.toLong() * totalMs / n).toInt()
            val p = overview[(i.toLong() * overview.size / n).toInt().coerceAtMost(overview.lastIndex)]
            val half = max(0.8f * density, (bottom - top) / 2 * kotlin.math.sqrt(p))
            bar.color = if (ms in trim.startMs..trim.endMs) primary else dim and 0x00FFFFFF or 0x55000000
            canvas.drawLine(x, mid - half, x, mid + half, bar)
        }
        frame.color = dim and 0x00FFFFFF or 0x99000000.toInt()
        frame.strokeWidth = 1.2f * density
        rect.set(stripX(viewStart), top - 1 * density, stripX(viewStart + viewSpan), bottom + 1 * density)
        canvas.drawRoundRect(rect, 4 * density, 4 * density, frame)
        frame.strokeWidth = 2.5f * density
    }

    @SuppressLint("ClickableViewAccessibility") // Every touch action also has an accessibility action below.
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (totalMs <= 0) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                if (long && e.y >= height - stripH - 6 * density) {
                    // On the whole-sound strip: the window centres on the spot, and follows the finger.
                    drag = Drag.OVERVIEW
                    jumpTo(stripMsAt(e.x))
                    return true
                }
                val ms = msAt(e.x)
                val left = xOf(trim.startMs)
                val right = xOf(trim.endMs)
                val reach = 22 * density
                drag = when {
                    abs(e.x - left) <= reach && abs(e.x - left) <= abs(e.x - right) -> Drag.START
                    abs(e.x - right) <= reach -> Drag.END
                    e.x in left..right -> Drag.MOVE
                    else -> {
                        // A tap outside: the window jumps so it starts there.
                        trim = Trim.moved(trim, ms, totalMs)
                        onTrim(trim, false)
                        Drag.MOVE
                    }
                }
                grabOffsetMs = ms - trim.startMs
            }
            MotionEvent.ACTION_MOVE -> {
                if (drag == Drag.OVERVIEW) {
                    jumpTo(stripMsAt(e.x))
                    return true
                }
                val ms = msAt(e.x)
                trim = when (drag) {
                    Drag.START -> Trim.resized(trim, ms, null, totalMs, maxMs)
                    Drag.END -> Trim.resized(trim, null, ms, totalMs, maxMs)
                    Drag.MOVE -> Trim.moved(trim, ms - grabOffsetMs, totalMs)
                    else -> trim
                }
                onTrim(trim, false)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                drag = Drag.NONE
                onTrim(trim, true)
            }
        }
        return true
    }

    private fun jumpTo(ms: Int) {
        trim = Trim.moved(trim, ms - trim.lengthMs / 2, totalMs)
        fitView(centre = true)
        onTrim(trim, false)
    }

    private fun describe() {
        contentDescription = context.getString(R.string.wave_say, seconds(trim.startMs), seconds(trim.endMs), seconds(trim.lengthMs))
    }

    // ---- accessibility: WhatsApp's own wording for the same nudges ----

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (totalMs <= 0) return
        info.addAction(AccessibilityNodeInfo.AccessibilityAction(EARLIER, context.getString(R.string.wave_earlier)))
        info.addAction(AccessibilityNodeInfo.AccessibilityAction(LATER, context.getString(R.string.wave_later)))
        info.addAction(AccessibilityNodeInfo.AccessibilityAction(LONGER, context.getString(R.string.wave_longer)))
        info.addAction(AccessibilityNodeInfo.AccessibilityAction(SHORTER, context.getString(R.string.wave_shorter)))
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        trim = when (action) {
            EARLIER -> Trim.moved(trim, trim.startMs - 1000, totalMs)
            LATER -> Trim.moved(trim, trim.startMs + 1000, totalMs)
            LONGER -> Trim.resized(trim, null, trim.endMs + 1000, totalMs, maxMs)
            SHORTER -> Trim.resized(trim, null, trim.endMs - 1000, totalMs, maxMs)
            else -> return super.performAccessibilityAction(action, arguments)
        }
        onTrim(trim, true)
        announceForAccessibility(contentDescription)
        return true
    }

    companion object {
        /** How finely the whole-sound strip is drawn. */
        private const val OVERVIEW_BINS = 400
        private val EARLIER = View.generateViewId()
        private val LATER = View.generateViewId()
        private val LONGER = View.generateViewId()
        private val SHORTER = View.generateViewId()

        /** "4.7 s" */
        fun seconds(ms: Int): String = "%.1f s".format(ms / 1000f)
    }
}

/** A live meter for recording: the last couple of seconds of loudness, scrolling left. */
class LevelView(ctx: Context) : View(ctx) {
    private val density = resources.displayMetrics.density
    private val levels = ArrayDeque<Float>()
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3f * density
        color = Ui.color(ctx, androidx.appcompat.R.attr.colorPrimary)
    }

    fun push(level: Float) {
        levels.addLast(level)
        val room = max(1, (width / (6 * density)).toInt())
        while (levels.size > room) levels.removeFirst()
        invalidate()
    }

    fun clear() {
        levels.clear()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val step = 6 * density
        val mid = height / 2f
        var x = width - step / 2
        for (i in levels.indices.reversed()) {
            val half = max(1.5f * density, (height / 2f - 4 * density) * levels[i])
            canvas.drawLine(x, mid - half, x, mid + half, bar)
            x -= step
            if (x < 0) break
        }
    }
}
