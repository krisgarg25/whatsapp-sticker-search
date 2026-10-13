package app.stickerfind.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import java.nio.FloatBuffer
import java.nio.LongBuffer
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
        val session = vision ?: Models.open(ctx, "clip_vision.onnx", threads = 2).also { vision = it }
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
        val centres = groupCentres ?: GROUPS.values.map { phrases(ctx, it) }.also { groupCentres = it }
        // CLIP's own temperature: similarities are sharpened by 100 before being compared.
        val logits = centres.map { 100f * dot(it, image) }
        val top = logits.max()
        val weights = logits.map { exp(it - top) }
        val best = weights.indices.maxBy { weights[it] }
        return if (weights[best] / weights.sum() >= GROUP_CONFIDENCE) GROUPS.keys.elementAt(best) else ""
    }

    /** The picture model is only needed while indexing; let go of its ~45 MB afterwards. */
    fun releaseVision() = synchronized(visionLock) {
        vision?.close()
        vision = null
    }

    private fun phrases(ctx: Context, phrases: List<String>): FloatArray {
        val sum = FloatArray(DIM)
        for (p in phrases) {
            val v = phrase(ctx, p)
            for (i in 0 until DIM) sum[i] += v[i]
        }
        return normalise(sum)
    }

    private fun phrase(ctx: Context, phrase: String): FloatArray = synchronized(textLock) {
        val session = text ?: Models.open(ctx, "clip_text.onnx", threads = 4).also { text = it }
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
