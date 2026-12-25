package app.stickerfind.data

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import app.stickerfind.pack.Packs
import java.io.File
import java.util.concurrent.CopyOnWriteArraySet

/**
 * A sound sticker made in this app: a 512 x 512 sticker and the sound that goes with it, kept in
 * the app's own storage. [picture] and [sound] are paths to those two files.
 */
data class Made(
    val id: Long,
    val name: String,
    val picture: String,
    val sound: String,
    val durationMs: Int,
    val animated: Boolean,
    val created: Long,
    val uses: Int = 0,
    val lastUsed: Long = 0,
) {
    val pictureUri: String get() = Uri.fromFile(File(picture)).toString()
    val label: String get() = name.ifBlank { "Sound sticker" }
}

/** The sound stickers made in this app, held in memory like [Repo] holds the library. */
object MadeRepo {
    @Volatile
    var all: List<Made> = emptyList()
        private set

    private const val DIR = "made"
    private val listeners = CopyOnWriteArraySet<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())
    private var loaded = false

    @Synchronized
    fun init(ctx: Context) {
        Repo.init(ctx)
        if (loaded) return
        loaded = true
        all = Repo.db.loadMade().filter { File(it.picture).exists() && File(it.sound).exists() }
    }

    fun addListener(l: () -> Unit) {
        listeners.add(l)
    }

    fun removeListener(l: () -> Unit) {
        listeners.remove(l)
    }

    private fun reload(ctx: Context) {
        all = Repo.db.loadMade().filter { File(it.picture).exists() && File(it.sound).exists() }
        Packs.refresh(ctx)
        main.post { listeners.forEach { it() } }
    }

    /** Where a made sticker's two files live. */
    fun folder(ctx: Context, id: Long) = File(File(ctx.filesDir, DIR), id.toString()).apply { mkdirs() }

    /**
     * Stores a finished sound sticker: [writePicture] and [writeSound] fill in the two files.
     * Returns the new sticker, or null if either couldn't be written (nothing is left behind).
     */
    fun add(
        ctx: Context,
        name: String,
        durationMs: Int,
        animated: Boolean,
        writePicture: (File) -> Unit,
        writeSound: (File) -> Unit,
    ): Made? {
        init(ctx)
        val id = Repo.db.addMade(name.trim(), durationMs, animated, System.currentTimeMillis())
        val dir = folder(ctx, id)
        val picture = File(dir, "sticker.webp")
        val sound = File(dir, "sound.m4a")
        return try {
            writePicture(picture)
            writeSound(sound)
            check(picture.length() > 0 && sound.length() > 0) { "empty file" }
            Repo.db.setMadeFiles(id, picture.absolutePath, sound.absolutePath)
            reload(ctx)
            all.firstOrNull { it.id == id }
        } catch (e: Exception) {
            Repo.db.deleteMade(id)
            dir.deleteRecursively()
            null
        }
    }

    fun rename(ctx: Context, id: Long, name: String) {
        Repo.db.renameMade(id, name.trim())
        reload(ctx)
    }

    fun delete(ctx: Context, m: Made) {
        Repo.db.deleteMade(m.id)
        File(File(ctx.filesDir, DIR), m.id.toString()).deleteRecursively()
        reload(ctx)
    }

    fun markUsed(id: Long) {
        Repo.db.markMadeUsed(id, System.currentTimeMillis())
        all = all.map { if (it.id == id) it.copy(uses = it.uses + 1, lastUsed = System.currentTimeMillis()) else it }
    }

    /** Room the made stickers take, for the settings screen. */
    fun bytes(ctx: Context): Long = File(ctx.filesDir, DIR).walkBottomUp().filter { it.isFile }.sumOf { it.length() }
}
