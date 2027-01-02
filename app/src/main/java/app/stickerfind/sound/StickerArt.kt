package app.stickerfind.sound

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import app.stickerfind.StickerFit
import app.stickerfind.data.StickerMeta
import app.stickerfind.ml.WebpFrames
import app.stickerfind.ml.WebpWriter
import java.io.ByteArrayOutputStream

/**
 * Turns a photo into a sticker: a 512 x 512 picture with see-through corners, in the shape the user
 * chose, with the white outline stickers usually have. Also brings a sticker from the library
 * within WhatsApp's rules, and writes the result as WhatsApp wants a still sticker: WebP, at most
 * 100 KB.
 */
object StickerArt {
    const val SIDE = WebpWriter.SIDE

    /** Room around the shape, so the outline and its shadow aren't cut off at the edge. */
    private const val MARGIN = 18
    private const val OUTLINE = 14

    enum class Shape { ROUNDED, CIRCLE, WHOLE }

    /**
     * Where the picture itself sits inside the 512 square for [shape]: the area a crop frames.
     * Shared with the crop view, so what is framed on screen is exactly what is drawn.
     */
    fun pictureArea(shape: Shape, outline: Boolean): RectF {
        val inset = MARGIN + if (outline) OUTLINE else 0
        return RectF(inset.toFloat(), inset.toFloat(), (SIDE - inset).toFloat(), (SIDE - inset).toFloat())
    }

    /** The outline of [shape] around [r]. */
    fun shapePath(shape: Shape, r: RectF): Path = Path().apply {
        when (shape) {
            Shape.CIRCLE -> addOval(r, Path.Direction.CW)
            Shape.ROUNDED -> {
                val radius = r.width() * 0.2f
                addRoundRect(r, radius, radius, Path.Direction.CW)
            }
            Shape.WHOLE -> {
                val radius = minOf(r.width(), r.height()) * 0.06f
                addRoundRect(r, radius, radius, Path.Direction.CW)
            }
        }
    }

    /**
     * The sticker for a photo. [crop] is the part of [src] (in its own pixels) that fills the
     * picture area; for [Shape.WHOLE] it is ignored and the whole photo is fitted in.
     */
    fun render(src: Bitmap, crop: RectF, shape: Shape, outline: Boolean): Bitmap {
        val out = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        out.eraseColor(Color.TRANSPARENT)
        val c = Canvas(out)
        val smooth = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val area = pictureArea(shape, outline)
        val dest: RectF
        val source: RectF
        if (shape == Shape.WHOLE) {
            source = RectF(0f, 0f, src.width.toFloat(), src.height.toFloat())
            val scale = minOf(area.width() / src.width, area.height() / src.height)
            val w = src.width * scale
            val h = src.height * scale
            dest = RectF(area.centerX() - w / 2, area.centerY() - h / 2, area.centerX() + w / 2, area.centerY() + h / 2)
        } else {
            source = crop
            dest = area
        }
        if (outline) {
            val ring = RectF(dest).apply { inset(-OUTLINE.toFloat(), -OUTLINE.toFloat()) }
            val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                // A soft shadow, so the outline still shows against a light chat background.
                setShadowLayer(7f, 0f, 2f, 0x47000000)
            }
            c.drawPath(shapePath(shape, ring), white)
        }
        c.save()
        c.clipPath(shapePath(shape, dest))
        // The crop may reach past the photo's edges when zoomed out; that part stays see-through.
        val m = android.graphics.Matrix().apply { setRectToRect(source, dest, android.graphics.Matrix.ScaleToFit.FILL) }
        c.drawBitmap(src, m, smooth)
        c.restore()
        return out
    }

    /** [bmp] as a still WebP sticker of at most 100 KB, with [exif] carried in it. */
    fun encodeStill(bmp: Bitmap, exif: ByteArray?): ByteArray {
        var last: ByteArray? = null
        for (quality in intArrayOf(92, 86, 80, 72, 64, 56, 48, 40, 32, 24)) {
            val out = WebpWriter.withExif(webp(bmp, quality), exif)
            last = out
            if (out.size <= WebpWriter.MAX_STILL_BYTES) return out
        }
        return last!!
    }

    fun png(bmp: Bitmap): ByteArray = ByteArrayOutputStream(256 * 1024).also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

    /**
     * A sticker from the library, ready to be a sound sticker's picture: within WhatsApp's rules,
     * and labelled with [exif] in place of whatever it said before (a WhatsApp sound sticker's own
     * sound fingerprint must not come along, since the sound here is a different one).
     */
    fun fromSticker(original: ByteArray, exif: ByteArray): ByteArray {
        val bytes = settled(original)
        val webp = WebpWriter.check(bytes).frames > 0
        val ready = when {
            !webp -> {
                // A PNG or JPEG in the library: drawn into the square like a photo, whole.
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: error("can't read that sticker")
                return encodeStill(fitted(bmp), exif)
            }
            WebpWriter.check(bytes).ok -> bytes
            else -> when (val fit = StickerFit.fit(bytes, enlarge = true)) {
                is StickerFit.Fit.Made -> fit.bytes
                StickerFit.Fit.AsIs -> bytes
                is StickerFit.Fit.Failed -> error(fit.why)
            }
        }
        return WebpWriter.replaceExif(ready, exif)
    }

    /** [bytes], unless it is an animation in which nothing moves: then the still picture it amounts to. */
    fun settled(bytes: ByteArray): ByteArray {
        if (!WebpFrames.isAnimated(bytes) || WebpFrames.moves(bytes)) return bytes
        WebpFrames.asStill(bytes)?.let { return it }
        // Its one frame covers only part of the square, so it has to be drawn.
        return encodeStill(firstFrame(bytes) ?: return bytes, WebpWriter.chunk(bytes, "EXIF"))
    }

    /** The first frame of a sticker (or the picture of a still one), at full size. */
    fun firstFrame(bytes: ByteArray): Bitmap? {
        if (WebpFrames.isAnimated(bytes)) return WebpFrames.sample(bytes)?.firstOrNull()?.let(::fitted)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let(::fitted)
    }

    /** [bmp] centred on the 512 square, enlarged or shrunk to fill it without cropping. */
    private fun fitted(bmp: Bitmap): Bitmap {
        if (bmp.width == SIDE && bmp.height == SIDE) return bmp
        val out = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        val scale = minOf(SIDE.toFloat() / bmp.width, SIDE.toFloat() / bmp.height)
        val w = bmp.width * scale
        val h = bmp.height * scale
        Canvas(out).drawBitmap(bmp, null, RectF((SIDE - w) / 2, (SIDE - h) / 2, (SIDE + w) / 2, (SIDE + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    /** The label written into every sticker made here, so it says what it is if shared on. */
    fun exif(name: String) = StickerMeta.exifFor(StickerMeta.jsonFor(name, "Sticker Search sounds", "Sticker Search"))

    @Suppress("DEPRECATION")
    private fun webp(frame: Bitmap, quality: Int): ByteArray {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        val out = ByteArrayOutputStream(64 * 1024)
        frame.compress(format, quality, out)
        return out.toByteArray()
    }
}
