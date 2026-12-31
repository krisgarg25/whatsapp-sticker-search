package app.stickerfind.ui.help

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.SparseArray
import androidx.core.content.res.ResourcesCompat
import app.stickerfind.R
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** What the scenes are drawn with, on a sheet [W] wide and [H] high whatever the real size. */
class Stage(private val ctx: Context) {
    private lateinit var c: Canvas
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val box = RectF()
    private val path = Path()
    private val bold: Typeface = ResourcesCompat.getFont(ctx, R.font.bricolage_bold) ?: Typeface.DEFAULT_BOLD
    private val plain: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val icons = SparseArray<Drawable>()

    private val night = !ctx.resources.getBoolean(R.bool.light_system_bars)
    val panel = if (night) 0xFF17403A.toInt() else 0xFFBFEDE3.toInt()
    val panelDeep = if (night) 0xFF1E5048.toInt() else 0xFFA6E0D3.toInt()
    val body = if (night) 0xFF050E0C.toInt() else 0xFF14312B.toInt()
    val screen = if (night) 0xFF0C1F1B.toInt() else 0xFFF8F2E6.toInt()
    val card = if (night) 0xFF1D3A34.toInt() else 0xFFFFFDF8.toInt()
    val ink = if (night) 0xFFE3EEE9.toInt() else 0xFF14312B.toInt()
    val dim = if (night) 0xFF93A8A0.toInt() else 0xFF6C7B75.toInt()
    val tile = if (night) 0xFF40594F.toInt() else 0xFFBAD4CB.toInt()
    val keys = if (night) 0xFF122823.toInt() else 0xFFE4DBC9.toInt()
    val key = if (night) 0xFF2A443D.toInt() else 0xFFFFFDF8.toInt()
    val teal = ctx.getColor(R.color.brand)
    val mine = if (night) 0xFF1B5B4F.toInt() else 0xFFD5F3D9.toInt()
    val sun = ctx.getColor(R.color.sun)
    val white = 0xFFFFFDF8.toInt()
    val dark = 0xFF14312B.toInt()

    fun begin(canvas: Canvas) {
        c = canvas
        c.drawColor(panel)
        // Two soft shapes behind, so the panel isn't a flat slab.
        oval(24f, 206f, 74f, panelDeep, 0.55f)
        oval(338f, 26f, 58f, panelDeep, 0.55f)
    }

    fun curtain(alpha: Float) {
        if (alpha > 0f) fill(0f, 0f, W, H, 0f, panel, alpha)
    }

    // ---- time ----

    /** How far along [t] is between [from] and [to], from 0 to 1, easing at both ends. */
    fun ease(t: Float, from: Float, to: Float): Float {
        val x = ((t - from) / (to - from)).coerceIn(0f, 1f)
        return x * x * (3 - 2 * x)
    }

    /** 0 before [at], then 1 with a little bounce on arriving. */
    fun pop(t: Float, at: Float, over: Float = 0.38f): Float {
        val x = ((t - at) / over).coerceIn(0f, 1f)
        if (x <= 0f) return 0f
        val y = x - 1
        return 1 + 2.7f * y * y * y + 1.7f * y * y
    }

    fun mix(a: Float, b: Float, x: Float) = a + (b - a) * x

    fun wave(t: Float, period: Float, shift: Float = 0f) = sin((t / period + shift) * 2 * PI).toFloat()

    fun typed(text: String, t: Float, from: Float, to: Float) = text.take((text.length * ((t - from) / (to - from)).coerceIn(0f, 1f)).toInt())

    // ---- shapes ----

    private fun see(alpha: Float, color: Int) {
        paint.color = color
        paint.alpha = ((color ushr 24) * alpha.coerceIn(0f, 1f)).toInt()
    }

    fun fill(l: Float, t: Float, r: Float, b: Float, round: Float, color: Int, alpha: Float = 1f) {
        paint.style = Paint.Style.FILL
        see(alpha, color)
        box.set(l, t, r, b)
        c.drawRoundRect(box, round, round, paint)
    }

    fun line(l: Float, t: Float, r: Float, b: Float, round: Float, color: Int, thick: Float, alpha: Float = 1f) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = thick
        see(alpha, color)
        box.set(l, t, r, b)
        c.drawRoundRect(box, round, round, paint)
        paint.style = Paint.Style.FILL
    }

    fun oval(x: Float, y: Float, r: Float, color: Int, alpha: Float = 1f) {
        paint.style = Paint.Style.FILL
        see(alpha, color)
        c.drawCircle(x, y, r, paint)
    }

    fun ring(x: Float, y: Float, r: Float, color: Int, thick: Float, alpha: Float = 1f, sweep: Float = 1f) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = thick
        paint.strokeCap = Paint.Cap.ROUND
        see(alpha, color)
        box.set(x - r, y - r, x + r, y + r)
        c.drawArc(box, -90f, 360f * sweep, false, paint)
        paint.style = Paint.Style.FILL
    }

    /** The two curved lines of a loudspeaker's sound, opening to the right. */
    fun sound(x: Float, y: Float, r: Float, color: Int, thick: Float, alpha: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = thick
        paint.strokeCap = Paint.Cap.ROUND
        see(alpha, color)
        box.set(x - r, y - r, x + r, y + r)
        c.drawArc(box, -38f, 76f, false, paint)
        paint.style = Paint.Style.FILL
    }

    /** One of the app's texts, in the language it is speaking. */
    fun word(id: Int): String = ctx.getString(id)

    fun stickers(n: Int): String = ctx.resources.getQuantityString(R.plurals.count_stickers, n, n.toString())

    fun chosen(n: Int): String = ctx.resources.getQuantityString(R.plurals.count_selected, n, n.toString())

    /** Never wider than [room]: words that are longer in another language are drawn smaller. */
    fun text(
        s: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        strong: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT,
        alpha: Float = 1f,
        room: Float = Float.MAX_VALUE,
    ) {
        val wide = if (room == Float.MAX_VALUE) 0f else width(s, size, strong)
        paint.style = Paint.Style.FILL
        paint.typeface = if (strong) bold else plain
        paint.textSize = if (wide > room) size * room / wide else size
        paint.textAlign = align
        see(alpha, color)
        c.drawText(s, x, y, paint)
    }

    fun width(s: String, size: Float, strong: Boolean = false): Float {
        paint.typeface = if (strong) bold else plain
        paint.textSize = size
        return paint.measureText(s)
    }

    fun art(id: Int, x: Float, y: Float, size: Float, turn: Float = 0f, alpha: Float = 1f) {
        if (size <= 0.5f || alpha <= 0f) return
        val bmp = Art.get(ctx, id) ?: return
        paint.style = Paint.Style.FILL
        paint.color = -1
        paint.alpha = (255 * alpha.coerceIn(0f, 1f)).toInt()
        box.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2)
        c.save()
        c.rotate(turn, x, y)
        c.drawBitmap(bmp, null, box, paint)
        c.restore()
    }

    fun icon(id: Int, x: Float, y: Float, size: Float, color: Int, alpha: Float = 1f) {
        val d = icons.get(id) ?: (ctx.getDrawable(id) ?: return).mutate().also { icons.put(id, it) }
        d.setTint(color)
        d.alpha = (255 * alpha.coerceIn(0f, 1f)).toInt()
        d.setBounds((x - size / 2).toInt(), (y - size / 2).toInt(), (x + size / 2).toInt(), (y + size / 2).toInt())
        d.draw(c)
    }

    fun within(l: Float, t: Float, r: Float, b: Float, round: Float, what: Stage.() -> Unit) {
        c.save()
        path.reset()
        box.set(l, t, r, b)
        path.addRoundRect(box, round, round, Path.Direction.CW)
        c.clipPath(path)
        what()
        c.restore()
    }

    fun scaled(x: Float, y: Float, by: Float, what: Stage.() -> Unit) {
        c.save()
        c.scale(by, by, x, y)
        what()
        c.restore()
    }

    // ---- the phone and what is on it ----

    /** The phone, standing on the lower edge of the sheet. */
    fun phone(what: Stage.() -> Unit) {
        fill(L - 6, 12f, RIGHT + 6, H + 40, 27f, body)
        within(L, 18f, RIGHT, H + 40, 21f) {
            fill(L, 18f, RIGHT, H + 40, 0f, screen)
            what()
        }
    }

    fun chat(name: String = "Riya", says: String? = null) {
        fill(L, 18f, RIGHT, 44f, 0f, teal)
        oval(L + 20, 31f, 8f, sun)
        art(R.drawable.art_party_girl, L + 20, 31f, 15f)
        text(name, L + 34, 35f, 10.5f, white, strong = true)
        if (says != null) {
            val w = min(width(says, 9f), 160f) + 16
            fill(L + 7, 51f, L + 7 + w, 69f, 8f, card)
            text(says, L + 15, 63f, 9f, ink, room = 160f)
        }
    }

    fun keyboard(top: Float = KEYS) {
        fill(L, top, RIGHT, H + 40, 0f, keys)
        for (row in 0 until 3) {
            val n = 10 - row
            val w = 17f
            val x0 = (L + RIGHT) / 2 - (n * 19.4f - 2.4f) / 2
            for (i in 0 until n) fill(x0 + i * 19.4f, top + 8 + row * 22f, x0 + i * 19.4f + w, top + 25 + row * 22f, 4f, key)
        }
    }

    fun messageBox(text: String, caret: Boolean = true, bottom: Float = KEYS) {
        fill(L + 6, bottom - 26, RIGHT - 32, bottom - 6, 10f, card)
        if (text.isEmpty()) this.text(word(R.string.demo_message), L + 17, bottom - 12.5f, 9.5f, dim) else this.text(text, L + 17, bottom - 12.5f, 9.5f, ink)
        if (caret && text.isNotEmpty()) fill(L + 18 + width(text, 9.5f), bottom - 22, L + 19.2f + width(text, 9.5f), bottom - 10, 0f, teal)
        oval(RIGHT - 17, bottom - 16, 10.5f, teal)
        icon(R.drawable.ic_mic, RIGHT - 17, bottom - 16, 12f, white)
    }

    fun roundButton(x: Float, y: Float, by: Float = 1f, alpha: Float = 1f) {
        if (alpha <= 0f) return
        oval(x, y + 1.5f, 15f * by, dark, 0.22f * alpha)
        oval(x, y, 14.5f * by, teal, alpha)
        icon(R.drawable.ic_sticker, x, y, 18f * by, white, alpha)
    }

    /** The search sheet, its top edge at [top], over the keyboard. */
    fun sheet(top: Float, query: String, stickers: List<Int>, gone: Int = -1) {
        if (top >= KEYS - 1) return
        within(L, top, RIGHT, KEYS, 0f) {
            fill(L, top, RIGHT, KEYS + 30, 15f, card)
            fill(150f, top + 4, 176f + 24, top + 6.5f, 1.5f, dim, 0.5f)
            searchPill(top + 11, query, if (night) screen else 0xFFEDE4D2.toInt())
            for ((i, a) in stickers.withIndex()) {
                val x = tileX(i)
                fill(x - 21, top + 35, x + 21, top + 77, 9f, tile)
                if (i != gone) art(a, x, top + 56, 35f)
            }
        }
    }

    fun searchPill(top: Float, query: String, color: Int) {
        fill(L + 8, top, RIGHT - 8, top + 18, 9f, color)
        icon(R.drawable.ic_search, L + 19, top + 9, 11f, dim)
        if (query.isEmpty()) text(word(R.string.search_hint), L + 29, top + 12.4f, 9f, dim, room = 156f) else text(query, L + 29, top + 12.4f, 9.5f, ink, room = 156f)
    }

    fun tileX(i: Int) = L + 28 + i * 48f

    /** The app itself: its teal band with the search box. */
    fun app(query: String = "") {
        fill(L, 18f, RIGHT, 62f, 0f, ctx.getColor(R.color.header))
        fill(L, 50f, RIGHT, 68f, 12f, ctx.getColor(R.color.header))
        text(word(R.string.app_name).removeSuffix(" dev"), L + 10, 33f, 10f, white, strong = true)
        searchPill(41f, query, if (night) screen else white)
    }

    /** A tile of the app's grid: four across, [row] by [row] from [top]. */
    fun gridX(i: Int) = L + 27.5f + (i % 4) * 48.3f

    fun gridY(i: Int, top: Float) = top + 22 + (i / 4) * 47f

    fun gridTile(i: Int, top: Float, art: Int, alpha: Float = 1f, by: Float = 1f, chosen: Float = 0f) {
        val x = gridX(i)
        val y = gridY(i, top)
        val h = 21.5f * by
        fill(x - h, y - h, x + h, y + h, 9f, if (chosen > 0.5f) panel else tile, alpha)
        art(art, x, y, 36f * by * (1 - 0.1f * chosen), alpha = alpha)
        if (chosen > 0f) {
            line(x - h + 1, y - h + 1, x + h - 1, y + h - 1, 8f, teal, 2.2f, chosen)
            tick(x - h + 6, y - h + 6, 6.5f * chosen)
        }
    }

    fun tick(x: Float, y: Float, r: Float) {
        if (r <= 0f) return
        oval(x, y, r, white)
        oval(x, y, r * 0.86f, teal)
        icon(R.drawable.ic_check, x, y, r * 1.4f, white)
    }

    fun chip(label: String, x: Float, y: Float, on: Float, size: Float = 9f): Float {
        val w = width(label, size) + 16
        fill(x, y, x + w, y + 17, 8.5f, card)
        if (on > 0f) fill(x, y, x + w, y + 17, 8.5f, if (night) sun else teal, on)
        text(label, x + 8, y + 11.8f, size, if (on > 0.5f) (if (night) dark else white) else ink)
        return x + w + 5
    }

    /** A sticker on its way into the chat; once it has [landed] fully it gets its two ticks. */
    fun sent(id: Int, x: Float, y: Float, size: Float, landed: Float) {
        art(id, x, y, size)
        if (landed >= 1f) {
            icon(R.drawable.ic_check, x + size / 2 - 5, y + size / 2 - 1, 9f, teal)
            icon(R.drawable.ic_check, x + size / 2 - 1, y + size / 2 - 1, 9f, teal)
        }
    }

    // ---- the finger ----

    /**
     * A fingertip going from place to place: [path] is time, x, y, time, x, y… and it presses at
     * each of [taps] for a moment.
     */
    fun finger(t: Float, path: FloatArray, taps: FloatArray, hold: Float = 0.22f) {
        val n = path.size / 3
        if (t < path[0]) return
        var x = path[(n - 1) * 3 + 1]
        var y = path[(n - 1) * 3 + 2]
        for (i in 0 until n - 1) {
            val t1 = path[(i + 1) * 3]
            if (t < t1) {
                // It rests, then moves in the last stretch before it is due.
                val e = ease(t, max(path[i * 3], t1 - 0.55f), t1)
                x = mix(path[i * 3 + 1], path[(i + 1) * 3 + 1], e)
                y = mix(path[i * 3 + 2], path[(i + 1) * 3 + 2], e)
                break
            }
        }
        var press = 0f
        for (at in taps) {
            press = max(press, min(ease(t, at - 0.1f, at), 1 - ease(t, at + hold, at + hold + 0.12f)))
            val spread = (t - at) / 0.45f
            if (spread in 0f..1f) ring(x, y, 9 + 14 * spread, if (night) sun else teal, 2f, 1 - spread)
        }
        val seen = min(ease(t, path[0], path[0] + 0.25f), 1 - ease(t, path[(n - 1) * 3] + 0.35f, path[(n - 1) * 3] + 0.6f))
        val r = 11f - 2.4f * press
        // See-through, so what it touches can still be made out.
        oval(x, y, r, sun, 0.5f * seen)
        ring(x, y, r, white, 3.4f, seen)
        ring(x, y, r, dark, 1.5f, seen)
    }

    companion object {
        const val W = 360f
        const val H = 230f

        /** The phone's screen, left and right, and the top of its keyboard. */
        const val L = 80f
        const val RIGHT = 280f
        const val KEYS = 160f
    }
}

/** The drawn stickers the demos and the empty screens use, kept small and in memory once read. */
object Art {
    private val kept = SparseArray<Bitmap>()

    fun get(ctx: Context, id: Int): Bitmap? = kept.get(id) ?: BitmapFactory.decodeResource(
        ctx.resources,
        id,
        BitmapFactory.Options().apply {
            inScaled = false
            inSampleSize = 2
        },
    )?.also { kept.put(id, it) }
}
