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
    /** The words it speaks and the voice, if they were typed; "" for any other sound. */
    val said: String = "",
    val voice: String = "",
    /** Words the user wants to find it by. */
    val tags: String = "",
    /** Words the phone heard in it; [NOTHING] if it listened and there were none, "" if it hasn't listened. */
    val heard: String = "",
) {
    val listened: Boolean get() = heard.isNotEmpty() || said.isNotEmpty()

    companion object {
        /** No letter or digit, so that no search finds it. */
        const val NOTHING = "-"
    }

    val pictureUri: String get() = Uri.fromFile(File(picture)).toString()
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
     * With [replacing] it takes that one's place, under the same id. Returns the sticker, or null if
     * either file couldn't be written (nothing is left behind, and an old one stays as it was).
     */
    fun add(
        ctx: Context,
        name: String,
        durationMs: Int,
        animated: Boolean,
        said: String = "",
        voice: String = "",
        replacing: Made? = null,
        writePicture: (File) -> Unit,
        writeSound: (File) -> Unit,
    ): Made? {
        init(ctx)
        val now = System.currentTimeMillis()
        val id = replacing?.id ?: Repo.db.addMade(name.trim(), durationMs, animated, now)
        val dir = folder(ctx, id)
        // New names, so that nothing goes on showing or playing the old ones from memory.
        val picture = File(dir, if (replacing == null) "sticker.webp" else "sticker-$now.webp")
        val sound = File(dir, if (replacing == null) "sound.m4a" else "sound-$now.m4a")
        return try {
            writePicture(picture)
            writeSound(sound)
            check(picture.length() > 0 && sound.length() > 0) { "empty file" }
            Repo.db.setMade(Made(id, name.trim(), picture.absolutePath, sound.absolutePath, durationMs, animated, now, said = said, voice = voice))
            if (replacing != null) {
                File(replacing.picture).delete()
                File(replacing.sound).delete()
            }
            reload(ctx)
            all.firstOrNull { it.id == id }
        } catch (e: Exception) {
            if (replacing == null) {
                Repo.db.deleteMade(id)
                dir.deleteRecursively()
            } else {
                picture.delete()
                sound.delete()
            }
            null
        }
    }

    fun rename(ctx: Context, id: Long, name: String) {
        Repo.db.renameMade(id, name.trim())
        reload(ctx)
    }

    /** Neither of these two changes what WhatsApp is given, so the pack is left alone. */
    fun tag(id: Long, tags: String) {
        Repo.db.tagMade(id, tags.trim())
        all = all.map { if (it.id == id) it.copy(tags = tags.trim()) else it }
        main.post { listeners.forEach { it() } }
    }

    /** [sound] is the file that was listened to: by now the sticker may have another. */
    fun heard(id: Long, sound: String, words: String) {
        if (all.none { it.id == id && it.sound == sound }) return
        val w = words.trim().ifEmpty { Made.NOTHING }
        Repo.db.setHeard(id, w)
        all = all.map { if (it.id == id) it.copy(heard = w) else it }
        main.post { listeners.forEach { it() } }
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
