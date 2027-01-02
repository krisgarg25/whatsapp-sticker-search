package app.stickerfind.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.nio.ByteBuffer
import java.nio.ByteOrder

class FileEntry(val uri: String, val name: String, val modified: Long, val size: Long, val source: Int = Sticker.CHATS)

class Pending(val id: Long, val uri: String)

/** A face group's running average, used while indexing to place new faces. */
class Centre(val id: Long, var vector: FloatArray, var count: Int)

class StickerDb(ctx: Context) : SQLiteOpenHelper(ctx, "stickers.db", null, 8) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE stickers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                uri TEXT NOT NULL UNIQUE,
                name TEXT NOT NULL,
                modified INTEGER NOT NULL,
                size INTEGER NOT NULL,
                text TEXT NOT NULL DEFAULT '',
                alt TEXT NOT NULL DEFAULT '',
                labels TEXT NOT NULL DEFAULT '',
                tags TEXT NOT NULL DEFAULT '',
                uses INTEGER NOT NULL DEFAULT 0,
                last_used INTEGER NOT NULL DEFAULT 0,
                animated INTEGER NOT NULL DEFAULT 0,
                indexed INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        addPictureSearch(db)
        addSources(db)
        addKept(db)
        addSounds(db)
        addLooks(db)
        addSaid(db)
        addHeard(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            addPictureSearch(db)
            // Everything gets read again for the new picture and face data; tags and usage stay.
            db.execSQL("UPDATE stickers SET indexed = 0")
        }
        if (oldVersion < 3) addSources(db)
        if (oldVersion < 4) addKept(db)
        if (oldVersion < 5) addSounds(db)
        if (oldVersion < 6) addLooks(db)
        if (oldVersion < 7) addSaid(db)
        if (oldVersion < 8) addHeard(db)
    }

    /** Version 8: the words the user gave a sound made here, and the ones the phone heard in it. */
    private fun addHeard(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE made ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE made ADD COLUMN heard TEXT NOT NULL DEFAULT ''")
        // Up to here a still picture saved as an animation of one frame counted as moving. Each file is
        // looked into once more for that, which is quick; the slow reading isn't repeated.
        db.execSQL("UPDATE stickers SET meta = 0 WHERE animated = 1")
    }

    /** Version 7: what a spoken sticker made here says, and in which voice, so that either can be changed later. */
    private fun addSaid(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE made ADD COLUMN said TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE made ADD COLUMN voice TEXT NOT NULL DEFAULT ''")
    }

    /**
     * Version 5: what each sticker's own file says about it (WhatsApp writes whether it has a
     * sound, and what its maker called it, into the file), and the sound stickers made in this app.
     * [meta] is 1 once a file has been read for that; existing stickers are read again quickly,
     * without the text and picture work.
     */
    private fun addLooks(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE stickers ADD COLUMN look TEXT NOT NULL DEFAULT ''")
        // Has every file looked into once more, for its fingerprint. The slow reading isn't repeated.
        db.execSQL("UPDATE stickers SET meta = 0")
        db.execSQL("CREATE TABLE sent_as (look TEXT PRIMARY KEY, sticker_id INTEGER NOT NULL)")
    }

    /** Which sticker a resized copy was made of, by the look of the copy. */
    fun sentAs(): Map<String, Long> {
        val out = HashMap<String, Long>()
        readableDatabase.rawQuery("SELECT look, sticker_id FROM sent_as", null).use { c -> while (c.moveToNext()) out[c.getString(0)] = c.getLong(1) }
        return out
    }

    fun setSentAs(look: String, id: Long) {
        writableDatabase.insertWithOnConflict(
            "sent_as",
            null,
            ContentValues().apply {
                put("look", look)
                put("sticker_id", id)
            },
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    /** Gives [id] what was read off a copy of the same picture, if there is one. False if there isn't. */
    fun copyReading(id: Long): Boolean {
        val db = writableDatabase
        val from = db.rawQuery(
            "SELECT o.id FROM stickers s LEFT JOIN sent_as a ON a.look = s.look JOIN stickers o ON o.id != s.id AND o.indexed = 1 " +
                "AND (o.look = s.look OR o.id = a.sticker_id) WHERE s.id = ? AND s.look != '' LIMIT 1",
            arrayOf(id.toString()),
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else return false }
        db.beginTransaction()
        try {
            db.execSQL(
                "UPDATE stickers SET (text, alt, labels, grp, animated, embed, indexed) = " +
                    "(SELECT text, alt, labels, grp, animated, embed, 1 FROM stickers WHERE id = ?) WHERE id = ?",
                arrayOf<Any>(from, id),
            )
            db.delete("faces", "sticker_id = ?", arrayOf(id.toString()))
            db.execSQL(
                "INSERT INTO faces (sticker_id, person_id, l, t, r, b) SELECT ?, person_id, l, t, r, b FROM faces WHERE sticker_id = ?",
                arrayOf<Any>(id, from),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return true
    }

    private fun addSounds(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE stickers ADD COLUMN sound TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE stickers ADD COLUMN about TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE stickers ADD COLUMN meta INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            """
            CREATE TABLE made (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL DEFAULT '',
                picture TEXT NOT NULL,
                sound TEXT NOT NULL,
                duration_ms INTEGER NOT NULL,
                animated INTEGER NOT NULL DEFAULT 0,
                created INTEGER NOT NULL,
                uses INTEGER NOT NULL DEFAULT 0,
                last_used INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
    }

    /**
     * Version 4: where this app's own copy of a sticker is, for the ones WhatsApp has saved. The
     * copy takes over when the chat the sticker came from is deleted.
     */
    private fun addKept(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE stickers ADD COLUMN kept TEXT NOT NULL DEFAULT ''")
    }

    /**
     * Version 3: which folder each sticker came from, and a fingerprint of its file. WhatsApp names
     * the stickers in its own collection by the same fingerprint, which is how they are told apart.
     */
    private fun addSources(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE stickers ADD COLUMN source INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE stickers ADD COLUMN hash TEXT NOT NULL DEFAULT ''")
        db.execSQL("CREATE TABLE saved (hash TEXT PRIMARY KEY)")
    }

    /** Version 2: a picture-model vector and group per sticker, plus faces and the people they belong to. */
    private fun addPictureSearch(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE stickers ADD COLUMN grp TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE stickers ADD COLUMN embed BLOB")
        db.execSQL(
            "CREATE TABLE people (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL DEFAULT '', " +
                "centre BLOB NOT NULL, n INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE faces (id INTEGER PRIMARY KEY AUTOINCREMENT, sticker_id INTEGER NOT NULL, " +
                "person_id INTEGER NOT NULL, l REAL NOT NULL, t REAL NOT NULL, r REAL NOT NULL, b REAL NOT NULL)",
        )
        db.execSQL("CREATE INDEX faces_sticker ON faces(sticker_id)")
    }

    fun loadAll(): List<Sticker> {
        val db = readableDatabase
        val names = HashMap<Long, String>()
        db.rawQuery("SELECT id, name FROM people", null).use { c ->
            while (c.moveToNext()) names[c.getLong(0)] = c.getString(1)
        }
        val facesBySticker = HashMap<Long, MutableList<Long>>()
        db.rawQuery("SELECT sticker_id, person_id FROM faces", null).use { c ->
            while (c.moveToNext()) facesBySticker.getOrPut(c.getLong(0)) { ArrayList() }.add(c.getLong(1))
        }

        val saved = HashSet<String>()
        db.rawQuery("SELECT hash FROM saved", null).use { c -> while (c.moveToNext()) saved.add(c.getString(0)) }

        val out = ArrayList<Sticker>()
        db.rawQuery(
            "SELECT id, uri, name, modified, size, text, alt, grp, tags, uses, last_used, animated, indexed, embed, source, hash, sound, about, look " +
                "FROM stickers WHERE indexed < $UNUSABLE ORDER BY modified DESC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val persons = facesBySticker[id]?.distinct().orEmpty()
                out.add(
                    Sticker(
                        id = id,
                        uri = c.getString(1),
                        name = c.getString(2),
                        modified = c.getLong(3),
                        size = c.getLong(4),
                        text = c.getString(5),
                        alt = c.getString(6),
                        group = c.getString(7),
                        tags = c.getString(8),
                        uses = c.getInt(9),
                        lastUsed = c.getLong(10),
                        animated = c.getInt(11) != 0,
                        indexed = c.getInt(12) != 0,
                        embed = if (c.isNull(13)) null else floats(c.getBlob(13)),
                        people = persons.mapNotNull { names[it]?.takeIf(String::isNotBlank) }.distinct().joinToString(" "),
                        personIds = persons,
                        source = c.getInt(14),
                        saved = c.getString(15) in saved,
                        sound = c.getString(16),
                        about = c.getString(17),
                        look = c.getString(18),
                    ),
                )
            }
        }
        return out
    }

    /** Everyone with at least one face on file, most-seen first, each with one face to show. */
    fun loadPeople(): List<Person> {
        val out = ArrayList<Person>()
        readableDatabase.rawQuery(
            """
            SELECT p.id, p.name, COUNT(DISTINCT f.sticker_id), s.uri, f.l, f.t, f.r, f.b
            FROM people p JOIN faces f ON f.person_id = p.id JOIN stickers s ON s.id = f.sticker_id
            GROUP BY p.id ORDER BY COUNT(DISTINCT f.sticker_id) DESC, p.id
            """.trimIndent(),
            null,
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    Person(
                        id = c.getLong(0),
                        name = c.getString(1),
                        stickers = c.getInt(2),
                        faceUri = c.getString(3),
                        faceBox = floatArrayOf(c.getFloat(4), c.getFloat(5), c.getFloat(6), c.getFloat(7)),
                    ),
                )
            }
        }
        return out
    }

    /**
     * Brings the table in line with the folder listings. Only rows from [sources] are removed for
     * being absent, so a folder that couldn't be read this time keeps what it had. Returns true if
     * anything changed.
     */
    fun syncFiles(files: List<FileEntry>, sources: Set<Int>): Boolean {
        val db = writableDatabase
        val existing = HashMap<String, Triple<Long, Long, Long>>()
        val sourceOf = HashMap<String, Int>()
        val keptOf = HashMap<String, String>()
        db.rawQuery("SELECT uri, id, modified, size, source, kept FROM stickers", null).use { c ->
            while (c.moveToNext()) {
                existing[c.getString(0)] = Triple(c.getLong(1), c.getLong(2), c.getLong(3))
                sourceOf[c.getString(0)] = c.getInt(4)
                keptOf[c.getString(0)] = c.getString(5)
            }
        }
        var changed = false
        db.beginTransaction()
        try {
            val seen = HashSet<String>(files.size * 2)
            for (f in files) {
                seen.add(f.uri)
                val old = existing[f.uri]
                if (old == null) {
                    db.insert(
                        "stickers",
                        null,
                        ContentValues().apply {
                            put("uri", f.uri)
                            put("name", f.name)
                            put("modified", f.modified)
                            put("size", f.size)
                            put("source", f.source)
                        },
                    )
                    changed = true
                } else if (old.second != f.modified || old.third != f.size) {
                    db.update(
                        "stickers",
                        ContentValues().apply {
                            put("modified", f.modified)
                            put("size", f.size)
                            put("indexed", 0)
                            put("hash", "")
                            put("look", "")
                            put("meta", 0)
                            // The copy was of the old file.
                            put("kept", "")
                        },
                        "id = ?",
                        arrayOf(old.first.toString()),
                    )
                    changed = true
                }
            }
            for ((uri, row) in existing) {
                if (uri !in seen && sourceOf[uri] in sources) {
                    val kept = keptOf[uri].orEmpty()
                    if (kept.isNotEmpty()) {
                        // Its file went with a deleted chat, but WhatsApp has it saved: carry on from our copy.
                        db.update(
                            "stickers",
                            ContentValues().apply {
                                put("uri", kept)
                                put("source", Sticker.KEPT)
                            },
                            "id = ?",
                            arrayOf(row.first.toString()),
                        )
                    } else {
                        db.delete("stickers", "id = ?", arrayOf(row.first.toString()))
                        db.delete("faces", "sticker_id = ?", arrayOf(row.first.toString()))
                    }
                    changed = true
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return changed
    }

    /** Drops every sticker that came from [source]. Returns true if there were any. */
    fun deleteSource(source: Int): Boolean {
        val db = writableDatabase
        db.execSQL("DELETE FROM faces WHERE sticker_id IN (SELECT id FROM stickers WHERE source = $source)")
        return db.delete("stickers", "source = ?", arrayOf(source.toString())) > 0
    }

    /** A file that turned out not to be a picture we can show: kept on record so it isn't tried again, but never listed. */
    fun setUnusable(id: Long) {
        writableDatabase.update("stickers", ContentValues().apply { put("indexed", UNUSABLE) }, "id = ?", arrayOf(id.toString()))
    }

    fun setHash(id: Long, hash: String) {
        writableDatabase.update("stickers", ContentValues().apply { put("hash", hash) }, "id = ?", arrayOf(id.toString()))
    }

    /** Stickers already read whose file hasn't been fingerprinted yet. */
    fun missingHashes(): List<Pending> {
        val out = ArrayList<Pending>()
        readableDatabase.rawQuery("SELECT id, uri FROM stickers WHERE hash = '' AND indexed = 1", null)
            .use { c -> while (c.moveToNext()) out.add(Pending(c.getLong(0), c.getString(1))) }
        return out
    }

    /** Replaces the list of fingerprints WhatsApp has in its own collection. Returns true if it changed. */
    fun setSaved(hashes: Set<String>): Boolean {
        val db = writableDatabase
        val before = HashSet<String>()
        db.rawQuery("SELECT hash FROM saved", null).use { c -> while (c.moveToNext()) before.add(c.getString(0)) }
        if (before == hashes) return false
        db.beginTransaction()
        try {
            db.delete("saved", null, null)
            for (h in hashes) db.insert("saved", null, ContentValues().apply { put("hash", h) })
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return true
    }

    /** Stickers whose file hasn't yet been read for what WhatsApp wrote into it. */
    fun missingMeta(): List<Pending> {
        val out = ArrayList<Pending>()
        readableDatabase.rawQuery("SELECT id, uri FROM stickers WHERE meta = 0 AND indexed < $UNUSABLE ORDER BY modified DESC", null)
            .use { c -> while (c.moveToNext()) out.add(Pending(c.getLong(0), c.getString(1))) }
        return out
    }

    /** [hash] and [look] are filled in too when given, since the file has just been read anyway. */
    fun setMeta(id: Long, sound: String, about: String, hash: String?, look: String?, moves: Boolean?) {
        writableDatabase.update(
            "stickers",
            ContentValues().apply {
                put("sound", sound)
                put("about", about)
                put("meta", 1)
                if (hash != null) put("hash", hash)
                if (look != null) put("look", look)
                if (moves != null) put("animated", if (moves) 1 else 0)
            },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    // ---- sound stickers made in this app ----

    fun loadMade(): List<Made> {
        val out = ArrayList<Made>()
        readableDatabase.rawQuery(
            "SELECT id, name, picture, sound, duration_ms, animated, created, uses, last_used, said, voice, tags, heard FROM made ORDER BY created DESC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    Made(
                        id = c.getLong(0),
                        name = c.getString(1),
                        picture = c.getString(2),
                        sound = c.getString(3),
                        durationMs = c.getInt(4),
                        animated = c.getInt(5) != 0,
                        created = c.getLong(6),
                        uses = c.getInt(7),
                        lastUsed = c.getLong(8),
                        said = c.getString(9),
                        voice = c.getString(10),
                        tags = c.getString(11),
                        heard = c.getString(12),
                    ),
                )
            }
        }
        return out
    }

    /** Files are put in place afterwards, under the id this returns. */
    fun addMade(name: String, durationMs: Int, animated: Boolean, now: Long): Long = writableDatabase.insert(
        "made",
        null,
        ContentValues().apply {
            put("name", name)
            put("picture", "")
            put("sound", "")
            put("duration_ms", durationMs)
            put("animated", if (animated) 1 else 0)
            put("created", now)
        },
    )

    /** Everything about a made sticker that making it, or changing it, decides. */
    fun setMade(m: Made) {
        writableDatabase.update(
            "made",
            ContentValues().apply {
                put("name", m.name)
                put("picture", m.picture)
                put("sound", m.sound)
                put("duration_ms", m.durationMs)
                put("animated", if (m.animated) 1 else 0)
                put("said", m.said)
                put("voice", m.voice)
                // The sound may be another one now. What the user said about it stays.
                put("heard", "")
            },
            "id = ?",
            arrayOf(m.id.toString()),
        )
    }

    fun renameMade(id: Long, name: String) {
        writableDatabase.update("made", ContentValues().apply { put("name", name) }, "id = ?", arrayOf(id.toString()))
    }

    fun tagMade(id: Long, tags: String) {
        writableDatabase.update("made", ContentValues().apply { put("tags", tags) }, "id = ?", arrayOf(id.toString()))
    }

    fun setHeard(id: Long, words: String) {
        writableDatabase.update("made", ContentValues().apply { put("heard", words) }, "id = ?", arrayOf(id.toString()))
    }

    fun deleteMade(id: Long) {
        writableDatabase.delete("made", "id = ?", arrayOf(id.toString()))
    }

    fun markMadeUsed(id: Long, now: Long) {
        writableDatabase.execSQL("UPDATE made SET uses = uses + 1, last_used = ? WHERE id = ?", arrayOf<Any>(now, id))
    }

    // ---- copies of the stickers WhatsApp has saved ----

    /** Chat stickers WhatsApp has saved that this app hasn't taken its own copy of yet. */
    fun toKeep(): List<Pending> {
        val out = ArrayList<Pending>()
        readableDatabase.rawQuery(
            "SELECT id, uri FROM stickers WHERE source = ${Sticker.CHATS} AND kept = '' AND hash != '' " +
                "AND hash IN (SELECT hash FROM saved)",
            null,
        ).use { c -> while (c.moveToNext()) out.add(Pending(c.getLong(0), c.getString(1))) }
        return out
    }

    fun setKept(id: Long, uri: String) {
        writableDatabase.update("stickers", ContentValues().apply { put("kept", uri) }, "id = ?", arrayOf(id.toString()))
    }

    /** Every copy on record, so files nothing points at any more can be cleared away. */
    fun keptUris(): Set<String> {
        val out = HashSet<String>()
        readableDatabase.rawQuery("SELECT kept FROM stickers WHERE kept != ''", null)
            .use { c -> while (c.moveToNext()) out.add(c.getString(0)) }
        return out
    }

    /**
     * A sticker living on from its copy that has turned up in a folder again. The folder's one
     * takes over, with the tags and use count the copy had. Returns true if there were any.
     */
    fun foldKeptIntoLive(): Boolean {
        val db = writableDatabase
        val pairs = ArrayList<Pair<Long, Long>>()
        db.rawQuery(
            "SELECT k.id, MIN(l.id) FROM stickers k JOIN stickers l ON l.hash = k.hash AND l.source != ${Sticker.KEPT} " +
                "WHERE k.source = ${Sticker.KEPT} AND k.hash != '' GROUP BY k.id",
            null,
        ).use { c -> while (c.moveToNext()) pairs.add(c.getLong(0) to c.getLong(1)) }
        for ((kept, live) in pairs) {
            db.execSQL(
                "UPDATE stickers SET " +
                    "tags = TRIM(tags || ' ' || (SELECT tags FROM stickers WHERE id = ?1)), " +
                    "uses = uses + (SELECT uses FROM stickers WHERE id = ?1), " +
                    "last_used = MAX(last_used, (SELECT last_used FROM stickers WHERE id = ?1)) " +
                    "WHERE id = ?2",
                arrayOf<Any>(kept, live),
            )
            delete(kept)
        }
        return pairs.isNotEmpty()
    }

    /** Stickers living on from a copy that WhatsApp no longer has saved. Returns true if any were dropped. */
    fun dropKeptNotSaved(): Boolean {
        val gone = ArrayList<Long>()
        readableDatabase.rawQuery(
            "SELECT id FROM stickers WHERE source = ${Sticker.KEPT} AND hash NOT IN (SELECT hash FROM saved)",
            null,
        ).use { c -> while (c.moveToNext()) gone.add(c.getLong(0)) }
        gone.forEach(::delete)
        return gone.isNotEmpty()
    }

    private fun delete(id: Long) {
        writableDatabase.delete("stickers", "id = ?", arrayOf(id.toString()))
        writableDatabase.delete("faces", "sticker_id = ?", arrayOf(id.toString()))
    }

    fun pending(): List<Pending> {
        val out = ArrayList<Pending>()
        readableDatabase.rawQuery("SELECT id, uri FROM stickers WHERE indexed = 0 ORDER BY modified DESC", null)
            .use { c -> while (c.moveToNext()) out.add(Pending(c.getLong(0), c.getString(1))) }
        return out
    }

    fun setIndexed(id: Long, text: String, alt: String, group: String, animated: Boolean, embed: FloatArray?) {
        writableDatabase.update(
            "stickers",
            ContentValues().apply {
                put("text", text)
                put("alt", alt)
                put("grp", group)
                put("animated", if (animated) 1 else 0)
                if (embed != null) put("embed", bytes(embed)) else putNull("embed")
                put("indexed", 1)
            },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun setTags(id: Long, tags: String) {
        writableDatabase.update(
            "stickers",
            ContentValues().apply { put("tags", tags) },
            "id = ?",
            arrayOf(id.toString()),
        )
    }

    fun markUsed(id: Long, now: Long) {
        writableDatabase.execSQL(
            "UPDATE stickers SET uses = uses + 1, last_used = ? WHERE id = ?",
            arrayOf<Any>(now, id),
        )
    }

    // ---- faces and people ----

    fun centres(): MutableList<Centre> {
        val out = ArrayList<Centre>()
        readableDatabase.rawQuery("SELECT id, centre, n FROM people", null).use { c ->
            while (c.moveToNext()) out.add(Centre(c.getLong(0), floats(c.getBlob(1)), c.getInt(2)))
        }
        return out
    }

    fun clearFaces(stickerId: Long) {
        writableDatabase.delete("faces", "sticker_id = ?", arrayOf(stickerId.toString()))
    }

    fun addPerson(centre: FloatArray): Long = writableDatabase.insert(
        "people",
        null,
        ContentValues().apply {
            put("centre", bytes(centre))
            put("n", 1)
        },
    )

    fun updateCentre(c: Centre) {
        writableDatabase.update(
            "people",
            ContentValues().apply {
                put("centre", bytes(c.vector))
                put("n", c.count)
            },
            "id = ?",
            arrayOf(c.id.toString()),
        )
    }

    fun addFace(stickerId: Long, personId: Long, box: FloatArray) {
        writableDatabase.insert(
            "faces",
            null,
            ContentValues().apply {
                put("sticker_id", stickerId)
                put("person_id", personId)
                put("l", box[0])
                put("t", box[1])
                put("r", box[2])
                put("b", box[3])
            },
        )
    }

    /** Unnamed people whose stickers have all gone. Named ones are kept in case the face turns up again. */
    fun dropEmptyPeople() {
        writableDatabase.execSQL(
            "DELETE FROM people WHERE name = '' AND id NOT IN (SELECT DISTINCT person_id FROM faces)",
        )
    }

    fun renamePeople(ids: Collection<Long>, name: String) {
        val db = writableDatabase
        for (id in ids) {
            db.update("people", ContentValues().apply { put("name", name) }, "id = ?", arrayOf(id.toString()))
        }
    }

    private fun bytes(v: FloatArray): ByteArray {
        val buf = ByteBuffer.allocate(v.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        buf.asFloatBuffer().put(v)
        return buf.array()
    }

    private fun floats(b: ByteArray): FloatArray {
        val out = FloatArray(b.size / 4)
        ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(out)
        return out
    }

    private companion object {
        const val UNUSABLE = 2
    }
}
