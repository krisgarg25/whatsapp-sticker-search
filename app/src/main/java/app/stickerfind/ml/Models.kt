package app.stickerfind.ml

import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** Opens the ONNX models shipped in assets/models. */
object Models {
    val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }

    /**
     * [threads] is how many cores a single run may use. Indexing asks for few, so that working
     * through a big sticker folder doesn't heat the phone; a search asks for more, to feel instant.
     */
    fun open(ctx: Context, name: String, threads: Int): OrtSession {
        val options = OrtSession.SessionOptions()
        options.setIntraOpNumThreads(threads.coerceIn(1, Runtime.getRuntime().availableProcessors()))
        options.setInterOpNumThreads(1)
        // Threads with nothing to do sleep. By default they spin, which gains a hair of speed for a lot of battery.
        options.addConfigEntry("session.intra_op.allow_spinning", "0")
        discardUnpackedCopies(ctx)
        return try {
            env.createSession(map(ctx, name), options)
        } catch (e: Exception) {
            // Some devices are picky about models handed over as a mapped buffer; plain bytes always work.
            env.createSession(ctx.assets.open("models/$name").use { it.readBytes() }, options)
        }
    }

    fun lines(ctx: Context, name: String): List<String> =
        ctx.assets.open("models/$name").bufferedReader(Charsets.UTF_8).use { it.readLines() }

    /**
     * The model's bytes straight out of the APK, where they are stored uncompressed, so nothing
     * is copied to storage or into the Java heap. Falls back to reading it if the APK was
     * repackaged with compression.
     */
    private fun map(ctx: Context, name: String): ByteBuffer = try {
        ctx.assets.openFd("models/$name").use { fd ->
            FileInputStream(fd.fileDescriptor).channel.use { channel ->
                channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
            }
        }
    } catch (e: Exception) {
        val bytes = ctx.assets.open("models/$name").use { it.readBytes() }
        ByteBuffer.allocateDirect(bytes.size).apply {
            put(bytes)
            rewind()
        }
    }

    /** Earlier versions copied each model out of the APK first; that copy is ~100 MB of dead weight now. */
    @Synchronized
    private fun discardUnpackedCopies(ctx: Context) {
        val old = File(ctx.noBackupFilesDir, "models")
        if (old.exists()) old.deleteRecursively()
    }
}
