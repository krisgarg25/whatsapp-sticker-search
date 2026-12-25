package app.stickerfind.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import android.util.LruCache
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * MobileCLIP-S0: puts pictures and short phrases in the same 512-number space, so "batman" lands
 * near pictures of Batman. That's what lets search find stickers with no words on them.
 */
object Clip {
    const val DIM = 512
    private const val SIDE = 256

    /** Sticker groups and the phrases that describe each one to the model. */
    val GROUPS: Map<String, List<String>> = linkedMapOf(
        "People" to listOf("a photo of a person", "a photo of a man's face", "a photo of a woman's face", "a selfie"),
        "Kids" to listOf("a photo of a baby", "a photo of a child"),
        "Characters" to listOf("a superhero", "a cartoon character", "an anime character", "a movie character in costume"),
        "Animals" to listOf("a photo of an animal", "a cat", "a dog", "a bird"),
        "Food" to listOf("a photo of food", "a drink", "a meal on a plate"),
        "Emoji" to listOf("an emoji", "a smiley face", "a yellow emoticon"),
        "Words" to listOf("text on a plain background", "a word written in big letters"),
        "Things" to listOf("a photo of an object", "a vehicle", "a building"),
    )

    /** Below this share of the vote a sticker is left ungrouped rather than guessed at. */
    private const val GROUP_CONFIDENCE = 0.6f

    private val visionLock = Any()
    private val textLock = Any()
    private var vision: OrtSession? = null
    private var text: OrtSession? = null
    private var tokenizer: ClipTokenizer? = null
    private var groupCentres: List<FloatArray>? = null
    private val queryCache = LruCache<String, FloatArray>(64)

    /** [bmp] should already be opaque (a sticker flattened onto white). */
    fun imageEmbedding(ctx: Context, bmp: Bitmap): FloatArray = synchronized(visionLock) {
        val session = vision ?: Models.open(ctx, "clip_vision.onnx", threads = 1).also { vision = it }
        // Shorter side to 256, then the middle 256x256, values 0..1, laid out as R plane, G plane, B plane.
        val scale = SIDE.toFloat() / min(bmp.width, bmp.height)
        val w = max(SIDE, (bmp.width * scale).roundToInt())
        val h = max(SIDE, (bmp.height * scale).roundToInt())
        val scaled = Bitmap.createScaledBitmap(bmp, w, h, true)
        val px = IntArray(SIDE * SIDE)
        scaled.getPixels(px, 0, SIDE, (w - SIDE) / 2, (h - SIDE) / 2, SIDE, SIDE)
        val plane = SIDE * SIDE
        val input = FloatArray(3 * plane)
        for (i in 0 until plane) {
            val p = px[i]
            input[i] = ((p shr 16) and 0xFF) / 255f
            input[plane + i] = ((p shr 8) and 0xFF) / 255f
            input[2 * plane + i] = (p and 0xFF) / 255f
        }
        OnnxTensor.createTensor(Models.env, FloatBuffer.wrap(input), longArrayOf(1, 3, SIDE.toLong(), SIDE.toLong())).use { t ->
            session.run(mapOf("pixel_values" to t)).use { out ->
                @Suppress("UNCHECKED_CAST")
                normalise((out[0].value as Array<FloatArray>)[0])
            }
        }
    }

    /** What a search phrase looks like to the model. Cached, since people retype the same words. */
    fun queryEmbedding(ctx: Context, query: String): FloatArray {
        val key = query.trim().lowercase()
        queryCache.get(key)?.let { return it }
        val v = phrases(ctx, listOf("a photo of $key", "a sticker of $key"))
        queryCache.put(key, v)
        return v
    }

    /** One of [GROUPS]' names, or "" when the model isn't sure. */
    fun groupOf(ctx: Context, image: FloatArray): String {
        val centres = groupCentres ?: centres(ctx).also { groupCentres = it }
        // CLIP's own temperature: similarities are sharpened by 100 before being compared.
        val logits = centres.map { 100f * dot(it, image) }
        val top = logits.max()
        val weights = logits.map { exp(it - top) }
        val best = weights.indices.maxBy { weights[it] }
        return if (weights[best] / weights.sum() >= GROUP_CONFIDENCE) GROUPS.keys.elementAt(best) else ""
    }

    /**
     * Where each group sits never changes, so it is worked out once and kept: reading a new sticker
     * then doesn't need the word model, by far the biggest thing this app can have in memory.
     */
    private fun centres(ctx: Context): List<FloatArray> {
        val file = File(ctx.noBackupFilesDir, "groups-${GROUPS.hashCode()}.bin")
        try {
            val bytes = file.readBytes()
            if (bytes.size == GROUPS.size * DIM * 4) {
                val all = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                return List(GROUPS.size) { FloatArray(DIM).also(all::get) }
            }
        } catch (e: Exception) {
            // Not worked out yet.
        }
        val made = GROUPS.values.map { phrases(ctx, it) }
        try {
            val out = ByteBuffer.allocate(GROUPS.size * DIM * 4).order(ByteOrder.LITTLE_ENDIAN)
            made.forEach { v -> v.forEach(out::putFloat) }
            file.writeBytes(out.array())
        } catch (e: Exception) {
            // Only a shortcut; worked out again next time.
        }
        return made
    }

    /** The picture model is only needed while indexing; let go of its ~45 MB afterwards. */
    fun releaseVision() = synchronized(visionLock) {
        vision?.close()
        vision = null
    }

    /** Opens the word model ahead of the first search, so typing doesn't wait for it. Not for the main thread. */
    fun warmText(ctx: Context) = synchronized(textLock) {
        openText(ctx)
        Unit
    }

    /**
     * Lets go of the word model. It takes over 100 MB, and the helper keeps this process running all
     * day, so it only stays while someone is searching.
     */
    fun releaseText() = synchronized(textLock) {
        if (text != null) Log.i("Clip", "word model let go")
        text?.close()
        text = null
        tokenizer = null
    }

    private fun openText(ctx: Context): OrtSession {
        textUsed = SystemClock.elapsedRealtime()
        text?.let { return it }
        val started = SystemClock.elapsedRealtime()
        val session = Models.open(ctx, "clip_text.onnx", threads = 4)
        text = session
        Log.i("Clip", "word model opened in ${SystemClock.elapsedRealtime() - started} ms")
        idle.schedule(::releaseIfIdle, TEXT_IDLE_MS, TimeUnit.MILLISECONDS)
        return session
    }

    private fun releaseIfIdle() {
        val left = synchronized(textLock) {
            val left = textUsed + TEXT_IDLE_MS - SystemClock.elapsedRealtime()
            if (left <= 0) releaseText()
            left
        }
        if (left > 0) idle.schedule(::releaseIfIdle, left, TimeUnit.MILLISECONDS)
    }

    private var textUsed = 0L
    private const val TEXT_IDLE_MS = 60_000L
    private val idle = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "clip-idle").apply { isDaemon = true } }

    private fun phrases(ctx: Context, phrases: List<String>): FloatArray {
        val sum = FloatArray(DIM)
        for (p in phrases) {
            val v = phrase(ctx, p)
            for (i in 0 until DIM) sum[i] += v[i]
        }
        return normalise(sum)
    }

    private fun phrase(ctx: Context, phrase: String): FloatArray = synchronized(textLock) {
        val session = openText(ctx)
        val tok = tokenizer
            ?: ClipTokenizer(Models.lines(ctx, "clip_vocab.txt"), Models.lines(ctx, "clip_merges.txt")).also { tokenizer = it }
        val ids = tok.encode(phrase)
        OnnxTensor.createTensor(Models.env, LongBuffer.wrap(ids), longArrayOf(1, ids.size.toLong())).use { t ->
            session.run(mapOf("input_ids" to t)).use { out ->
                @Suppress("UNCHECKED_CAST")
                normalise((out[0].value as Array<FloatArray>)[0])
            }
        }
    }

    fun dot(a: FloatArray, b: FloatArray): Float {
        var s = 0f
        for (i in a.indices) s += a[i] * b[i]
        return s
    }

    fun normalise(v: FloatArray): FloatArray {
        val len = sqrt(dot(v, v))
        return if (len == 0f) v else FloatArray(v.size) { v[it] / len }
    }
}
