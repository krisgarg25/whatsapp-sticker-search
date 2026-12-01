package app.stickerfind.sound

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import app.stickerfind.ml.WebpFrames
import java.io.File
import java.nio.ByteBuffer

/**
 * A short MP4 of a sound sticker: the picture (moving, if it does) on a plain square, with its sound.
 *
 * It does two jobs. Any chat app plays it with the sound, so it can be shared anywhere. And
 * WhatsApp's own "Create sticker" turns a video into a sticker and keeps the video's sound
 * ("Original sound"), which is the way to get an animated sticker with its sound into WhatsApp.
 */
object VideoMaker {
    private const val TAG = "StickerSound"
    private const val SIDE = 512
    private const val STILL_FPS = 10
    private const val MAX_MS = 10_000
    private const val MIN_MS = 1_000
    private const val TIMEOUT_US = 10_000L

    /** One picture and how long it stays up. */
    private class Shot(val pixels: IntArray, val durationMs: Int)

    fun make(picture: ByteArray, sound: File, durationMs: Int, out: File, background: Int = Color.WHITE) {
        val shots = shots(picture, background)
        val loopMs = shots.sumOf { it.durationMs }
        // Long enough for the whole sound and at least one full round of the animation.
        val totalMs = maxOf(durationMs, if (shots.size > 1) loopMs else 0, MIN_MS).coerceAtMost(MAX_MS)
        val fps = if (shots.size > 1) 30 else STILL_FPS

        val extractor = MediaExtractor()
        extractor.setDataSource(sound.path)
        val audioTrack = (0 until extractor.trackCount).first {
            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        }
        extractor.selectTrack(audioTrack)
        val audioFormat = extractor.getTrackFormat(audioTrack)

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, SIDE, SIDE).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, 2_500_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val tmp = File(out.path + ".tmp")
        tmp.delete()
        val muxer = MediaMuxer(tmp.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var started = false
        var videoTrack = -1
        var muxAudio = -1
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val info = MediaCodec.BufferInfo()
            val frameUs = 1_000_000L / fps
            val frames = (totalMs.toLong() * fps / 1000).toInt().coerceAtLeast(1)
            var fed = 0
            var inputDone = false
            // Which picture is up at a given moment of the looping animation.
            fun shotAt(ms: Long): Shot {
                if (shots.size == 1) return shots[0]
                var t = ms % loopMs
                for (s in shots) {
                    if (t < s.durationMs) return s
                    t -= s.durationMs
                }
                return shots.last()
            }
            val yuv = Yuv(SIDE)
            while (true) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (i >= 0) {
                        val pts = fed * frameUs
                        if (fed >= frames) {
                            codec.queueInputBuffer(i, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val image = codec.getInputImage(i) ?: error("the video encoder gave no picture buffer")
                            yuv.fill(image, shotAt(pts / 1000).pixels)
                            codec.queueInputBuffer(i, 0, SIDE * SIDE * 3 / 2, pts, 0)
                            fed++
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                when {
                    o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        videoTrack = muxer.addTrack(codec.outputFormat)
                        muxAudio = muxer.addTrack(audioFormat)
                        muxer.start()
                        started = true
                    }
                    o >= 0 -> {
                        val buf = codec.getOutputBuffer(o)!!
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && info.size > 0 && started) {
                            buf.position(info.offset)
                            buf.limit(info.offset + info.size)
                            muxer.writeSampleData(videoTrack, buf, info)
                        }
                        codec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    }
                }
            }
            check(started) { "the video encoder produced nothing" }
            // The sound goes in as it is: it is already AAC, so it is copied rather than encoded again.
            val buf = ByteBuffer.allocate(256 * 1024)
            val audioInfo = MediaCodec.BufferInfo()
            while (true) {
                val n = extractor.readSampleData(buf, 0)
                if (n < 0) break
                audioInfo.set(0, n, extractor.sampleTime, if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                muxer.writeSampleData(muxAudio, buf, audioInfo)
                extractor.advance()
            }
        } finally {
            try {
                codec.stop()
            } catch (e: Exception) {
                // Never started.
            }
            codec.release()
            try {
                if (started) muxer.stop()
            } catch (e: Exception) {
                Log.w(TAG, "video muxer stop", e)
            }
            muxer.release()
            extractor.release()
        }
        check(tmp.length() > 0) { "nothing was written" }
        out.delete()
        check(tmp.renameTo(out)) { "couldn't move the video into place" }
    }

    /** The sticker's pictures, laid on [background], as pixels ready to convert. */
    private fun shots(picture: ByteArray, background: Int): List<Shot> {
        val canvasBmp = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBmp)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        fun flatten(bmp: Bitmap): IntArray {
            canvas.drawColor(background)
            val scale = minOf(SIDE.toFloat() / bmp.width, SIDE.toFloat() / bmp.height)
            val w = bmp.width * scale
            val h = bmp.height * scale
            canvas.drawBitmap(bmp, null, android.graphics.RectF((SIDE - w) / 2, (SIDE - h) / 2, (SIDE + w) / 2, (SIDE + h) / 2), paint)
            return IntArray(SIDE * SIDE).also { canvasBmp.getPixels(it, 0, SIDE, 0, 0, SIDE, SIDE) }
        }
        val out = ArrayList<Shot>()
        if (WebpFrames.isAnimated(picture)) {
            WebpFrames.all(picture, SIDE, 150)?.forEach { out.add(Shot(flatten(it.bitmap), it.durationMs.coerceAtLeast(20))) }
        }
        if (out.isEmpty()) {
            val bmp = BitmapFactory.decodeByteArray(picture, 0, picture.size) ?: error("can't read the sticker")
            out.add(Shot(flatten(bmp), 1000))
        }
        canvasBmp.recycle()
        return out
    }

    /** Writes ARGB pixels into a YUV 4:2:0 picture of any layout the encoder chose (BT.601, video range). */
    private class Yuv(val side: Int) {
        fun fill(image: android.media.Image, argb: IntArray) {
            val y = image.planes[0]
            val u = image.planes[1]
            val v = image.planes[2]
            val yBuf = y.buffer
            val uBuf = u.buffer
            val vBuf = v.buffer
            for (row in 0 until side) {
                var yAt = row * y.rowStride
                for (col in 0 until side) {
                    val p = argb[row * side + col]
                    val r = (p shr 16) and 0xFF
                    val g = (p shr 8) and 0xFF
                    val b = p and 0xFF
                    yBuf.put(yAt, (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).toByte())
                    yAt += y.pixelStride
                }
            }
            for (row in 0 until side / 2) {
                var uAt = row * u.rowStride
                var vAt = row * v.rowStride
                for (col in 0 until side / 2) {
                    // The average of the four pixels this colour sample covers.
                    var r = 0
                    var g = 0
                    var b = 0
                    for (dy in 0..1) for (dx in 0..1) {
                        val p = argb[(row * 2 + dy) * side + col * 2 + dx]
                        r += (p shr 16) and 0xFF
                        g += (p shr 8) and 0xFF
                        b += p and 0xFF
                    }
                    r /= 4
                    g /= 4
                    b /= 4
                    uBuf.put(uAt, (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).toByte())
                    vBuf.put(vAt, (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).toByte())
                    uAt += u.pixelStride
                    vAt += v.pixelStride
                }
            }
        }
    }
}
