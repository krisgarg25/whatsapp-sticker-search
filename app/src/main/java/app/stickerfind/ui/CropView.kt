package app.stickerfind.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import app.stickerfind.R
import app.stickerfind.sound.StickerArt
import kotlin.math.max
import kotlin.math.min

/**
 * Frames a photo for a sticker. Drag to move it, pinch to zoom, double-tap to start over. What is
 * shown is exactly what will be made: the shape, the white outline, and the see-through corners,
 * with the rest of the photo dimmed around it.
 *
 * Positions are kept in sticker units (the 512 x 512 square), so the view can be any size.
 */
class CropView(ctx: Context) : View(ctx) {
    var bitmap: Bitmap? = null
        set(value) {
            field = value
            reset()
        }

    var shape = StickerArt.Shape.ROUNDED
        set(value) {
            field = value
            settle()
            invalidate()
        }

    var outline = true
        set(value) {
            field = value
            invalidate()
        }

    /** Called when the user has moved or zoomed the photo. */
    var onChanged: () -> Unit = {}

    /** Photo pixels to sticker units. */
    private val matrix = Matrix()
    private val smooth = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val dimmed = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 70 }
    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        setShadowLayer(7f, 0f, 2f, 0x47000000)
    }
    private val guide = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x80FFFFFF.toInt()
        strokeWidth = 2f
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null) // the outline's shadow needs it
        isFocusable = true
        contentDescription = ctx.getString(R.string.crop_say)
    }

    private val units get() = width / StickerArt.SIDE.toFloat()

    private val scaler = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            if (shape == StickerArt.Shape.WHOLE) return false
            val now = currentScale()
            val f = (now * d.scaleFactor).coerceIn(minScale(), minScale() * MAX_ZOOM) / now
            matrix.postScale(f, f, d.focusX / units, d.focusY / units)
            settle()
            invalidate()
            onChanged()
            return true
        }
    })

    private val gestures = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            if (shape == StickerArt.Shape.WHOLE) return false
            matrix.postTranslate(-dx / units, -dy / units)
            settle()
            invalidate()
            onChanged()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            reset()
            onChanged()
            return true
        }
    })

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Always square: it previews a square sticker.
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, w)
    }

    @SuppressLint("ClickableViewAccessibility") // Double-tap does what a click would; announced in the description.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (bitmap == null) return super.onTouchEvent(event)
        parent?.requestDisallowInterceptTouchEvent(event.actionMasked != MotionEvent.ACTION_UP && event.actionMasked != MotionEvent.ACTION_CANCEL)
        scaler.onTouchEvent(event)
        if (!scaler.isInProgress) gestures.onTouchEvent(event)
        return true
    }

    /** Fills the shape with the photo, centred: the usual starting point. */
    fun reset() {
        val b = bitmap ?: return
        val area = StickerArt.pictureArea(shape, outline)
        val s = max(area.width() / b.width, area.height() / b.height)
        matrix.reset()
        matrix.postScale(s, s)
        matrix.postTranslate(area.centerX() - b.width * s / 2, area.centerY() - b.height * s / 2)
        invalidate()
    }

    /** The part of the photo, in its own pixels, that fills the picture area. */
    fun crop(): RectF {
        val area = StickerArt.pictureArea(shape, outline)
        val inverse = Matrix()
        matrix.invert(inverse)
        return RectF(area).also { inverse.mapRect(it) }
    }

    private fun currentScale(): Float {
        val v = FloatArray(9)
        matrix.getValues(v)
        return v[Matrix.MSCALE_X]
    }

    /** Zoomed out as far as this goes: the whole photo fits inside the shape. */
    private fun minScale(): Float {
        val b = bitmap ?: return 1f
        val area = StickerArt.pictureArea(shape, outline)
        return min(area.width() / b.width, area.height() / b.height)
    }

    /** Keeps the photo from being dragged out of the shape altogether. */
    private fun settle() {
        val b = bitmap ?: return
        val area = StickerArt.pictureArea(shape, outline)
        val r = RectF(0f, 0f, b.width.toFloat(), b.height.toFloat()).also { matrix.mapRect(it) }
        var dx = 0f
        var dy = 0f
        // Wider than the area: no gap at either side. Narrower: stays inside it.
        dx = if (r.width() >= area.width()) {
            when {
                r.left > area.left -> area.left - r.left
                r.right < area.right -> area.right - r.right
                else -> 0f
            }
        } else {
            area.centerX() - r.centerX()
        }
        dy = if (r.height() >= area.height()) {
            when {
                r.top > area.top -> area.top - r.top
                r.bottom < area.bottom -> area.bottom - r.bottom
                else -> 0f
            }
        } else {
            area.centerY() - r.centerY()
        }
        matrix.postTranslate(dx, dy)
    }

    override fun onDraw(canvas: Canvas) {
        val b = bitmap ?: return
        canvas.save()
        canvas.scale(units, units)
        if (shape == StickerArt.Shape.WHOLE) {
            val art = StickerArt.render(b, RectF(), shape, outline)
            canvas.drawBitmap(art, 0f, 0f, smooth)
            art.recycle()
            canvas.restore()
            return
        }
        val area = StickerArt.pictureArea(shape, outline)
        // What won't be in the sticker, faint, so it's clear what moving the photo would bring in.
        canvas.drawBitmap(b, matrix, dimmed)
        if (outline) {
            val ring = RectF(area).apply { inset(-14f, -14f) }
            canvas.drawPath(StickerArt.shapePath(shape, ring), white)
        }
        canvas.save()
        canvas.clipPath(StickerArt.shapePath(shape, area))
        canvas.drawBitmap(b, matrix, smooth)
        // Thirds, to help place a face.
        val w = area.width() / 3
        val h = area.height() / 3
        for (i in 1..2) {
            canvas.drawLine(area.left + w * i, area.top, area.left + w * i, area.bottom, guide)
            canvas.drawLine(area.left, area.top + h * i, area.right, area.top + h * i, guide)
        }
        canvas.restore()
        canvas.restore()
    }

    // ---- accessibility: move and zoom without gestures ----

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        if (bitmap == null || shape == StickerArt.Shape.WHOLE) return
        info.addAction(AccessibilityNodeInfo.AccessibilityAction(ZOOM_IN, context.getString(R.string.crop_in)))
        info.addAction(AccessibilityNodeInfo.AccessibilityAction(ZOOM_OUT, context.getString(R.string.crop_out)))
        info.addAction(AccessibilityNodeInfo.AccessibilityAction(RESET, context.getString(R.string.crop_reset)))
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val f = when (action) {
            ZOOM_IN -> 1.25f
            ZOOM_OUT -> 0.8f
            RESET -> {
                reset()
                onChanged()
                return true
            }
            else -> return super.performAccessibilityAction(action, arguments)
        }
        val now = currentScale()
        val g = (now * f).coerceIn(minScale(), minScale() * MAX_ZOOM) / now
        matrix.postScale(g, g, StickerArt.SIDE / 2f, StickerArt.SIDE / 2f)
        settle()
        invalidate()
        onChanged()
        return true
    }

    private companion object {
        const val MAX_ZOOM = 8f
        val ZOOM_IN = View.generateViewId()
        val ZOOM_OUT = View.generateViewId()
        val RESET = View.generateViewId()
    }
}
