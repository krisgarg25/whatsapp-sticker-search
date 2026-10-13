package app.stickerfind.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import app.stickerfind.Prefs
import java.util.concurrent.CopyOnWriteArraySet

/** The whole index, held in memory. A few thousand stickers is small enough to search by scanning. */
object Repo {
    lateinit var db: StickerDb
        private set

    /** The stickers the user has chosen to see; everything in the app works from this. */
    @Volatile
    var all: List<Sticker> = emptyList()
        private set

    /** Every sticker on record, whatever the user has chosen to see. */
    @Volatile
    var everything: List<Sticker> = emptyList()
        private set

    private lateinit var app: Context

    @Volatile
    var people: List<Person> = emptyList()
        private set

    private val listeners = CopyOnWriteArraySet<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())

    @Synchronized
    fun init(ctx: Context) {
        if (::db.isInitialized) return
        app = ctx.applicationContext
        db = StickerDb(app)
        everything = db.loadAll()
        all = chosen(everything)
        people = db.loadPeople()
    }

    /** "Only the ones saved in WhatsApp" narrows the list, unless that would leave nothing at all. */
    private fun chosen(list: List<Sticker>): List<Sticker> =
        if (Prefs.onlySaved(app) && list.any { it.saved }) list.filter { it.saved } else list

    /** The user changed which stickers they want to see. */
    fun rechoose() {
        all = chosen(everything)
        main.post { listeners.forEach { it() } }
    }

    /** Listeners are called on the main thread. */
    fun addListener(l: () -> Unit) {
        listeners.add(l)
    }

    fun removeListener(l: () -> Unit) {
        listeners.remove(l)
    }

    fun reload() {
        everything = db.loadAll()
        all = chosen(everything)
        people = db.loadPeople()
        main.post { listeners.forEach { it() } }
    }

    fun setTags(ids: Collection<Long>, tags: String) {
        val clean = Search.words(tags).distinct().joinToString(" ")
        ids.forEach { db.setTags(it, clean) }
        reload()
    }

    fun addTags(ids: Collection<Long>, extra: String) {
        val add = Search.words(extra)
        if (add.isEmpty()) return
        val byId = all.associateBy { it.id }
        for (id in ids) {
            val current = Search.words(byId[id]?.tags ?: continue)
            db.setTags(id, (current + add).distinct().joinToString(" "))
        }
        reload()
    }

    /** Giving two face groups the same name is how they get merged into one person. */
    fun namePeople(ids: Collection<Long>, name: String) {
        db.renamePeople(ids, name.trim().replace(Regex("\\s+"), " "))
        reload()
    }

    /** Doesn't notify listeners, so a grid the user is looking at doesn't reshuffle under their finger. */
    fun markUsed(id: Long) {
        val now = System.currentTimeMillis()
        db.markUsed(id, now)
        everything = everything.map { if (it.id == id) it.copy(uses = it.uses + 1, lastUsed = now) else it }
        all = chosen(everything)
    }
}
