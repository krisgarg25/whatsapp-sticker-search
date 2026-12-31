package app.stickerfind.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtSession
import android.app.Activity
import android.os.Bundle
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import app.stickerfind.Thumbs
import app.stickerfind.data.Repo
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.Canvas
import java.nio.FloatBuffer
import java.nio.LongBuffer

/**
 * Times the models under different settings, and says how far their answers move, on real stickers. Debug builds only:
 *   am start -n app.stickerfind.dev/app.stickerfind.ml.Bench --es model clip_vision.onnx
 */
class Bench : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val name = intent.getStringExtra("model") ?: "clip_vision.onnx"
        Thread {
            try {
                run(name)
            } catch (e: Throwable) {
                Log.e(TAG, "failed", e)
            }
            Log.i(TAG, "done")
        }.start()
    }

    private fun run(name: String) {
        val bytes = assets.open("models/$name").use { it.readBytes() }
        Repo.init(this)
        val stickers = Repo.all.shuffled(kotlin.random.Random(7)).take(12)
        val inputs: List<Any> = when (name) {
            "clip_text.onnx" -> listOf(LongArray(77) { if (it < 6) 320L + it else 49407L })
            else -> stickers.mapNotNull { s -> Thumbs.decode(this, Uri.parse(s.uri), 640)?.let { planes(it, if (name == "sface.onnx") 112 else 256, name != "sface.onnx") } }
        }
        var plain: List<FloatArray>? = null
        for (round in 1..2) for ((label, tune) in settings(if (name == "clip_text.onnx") 4 else 1)) {
            val heap = Debug.getNativeHeapAllocatedSize()
            val options = OrtSession.SessionOptions().apply {
                setInterOpNumThreads(1)
                addConfigEntry("session.intra_op.allow_spinning", "0")
                tune(this)
            }
            val t0 = SystemClock.elapsedRealtime()
            Models.env.createSession(bytes, options).use { session ->
                val opened = SystemClock.elapsedRealtime() - t0
                once(session, inputs[0])
                val cpu = android.os.Process.getElapsedCpuTime()
                val t1 = SystemClock.elapsedRealtimeNanos()
                val out = inputs.map { once(session, it) }
                val each = (SystemClock.elapsedRealtimeNanos() - t1) / 1e6 / inputs.size
                val cpuEach = (android.os.Process.getElapsedCpuTime() - cpu).toDouble() / inputs.size
                if (plain == null) plain = out
                val same = out.zip(plain!!).minOf { (a, c) -> Clip.dot(Clip.normalise(a), Clip.normalise(c)) }
                Log.i(TAG, "%s round %d %-22s opens %4d ms, runs %6.1f ms, processor %6.1f ms, heap %3d MB, like the plain one %.5f".format(
                    name, round, label, opened, each, cpuEach, (Debug.getNativeHeapAllocatedSize() - heap) shr 20, same))
            }
        }
    }

    private fun settings(threads: Int): List<Pair<String, OrtSession.SessionOptions.() -> Unit>> = listOf(
        "as it is" to { setIntraOpNumThreads(threads) },
        "weights unpacked" to { setIntraOpNumThreads(threads); addConfigEntry("session.disable_quant_qdq", "1") },
        "xnnpack" to { setIntraOpNumThreads(1); addXnnpack(mapOf("intra_op_num_threads" to "$threads")) },
        "xnnpack + unpacked" to { setIntraOpNumThreads(1); addConfigEntry("session.disable_quant_qdq", "1"); addXnnpack(mapOf("intra_op_num_threads" to "$threads")) },
    )

    private fun once(s: OrtSession, x: Any): FloatArray {
        val t = when (x) {
            is LongArray -> OnnxTensor.createTensor(Models.env, LongBuffer.wrap(x), longArrayOf(1, x.size.toLong()))
            is FloatArray -> {
                val side = kotlin.math.sqrt(x.size / 3.0).toLong()
                OnnxTensor.createTensor(Models.env, FloatBuffer.wrap(x), longArrayOf(1, 3, side, side))
            }
            else -> error("?")
        }
        return t.use { s.run(mapOf(s.inputNames.first() to it)).use { o -> (o[0].value as Array<*>)[0] as FloatArray } }
    }

    private fun planes(src: Bitmap, side: Int, unit: Boolean): FloatArray {
        val bmp = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply { drawColor(-1); drawBitmap(src, null, android.graphics.Rect(0, 0, side, side), android.graphics.Paint(2)) }
        val px = IntArray(side * side).also { bmp.getPixels(it, 0, side, 0, 0, side, side) }
        val k = if (unit) 1 / 255f else 1f
        return FloatArray(3 * px.size) { i -> ((px[i % px.size] shr (16 - 8 * (i / px.size))) and 255) * k }
    }

    private companion object { const val TAG = "Bench" }
}
