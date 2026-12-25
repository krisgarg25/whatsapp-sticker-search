package app.stickerfind.sound

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.util.Log
import java.io.File
import java.nio.ByteOrder

/**
 * Reads the sound out of any audio or video file the phone can play, and writes finished clips as
 * AAC in an .m4a file. Uses only Android's own media codecs: nothing is bundled and nothing leaves
 * the phone.
 */
object AudioCodec {
    private const val TAG = "StickerSound"
    private const val TIMEOUT_US = 10_000L

    /** Longer sources are read up to this point: plenty to pick a few seconds from, without filling memory. */
    const val MAX_SOURCE_MS = 3 * 60_000

    class NoSound : Exception("That file has no sound in it")

    /**
     * The sound of [uri] as mono 16-bit samples, up to [maxMs] of it. Works for audio files and for
     * the sound track of videos. Throws [NoSound] if there isn't one, or what the codec threw.
     */
    fun decode(ctx: Context, uri: Uri, maxMs: Int = MAX_SOURCE_MS): Pcm = decode(maxMs) { it.setDataSource(ctx, uri, null) }

    /** The same for a sound that ships inside the app; [path] is where it is among the app's assets. */
    fun decodeAsset(ctx: Context, path: String): Pcm = ctx.assets.openFd(path).use { fd ->
        decode(MAX_SOURCE_MS) { it.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length) }
    }

    private fun decode(maxMs: Int, source: (MediaExtractor) -> Unit): Pcm {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            source(extractor)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: throw NoSound()
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var float = false
            val out = ShortBuilder()
            var maxSamples = maxMs.toLong() * rate / 1000
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var scratch = ShortArray(0)
            var floats = FloatArray(0)
            while (true) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i)!!
                        val n = extractor.readSampleData(buf, 0)
                        if (n < 0 || out.size >= maxSamples) {
                            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(i, 0, n, extractor.sampleTime.coerceAtLeast(0), 0)
                            extractor.advance()
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                when {
                    o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val f = codec.outputFormat
                        rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        float = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                        maxSamples = maxMs.toLong() * rate / 1000
                    }
                    o >= 0 -> {
                        val buf = codec.getOutputBuffer(o)!!.order(ByteOrder.nativeOrder())
                        buf.position(info.offset)
                        buf.limit(info.offset + info.size)
                        if (float) {
                            val n = info.size / 4
                            if (floats.size < n) floats = FloatArray(n)
                            buf.asFloatBuffer().get(floats, 0, n)
                            if (scratch.size < n) scratch = ShortArray(n)
                            for (k in 0 until n) scratch[k] = (floats[k].coerceIn(-1f, 1f) * 32767).toInt().toShort()
                            out.add(Pcm.mono(scratch, n, channels))
                        } else {
                            val n = info.size / 2
                            if (scratch.size < n) scratch = ShortArray(n)
                            buf.asShortBuffer().get(scratch, 0, n)
                            out.add(Pcm.mono(scratch, n, channels))
                        }
                        codec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    }
                }
            }
            val samples = out.toArray().let { if (it.size > maxSamples) it.copyOf(maxSamples.toInt()) else it }
            if (samples.isEmpty()) throw NoSound()
            return Pcm(samples, rate)
        } finally {
            try {
                codec?.stop()
            } catch (e: Exception) {
                // Already stopped or never started.
            }
            codec?.release()
            extractor.release()
        }
    }

    /** Whether [uri] has a sound track at all, without decoding it. */
    fun hasSound(ctx: Context, uri: Uri): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(ctx, uri, null)
            (0 until extractor.trackCount).any { extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
        } catch (e: Exception) {
            false
        } finally {
            extractor.release()
        }
    }

    /**
     * Writes [pcm] as AAC-LC in an MPEG-4 audio file (.m4a): what every phone and chat app can
     * play, and what WhatsApp's own "Add sound" > "File" accepts.
     */
    fun encodeAac(pcm: Pcm, out: File, bitrate: Int = 96_000) {
        val clip = if (pcm.rate in Pcm.AAC_RATES) pcm else pcm.resampled(48_000)
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, clip.rate, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val tmp = File(out.path + ".tmp")
        tmp.delete()
        val muxer = MediaMuxer(tmp.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var track = -1
        var started = false
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var fed = 0
            var inputDone = false
            while (true) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i)!!.order(ByteOrder.LITTLE_ENDIAN)
                        buf.clear()
                        val n = minOf(buf.capacity() / 2, clip.samples.size - fed)
                        val pts = fed * 1_000_000L / clip.rate
                        if (n <= 0) {
                            codec.queueInputBuffer(i, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            buf.asShortBuffer().put(clip.samples, fed, n)
                            codec.queueInputBuffer(i, 0, n * 2, pts, 0)
                            fed += n
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                when {
                    o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        track = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        started = true
                    }
                    o >= 0 -> {
                        val buf = codec.getOutputBuffer(o)!!
                        if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 && info.size > 0 && started) {
                            buf.position(info.offset)
                            buf.limit(info.offset + info.size)
                            muxer.writeSampleData(track, buf, info)
                        }
                        codec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    }
                }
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
                Log.w(TAG, "muxer stop", e)
            }
            muxer.release()
        }
        check(started && tmp.length() > 0) { "nothing was written" }
        out.delete()
        check(tmp.renameTo(out)) { "couldn't move the clip into place" }
    }

    /**
     * [pcm] as an Ogg Opus file: the sound of a sticker in a pack WhatsApp adds (see [OggOpus]).
     * At this rate ten seconds take about 60 KB, well inside WhatsApp's 256.
     */
    fun encodeOpus(pcm: Pcm, bitrate: Int = 48_000): ByteArray {
        val clip = pcm.resampled(OggOpus.RATE)
        // A whisker under WhatsApp's ten seconds, so rounding can never tip a full-length sound over.
        val length = minOf(clip.samples.size, OggOpus.RATE * 9_990 / 1000)
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, OggOpus.RATE, 1).apply {
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_OPUS)
        val packets = ArrayList<ByteArray>()
        var config: ByteArray? = null
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val info = MediaCodec.BufferInfo()
            // The encoder works in 20 ms packets. A few silent ones at the end push the last of the
            // sound out of it; the file's last timestamp then says to leave them unplayed.
            val packet = OggOpus.RATE / 50
            val total = (length / packet + 3) * packet
            var fed = 0
            var inputDone = false
            while (true) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i)!!.order(ByteOrder.LITTLE_ENDIAN)
                        buf.clear()
                        val pts = fed * 1_000_000L / OggOpus.RATE
                        if (fed >= total) {
                            codec.queueInputBuffer(i, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val chunk = ShortArray(packet)
                            val n = (length - fed).coerceIn(0, packet)
                            if (n > 0) System.arraycopy(clip.samples, fed, chunk, 0, n)
                            buf.asShortBuffer().put(chunk)
                            codec.queueInputBuffer(i, 0, packet * 2, pts, 0)
                            fed += packet
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    codec.outputFormat.getByteBuffer("csd-0")?.let { b -> config = ByteArray(b.remaining()).also { b.duplicate().get(it) } }
                } else if (o >= 0) {
                    val buf = codec.getOutputBuffer(o)!!
                    val bytes = ByteArray(info.size)
                    buf.position(info.offset)
                    buf.get(bytes)
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                        config = bytes
                    } else if (bytes.isNotEmpty()) {
                        packets.add(bytes)
                    }
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
        } finally {
            try {
                codec.stop()
            } catch (e: Exception) {
                // Never started.
            }
            codec.release()
        }
        return OggOpus.write(packets, OggOpus.preSkipOf(config), length.toLong())
    }

    /** A growing array of samples, without boxing every one. */
    private class ShortBuilder {
        private var data = ShortArray(1 shl 16)
        var size = 0
            private set

        fun add(s: ShortArray) {
            if (size + s.size > data.size) data = data.copyOf(maxOf(data.size * 2, size + s.size))
            System.arraycopy(s, 0, data, size, s.size)
            size += s.size
        }

        fun toArray(): ShortArray = data.copyOf(size)
    }
}
