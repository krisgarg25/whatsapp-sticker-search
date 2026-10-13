package app.stickerfind.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import java.nio.FloatBuffer

/** A face in a sticker: who-it-is as 128 numbers, and where it is as fractions of the image. */
class FoundFace(val embed: FloatArray, val box: FloatArray)

/**
 * Finds faces (ML Kit) and turns each into an identity vector (OpenCV's SFace), so stickers of the
 * same person can be grouped without anyone tagging them one by one.
 */
object Faces {
    private const val SIDE = 112
    private const val MIN_FACE_PX = 40
    private const val MAX_FACES = 3

    // Where SFace expects the eyes and mouth corners in its 112x112 input, left to right as seen in the image.
    private val TEMPLATE = arrayOf(
        PointF(38.2946f, 51.6963f), PointF(73.5318f, 51.5014f),
        PointF(41.5493f, 92.3655f), PointF(70.7299f, 92.2041f),
    )

    private var session: OrtSession? = null
    private var detector: FaceDetector? = null

    @Synchronized
    fun find(ctx: Context, bmp: Bitmap): List<FoundFace> {
        val det = detector ?: FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
                .setMinFaceSize(0.1f)
                .build(),
        ).also { detector = it }
        val found = Tasks.await(det.process(InputImage.fromBitmap(bmp, 0)))
        val out = ArrayList<FoundFace>()
        for (face in found.sortedByDescending { it.boundingBox.width() }.take(MAX_FACES)) {
            val b = face.boundingBox
            if (b.width() < MIN_FACE_PX) continue
            val eyes = listOfNotNull(
                face.getLandmark(FaceLandmark.LEFT_EYE)?.position,
                face.getLandmark(FaceLandmark.RIGHT_EYE)?.position,
            ).sortedBy { it.x }
            val mouth = listOfNotNull(
                face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position,
                face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position,
            ).sortedBy { it.x }
            if (eyes.size < 2 || mouth.size < 2) continue
            val aligned = align(bmp, eyes + mouth)
            out.add(
                FoundFace(
                    embed(ctx, aligned),
                    floatArrayOf(
                        b.left.toFloat() / bmp.width, b.top.toFloat() / bmp.height,
                        b.right.toFloat() / bmp.width, b.bottom.toFloat() / bmp.height,
                    ),
                ),
            )
        }
        return out
    }

    @Synchronized
    fun release() {
        session?.close()
        session = null
        detector?.close()
        detector = null
    }

    /** Rotates, scales and shifts the face so its eyes and mouth land on [TEMPLATE]. */
    private fun align(src: Bitmap, points: List<PointF>): Bitmap {
        val m = similarity(points, TEMPLATE.asList())
        val out = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(src, Matrix().apply { setValues(m) }, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** Least-squares rotation + uniform scale + translation taking [src] onto [dst], as a 3x3 row-major matrix. */
    internal fun similarity(src: List<PointF>, dst: List<PointF>): FloatArray {
        val n = src.size
        val sx = src.sumOf { it.x.toDouble() } / n
        val sy = src.sumOf { it.y.toDouble() } / n
        val dx = dst.sumOf { it.x.toDouble() } / n
        val dy = dst.sumOf { it.y.toDouble() } / n
        var dotSum = 0.0
        var crossSum = 0.0
        var norm = 0.0
        for (i in 0 until n) {
            val ax = src[i].x - sx
            val ay = src[i].y - sy
            val bx = dst[i].x - dx
            val by = dst[i].y - dy
            dotSum += ax * bx + ay * by
            crossSum += ax * by - ay * bx
            norm += ax * ax + ay * ay
        }
        val a = dotSum / norm
        val b = crossSum / norm
        return floatArrayOf(
            a.toFloat(), (-b).toFloat(), (dx - (a * sx - b * sy)).toFloat(),
            b.toFloat(), a.toFloat(), (dy - (b * sx + a * sy)).toFloat(),
            0f, 0f, 1f,
        )
    }

    private fun embed(ctx: Context, aligned: Bitmap): FloatArray {
        val s = session ?: Models.open(ctx, "sface.onnx", threads = 1).also { session = it }
        val px = IntArray(SIDE * SIDE)
        aligned.getPixels(px, 0, SIDE, 0, 0, SIDE, SIDE)
        val plane = SIDE * SIDE
        // SFace takes RGB planes with raw 0..255 values.
        val input = FloatArray(3 * plane)
        for (i in 0 until plane) {
            val p = px[i]
            input[i] = ((p shr 16) and 0xFF).toFloat()
            input[plane + i] = ((p shr 8) and 0xFF).toFloat()
            input[2 * plane + i] = (p and 0xFF).toFloat()
        }
        return OnnxTensor.createTensor(Models.env, FloatBuffer.wrap(input), longArrayOf(1, 3, SIDE.toLong(), SIDE.toLong())).use { t ->
            s.run(mapOf("data" to t)).use { out ->
                @Suppress("UNCHECKED_CAST")
                Clip.normalise((out[0].value as Array<FloatArray>)[0])
            }
        }
    }
}
