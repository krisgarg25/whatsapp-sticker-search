package app.stickerfind

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.util.concurrent.Executors

object Thumbs {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 6).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }
    private val pool = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())

    /** First frame only for animated stickers, scaled so the longer side is at most [maxPx]. */
    fun decode(ctx: Context, uri: Uri, maxPx: Int): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width
            val h = info.size.height
            refuseHuge(w, h)
            val longest = maxOf(w, h)
            if (longest > maxPx) {
                decoder.setTargetSize(maxOf(1, w * maxPx / longest), maxOf(1, h * maxPx / longest))
            }
        }
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }

    /** A file can claim any size it likes; one bigger than any camera takes is not worth the memory. */
    private fun refuseHuge(w: Int, h: Int) = require(w.toLong() * h <= MAX_PIXELS) { "${w}x$h is too big" }

    private const val MAX_PIXELS = 64_000_000L

    /**
     * Lets go of most of the pictures held ready. The helper keeps this process alive all day, so
     * what a sheet needed for a few seconds mustn't stay. The newest are kept: they are the first
     * screenful the next time a sheet opens.
     */
    fun trim() = cache.trimToSize(KEEP_KB)

    private const val KEEP_KB = 9 * 1024

    private val later = Runnable { trim() }

    /** [trim]s once the pictures have gone unasked for a while. */
    private fun trimLater() {
        main.removeCallbacks(later)
        main.postDelayed(later, IDLE_MS)
    }

    private const val IDLE_MS = 90_000L

    /** Shows the sticker in [view]. Animated ones play, the way they do in WhatsApp's own picker. */
    fun into(view: ImageView, uri: String, px: Int, animated: Boolean = false) {
        val key = "$uri@$px"
        // Already playing this one (a list refresh rebinds it): restarting it would stutter.
        if (view.getTag(R.id.thumb_key) == key && view.drawable is AnimatedImageDrawable) return
        view.setTag(R.id.thumb_key, key)
        trimLater()
        val hit = cache.get(key)
        if (hit != null) {
            // The still frame goes up at once; the moving version replaces it when it's ready.
            view.setImageBitmap(hit)
            if (!animated) return
        } else {
            view.setImageDrawable(null)
        }
        val app = view.context.applicationContext
        pool.execute {
            if (hit == null) {
                val bmp = decode(app, Uri.parse(uri), px) ?: return@execute
                cache.put(key, bmp)
                main.post { if (view.getTag(R.id.thumb_key) == key) view.setImageBitmap(bmp) }
            }
            if (animated) {
                val moving = try {
                    ImageDecoder.decodeDrawable(ImageDecoder.createSource(app.contentResolver, Uri.parse(uri))) { decoder, info, _ ->
                        val longest = maxOf(info.size.width, info.size.height)
                        refuseHuge(info.size.width, info.size.height)
                        if (longest > px) {
                            decoder.setTargetSize(
                                maxOf(1, info.size.width * px / longest),
                                maxOf(1, info.size.height * px / longest),
                            )
                        }
                    }
                } catch (e: Exception) {
                    null
                } catch (e: OutOfMemoryError) {
                    null
                }
                if (moving is AnimatedImageDrawable) {
                    main.post {
                        if (view.getTag(R.id.thumb_key) == key) {
                            view.setImageDrawable(moving)
                            moving.start()
                        }
                    }
                }
            }
        }
    }

    /** Decodes [uris] ahead of time, so a list about to open has its pictures at once. */
    fun preload(ctx: Context, uris: List<String>, px: Int) {
        val app = ctx.applicationContext
        for (uri in uris) {
            val key = "$uri@$px"
            if (cache.get(key) != null) continue
            pool.execute {
                if (cache.get(key) == null) decode(app, Uri.parse(uri), px)?.let { cache.put(key, it) }
            }
        }
    }

    /** A square crop around a face, for the people strip. [box] is left, top, right, bottom as fractions. */
    fun face(view: ImageView, uri: String, box: FloatArray, px: Int) {
        val key = "face:$uri@${box.joinToString(",")}"
        view.setTag(R.id.thumb_key, key)
        cache.get(key)?.let {
            view.setImageBitmap(it)
            return
        }
        view.setImageDrawable(null)
        val app = view.context.applicationContext
        pool.execute {
            val full = decode(app, Uri.parse(uri), 512) ?: return@execute
            val cx = (box[0] + box[2]) / 2 * full.width
            val cy = (box[1] + box[3]) / 2 * full.height
            // A little wider than the detected box, so hair and chin aren't cut off.
            val half = maxOf(box[2] - box[0], box[3] - box[1]) * maxOf(full.width, full.height) * 0.65f
            val l = (cx - half).toInt().coerceIn(0, full.width - 1)
            val t = (cy - half).toInt().coerceIn(0, full.height - 1)
            val r = (cx + half).toInt().coerceIn(l + 1, full.width)
            val b = (cy + half).toInt().coerceIn(t + 1, full.height)
            val crop = Bitmap.createScaledBitmap(Bitmap.createBitmap(full, l, t, r - l, b - t), px, px, true)
            cache.put(key, crop)
            main.post { if (view.getTag(R.id.thumb_key) == key) view.setImageBitmap(crop) }
        }
    }
}
