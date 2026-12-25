package app.stickerfind

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.SystemClock
import android.util.Log
import app.stickerfind.ml.WebpFrames
import app.stickerfind.ml.WebpWriter
import java.io.ByteArrayOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

/**
 * Makes a sticker fit what WhatsApp demands of one handed to it by another app (see [WebpWriter]).
 *
 * Stickers WhatsApp's own sticker maker produced are often 220 x 220 or over 500 KB. WhatsApp plays
 * those when it sends them itself, but handed back by a keyboard they arrive frozen on the first
 * frame, and pasted they are refused. So each one is brought within the rules, by the gentlest
 * means that works: left alone, then re-timed or padded without touching the picture, and only
 * then drawn again frame by frame.
 */
object StickerFit {
    private const val TAG = "StickerFit"
    private const val SIDE = WebpWriter.SIDE

    /** A canvas this close to full size is padded rather than redrawn: the difference can't be seen. */
    private const val NEAR_SIDE = 448

    /** Room left under the limit, since WhatsApp adds its own details to the file. */
    private const val HEADROOM = 4_000
    private const val SAMPLE_FRAMES = 5

    sealed class Fit {
        /** Already within the rules; send the original. */
        object AsIs : Fit()

        class Made(val bytes: ByteArray, val how: String) : Fit()

        class Failed(val why: String) : Fit()
    }

    /**
     * What to try, best first: a picture quality, and keeping one frame in every so many. Quality
     * goes first because a slightly softer sticker reads better than a jerky one; once it would
     * get muddy, frames go instead and the quality comes back up.
     */
    private val LADDER = listOf(
        75 to 1, 66 to 1, 56 to 1, 46 to 1, 38 to 1,
        60 to 2, 50 to 2, 40 to 2,
        50 to 3, 40 to 3, 30 to 3,
        40 to 4, 30 to 4, 22 to 4,
        30 to 6, 20 to 6, 12 to 6,
        15 to 8, 8 to 8,
    )

    private val encoders = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors().coerceIn(2, 4)) { r ->
        Thread(r, "sticker-fit").apply { priority = Thread.NORM_PRIORITY - 1 }
    }

    /** For work nobody is waiting on: one frame at a time, giving way to everything else. */
    private val gentleEncoder = Executors.newSingleThreadExecutor { r ->
        Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            r.run()
        }, "sticker-fit-gentle")
    }

    /**
     * [enlarge] draws a small sticker again at full size, so it looks in the chat as it always
     * did; without it a small sticker keeps its exact pixels and sits small in the square.
     */
    fun fit(bytes: ByteArray, enlarge: Boolean, gentle: Boolean = false): Fit {
        val started = SystemClock.elapsedRealtime()
        val verdict = WebpWriter.check(bytes)
        if (verdict.ok) return Fit.AsIs
        if (verdict.frames == 0) return Fit.Failed("not a WebP")
        val result = try {
            if (verdict.moving) moving(bytes, verdict, enlarge, if (gentle) gentleEncoder else encoders) else still(bytes, enlarge)
        } catch (e: Throwable) {
            // Out of memory included: a sticker that can't be fitted is still sent, as it was.
            Log.w(TAG, "fit failed", e)
            Fit.Failed(e.javaClass.simpleName)
        }
        val took = SystemClock.elapsedRealtime() - started
        when (result) {
            is Fit.Made -> Log.i(TAG, "${verdict.problems.joinToString("; ")} -> ${result.how} in $took ms")
            is Fit.Failed -> Log.w(TAG, "${verdict.problems.joinToString("; ")} -> gave up: ${result.why}")
            Fit.AsIs -> Unit
        }
        return result
    }

    private fun moving(bytes: ByteArray, verdict: WebpWriter.Verdict, enlarge: Boolean, pool: ExecutorService): Fit {
        val w = verdict.width
        val h = verdict.height
        val fitsInside = w <= SIDE && h <= SIDE
        val nearFull = w >= NEAR_SIDE && h >= NEAR_SIDE
        if (fitsInside && (!enlarge || nearFull)) {
            val padded = WebpWriter.recanvas(bytes)
            if (padded != null && padded.size <= WebpWriter.MAX_ANIMATED_BYTES && WebpWriter.check(padded).ok) {
                return Fit.Made(padded, if (verdict.rightSize) "re-timed, picture untouched" else "padded to ${SIDE}x$SIDE, picture untouched")
            }
        }
        return redraw(bytes, w, h, enlarge, pool)
    }

    /** Where a [w] x [h] picture goes on the square canvas. */
    private fun placement(w: Int, h: Int, enlarge: Boolean): RectF {
        var scale = minOf(SIDE.toFloat() / w, SIDE.toFloat() / h)
        if (!enlarge) scale = minOf(1f, scale)
        val dw = (w * scale).roundToInt().coerceIn(1, SIDE)
        val dh = (h * scale).roundToInt().coerceIn(1, SIDE)
        val left = (SIDE - dw) / 2f
        val top = (SIDE - dh) / 2f
        return RectF(left, top, left + dw, top + dh)
    }

    private class Stop : RuntimeException()

    /**
     * Draws every frame onto the square canvas and encodes it afresh. Quality comes down, and then
     * frames are dropped, until the file is under WhatsApp's limit.
     */
    private fun redraw(bytes: ByteArray, w: Int, h: Int, enlarge: Boolean, pool: ExecutorService): Fit {
        val count = minOf(WebpFrames.info(bytes)?.frames ?: return Fit.Failed("unreadable animation"), MAX_FRAMES)
        val exif = WebpWriter.chunk(bytes, "EXIF")
        val budget = WebpWriter.MAX_ANIMATED_BYTES - HEADROOM
        val dest = placement(w, h, enlarge)

        // A few frames at two qualities say roughly where on the ladder the whole thing will fit.
        val (at80, at40) = sample(bytes, dest, count) ?: return Fit.Failed("couldn't read the frames")
        fun guess(quality: Int, frames: Int): Float {
            val each = when {
                quality >= 40 -> at40 + (at80 - at40) * (quality - 40) / 40f
                else -> at40 * (0.45f + 0.55f * quality / 40f)
            }
            return frames * (each + 24) + (exif?.size ?: 0) + 60
        }
        var rung = LADDER.indexOfFirst { (quality, every) -> guess(quality, (count + every - 1) / every) <= budget * 0.97f }
        if (rung < 0) rung = LADDER.lastIndex

        while (rung < LADDER.size) {
            val (quality, every) = LADDER[rung]
            val frames = pass(bytes, dest, quality, budget - (exif?.size ?: 0) - 60, count, pool) { it % every == 0 }
            if (frames != null && frames.isNotEmpty()) {
                val legal = WebpWriter.legalDurations(frames.map { it.durationMs })
                frames.forEachIndexed { i, f -> f.durationMs = legal[i] }
                val out = WebpWriter.assemble(SIDE, SIDE, frames, exif)
                if (out.size <= WebpWriter.MAX_ANIMATED_BYTES) {
                    val dropped = if (frames.size < count) ", ${frames.size} of $count frames" else ""
                    return Fit.Made(out, "redrawn at ${SIDE}x$SIDE, quality $quality$dropped")
                }
            }
            rung++
        }
        return Fit.Failed("still over ${WebpWriter.MAX_ANIMATED_BYTES / 1000} KB at the lowest quality")
    }

    /** The average size of an encoded frame at quality 80 and at quality 40. */
    private fun sample(bytes: ByteArray, dest: RectF, count: Int): Pair<Float, Float>? {
        val step = maxOf(1, count / SAMPLE_FRAMES)
        val frame = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frame)
        val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        var at80 = 0L
        var at40 = 0L
        var taken = 0
        val ok = try {
            WebpFrames.replay(bytes) { i, _, screen, _ ->
                if (i % step != 0) return@replay
                frame.eraseColor(Color.TRANSPARENT)
                canvas.drawBitmap(screen, null, dest, smooth)
                at80 += WebpWriter.frameData(webp(frame, 80))?.size ?: 0
                at40 += WebpWriter.frameData(webp(frame, 40))?.size ?: 0
                taken++
            }
        } finally {
            frame.recycle()
        }
        return if (ok && taken > 0) at80.toFloat() / taken to at40.toFloat() / taken else null
    }

    /**
     * One run through the animation, encoding the frames [keep] picks; the time of a frame left
     * out goes to the one before it. Null if they came to more than [budget] bytes, or a frame
     * couldn't be read.
     */
    private fun pass(
        bytes: ByteArray,
        dest: RectF,
        quality: Int,
        budget: Int,
        count: Int,
        pool: ExecutorService,
        keep: (Int) -> Boolean,
    ): List<WebpWriter.Frame>? {
        val jobs = ArrayList<Future<ByteArray?>>()
        val durations = ArrayList<Int>()
        val used = AtomicInteger(0)
        // Each waiting frame is a megabyte of pixels; don't let them pile up faster than they're encoded.
        val room = Semaphore(6)
        val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val complete = try {
            WebpFrames.replay(bytes) { i, _, screen, duration ->
                if (i >= count || used.get() > budget) throw Stop()
                if (!keep(i)) {
                    if (durations.isNotEmpty()) durations[durations.lastIndex] += duration
                    return@replay
                }
                room.acquire()
                val frame = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
                Canvas(frame).drawBitmap(screen, null, dest, smooth)
                durations.add(duration)
                jobs.add(
                    pool.submit<ByteArray?> {
                        try {
                            WebpWriter.frameData(webp(frame, quality))?.also { used.addAndGet(it.size + 24) }
                        } finally {
                            frame.recycle()
                            room.release()
                        }
                    },
                )
            }
        } catch (e: Stop) {
            false
        }
        val data = jobs.map { it.get() }
        if (!complete || used.get() > budget || data.any { it == null }) return null
        return data.mapIndexed { i, d -> WebpWriter.Frame(d!!, durations[i]) }
    }

    /** A still sticker of the wrong size, drawn onto the square canvas. */
    private fun still(bytes: ByteArray, enlarge: Boolean): Fit {
        val size = WebpWriter.stillSize(bytes) ?: return Fit.Failed("not a WebP")
        // Decoding takes the whole picture in memory; nothing this big was ever a sticker.
        if (maxOf(size.first, size.second) > MAX_SOURCE_SIDE) return Fit.Failed("${size.first}x${size.second} is too big")
        return drawn(bytes, WebpWriter.chunk(bytes, "EXIF"), enlarge)
    }

    /** Any still picture (PNG, JPEG, a WebP that is too heavy) as a sticker within WhatsApp's limits. */
    fun fromPicture(bytes: ByteArray): Fit = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        // Photos come far bigger than a sticker: read them at a size close to it.
        var step = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (step * 2) >= SIDE) step *= 2
        drawn(bytes, null, enlarge = true, step)
    } catch (e: Throwable) {
        Log.w(TAG, "couldn't make a sticker of it", e)
        Fit.Failed(e.javaClass.simpleName)
    }

    private fun drawn(bytes: ByteArray, exif: ByteArray?, enlarge: Boolean, step: Int = 1): Fit {
        val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = step })
            ?: return Fit.Failed("couldn't decode")
        val frame = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        frame.eraseColor(Color.TRANSPARENT)
        Canvas(frame).drawBitmap(source, null, placement(source.width, source.height, enlarge), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        source.recycle()
        try {
            for (quality in intArrayOf(92, 85, 75, 65, 55, 45, 35, 25)) {
                val out = WebpWriter.withExif(webp(frame, quality), exif)
                if (out.size <= WebpWriter.MAX_STILL_BYTES) return Fit.Made(out, "redrawn at ${SIDE}x$SIDE, quality $quality")
            }
        } finally {
            frame.recycle()
        }
        return Fit.Failed("still over ${WebpWriter.MAX_STILL_BYTES / 1024} KB at the lowest quality")
    }

    @Suppress("DEPRECATION")
    private fun webp(frame: Bitmap, quality: Int): ByteArray {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        val out = ByteArrayOutputStream(48 * 1024)
        frame.compress(format, quality, out)
        return out.toByteArray()
    }

    /** Longer animations than this are cut off, as they are everywhere else in the app. */
    private const val MAX_FRAMES = 150
    private const val MAX_SOURCE_SIDE = 4096
}
