package app.stickerfind.data

import java.security.MessageDigest

/**
 * The same sticker, saved more than once. WhatsApp keeps a new file whenever a sticker comes with
 * other metadata (another pack, another app), and it also saves the resized copy this app sends of
 * one that breaks its rules. To the user they are one sticker.
 */
object Copies {
    private val PICTURE = setOf("VP8 ", "VP8L", "ALPH", "ANMF")

    /** A fingerprint of what the sticker looks like: of the picture in the file, not of what is written about it. */
    fun look(b: ByteArray): String {
        val sha = MessageDigest.getInstance("SHA-256")
        var any = false
        if (b.size >= 12 && tag(b, 0) == "RIFF" && tag(b, 8) == "WEBP") {
            var pos = 12
            while (pos + 8 <= b.size) {
                val length = u32(b, pos + 4)
                if (length < 0 || length > b.size - pos - 8) break
                if (tag(b, pos) in PICTURE) {
                    sha.update(b, pos, 8 + length)
                    any = true
                }
                pos += 8 + length + (length and 1)
            }
        }
        if (!any) sha.update(b)
        return sha.digest().take(12).joinToString("") { "%02x".format(it) }
    }

    /**
     * [all] with every sticker listed once. The one shown carries what the user gave to any of its
     * copies: tags, names, use, the mark of being saved. [sentAs] says which sticker a resized copy
     * was made of. The second result maps each sticker shown to all the ids it stands for.
     */
    fun once(all: List<Sticker>, sentAs: Map<String, Long>): Pair<List<Sticker>, Map<Long, List<Long>>> {
        val byId = if (sentAs.isEmpty()) emptyMap() else all.associateBy { it.id }
        val groups = LinkedHashMap<String, MutableList<Sticker>>()
        for (s in all) {
            // A sound sticker is another sticker than the same picture silent, or with another sound.
            val origin = sentAs[s.look]?.let(byId::get)?.look?.ifEmpty { null } ?: s.look
            val key = if (s.look.isEmpty()) "#${s.id}" else "$origin ${s.sound}"
            groups.getOrPut(key) { ArrayList(1) }.add(s)
        }
        if (groups.size == all.size) return all to emptyMap()
        val stands = HashMap<Long, List<Long>>()
        val out = groups.values.map { g ->
            if (g.size == 1) return@map g[0]
            // One that has been read shows best; the original goes before what was made of it.
            val best = g.maxWith(
                compareBy<Sticker> { it.indexed }.thenBy { it.look !in sentAs }.thenBy { it.saved }.thenBy { it.source == Sticker.CHATS }.thenBy { it.modified },
            )
            stands[best.id] = g.map { it.id }
            best.copy(
                tags = union(g) { it.tags },
                people = union(g) { it.people },
                personIds = g.flatMap { it.personIds }.distinct(),
                uses = g.sumOf { it.uses },
                lastUsed = g.maxOf { it.lastUsed },
                modified = g.maxOf { it.modified },
                saved = g.any { it.saved },
            )
        }
        return out to stands
    }

    private fun union(g: List<Sticker>, words: (Sticker) -> String) =
        g.flatMap { words(it).split(' ') }.filter { it.isNotEmpty() }.distinct().joinToString(" ")

    private fun tag(b: ByteArray, at: Int) = String(b, at, 4, Charsets.US_ASCII)

    private fun u32(b: ByteArray, at: Int): Int =
        (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8) or ((b[at + 2].toInt() and 0xFF) shl 16) or (b[at + 3].toInt() shl 24)
}
