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
        sentAs = db.sentAs()
        everything = db.loadAll()
        all = chosen(everything)
        people = db.loadPeople()
    }

    /** For a sticker shown once though there are more of it: every id it stands for. */
    @Volatile
    private var stands: Map<Long, List<Long>> = emptyMap()

    /** How many files aren't shown because another copy of the same sticker is. */
    val copiesHidden: Int get() = stands.values.sumOf { it.size - 1 }

    @Volatile
    private var sentAs: Map<String, Long> = emptyMap()

    /** "Only the ones saved in WhatsApp" narrows the list, unless that would leave nothing at all. */
    private fun chosen(list: List<Sticker>): List<Sticker> {
        val (once, ids) = if (Prefs.showOnce(app)) Copies.once(list, sentAs) else list to emptyMap()
        stands = ids
        return if (Prefs.onlySaved(app) && once.any { it.saved }) once.filter { it.saved } else once
    }

    /** What the user says about a sticker goes for every copy of it, so none brings back an old tag. */
    private fun withCopies(ids: Collection<Long>) = ids.flatMap { stands[it] ?: listOf(it) }

    /** The stickers whose resized copy is known. */
    fun sentFrom(): Set<Long> = sentAs.values.toSet()

    /** WhatsApp saves what it is sent, so the resized copy [bytes] of [s] will turn up as a sticker of its own. */
    fun sent(s: Sticker, bytes: ByteArray) {
        val look = Copies.look(bytes)
        if (look == s.look || sentAs[look] == s.id) return
        db.setSentAs(look, s.id)
        sentAs = sentAs + (look to s.id)
    }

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
        withCopies(ids).forEach { db.setTags(it, clean) }
        reload()
    }

    fun addTags(ids: Collection<Long>, extra: String) {
        val add = Search.words(extra)
        if (add.isEmpty()) return
        val byId = all.associateBy { it.id }
        for (id in ids) {
            val current = Search.words(byId[id]?.tags ?: continue)
            val tags = (current + add).distinct().joinToString(" ")
            withCopies(listOf(id)).forEach { db.setTags(it, tags) }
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
