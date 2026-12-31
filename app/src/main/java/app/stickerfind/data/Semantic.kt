package app.stickerfind.data

/** Search by what a sticker shows, using the picture model's similarity between the query and each sticker. */
object Semantic {
    // Measured with MobileCLIP-S0 on test photos: right answers scored 0.20-0.30, unrelated
    // pictures and nonsense queries topped out around 0.16-0.19.
    const val MIN_SIMILARITY = 0.195f

    /** How far behind the best match a sticker may be and still be shown. */
    const val WINDOW = 0.06f
    const val LIMIT = 40

    fun rank(all: List<Sticker>, query: FloatArray): List<Sticker> {
        val scored = ArrayList<Pair<Sticker, Float>>()
        for (s in all) {
            val e = s.embed ?: continue
            var sim = 0f
            for (i in e.indices) sim += e[i] * query[i]
            if (sim >= MIN_SIMILARITY) scored.add(s to sim)
        }
        if (scored.isEmpty()) return emptyList()
        val best = scored.maxOf { it.second }
        return scored.filter { it.second >= best - WINDOW }
            .sortedByDescending { it.second }
            .take(LIMIT)
            .map { it.first }
    }

    /** Word matches first (they're exact), then look-alikes that weren't already found. */
    fun merge(byWords: List<Sticker>, byPicture: List<Sticker>): List<Sticker> {
        if (byPicture.isEmpty()) return byWords
        val seen = byWords.mapTo(HashSet()) { it.id }
        return byWords + byPicture.filter { it.id !in seen }
    }
}

/** Decides whether a newly found face belongs to a person we already know. */
object FaceCluster {
    // SFace on test portraits: same person 0.62-0.79, different people at most 0.37.
    const val SAME_PERSON = 0.45f

    /** Index of the closest centre that is close enough, or -1. Vectors are unit length. */
    fun match(face: FloatArray, centres: List<FloatArray>): Int {
        var best = -1
        var bestSim = SAME_PERSON
        for ((i, c) in centres.withIndex()) {
            var sim = 0f
            for (k in face.indices) sim += face[k] * c[k]
            if (sim >= bestSim) {
                bestSim = sim
                best = i
            }
        }
        return best
    }

    /** The centre of a group after one more face joins it, kept at unit length. */
    fun absorb(centre: FloatArray, count: Int, face: FloatArray): FloatArray {
        val out = FloatArray(centre.size) { centre[it] * count + face[it] }
        var len = 0f
        for (v in out) len += v * v
        len = kotlin.math.sqrt(len)
        if (len > 0f) for (i in out.indices) out[i] /= len
        return out
    }
}

/** A quick filter shown as a chip in the keyboard and the app. [label] is in the user's language, [id] never changes. */
class Chip(val id: String, val label: String, val matches: (Sticker) -> Boolean)

object Chips {
    const val ALL = "all"
    const val SAVED = "saved"
    const val ANIMATED = "animated"
    const val SOUND = "sound"
    const val PACKS = "packs"
    const val ADDED = "added"
    const val TAGGED = "tagged"
    const val NO_TEXT = "notext"
    const val GROUP = "group:"

    private val EVERYTHING = setOf("all", "everything", "sticker", "stickers")
    private val OTHER_NAMES = mapOf(
        "person" to "${GROUP}People",
        "gif" to ANIMATED,
        "gifs" to ANIMATED,
        "sounds" to SOUND,
        "audio" to SOUND,
        "audios" to SOUND,
        "voice" to SOUND,
    )

    private val GROUP_ORDER = listOf("People", "Kids", "Characters", "Animals", "Food", "Emoji", "Words", "Things")

    /** What each group is called in English, which works as a way in whatever language the app speaks. */
    val ENGLISH: Map<String, String> = mapOf(
        ALL to "All",
        SAVED to "Saved",
        ANIMATED to "Animated",
        SOUND to "Sound",
        PACKS to "WhatsApp packs",
        ADDED to "Other folders",
        TAGGED to "Tagged",
        NO_TEXT to "No text",
    ) + GROUP_ORDER.associateBy { GROUP + it }

    /**
     * Lets a selected word open a whole group instead of searching for it: "all", a group's name in
     * the user's language or in English ("animals", or just "animal"), or a named person. Null means
     * it's an ordinary search.
     */
    fun forWord(word: String, chips: List<Chip>): Chip? {
        val w = Search.normalize(word)
        if (w.isEmpty()) return null
        if (w in EVERYTHING) return chips.firstOrNull { it.id == ALL }
        return chips.firstOrNull { c ->
            val names = listOfNotNull(c.label, ENGLISH[c.id]).map(Search::normalize)
            names.any { it == w || (c.id != ALL && it == w + "s") } || OTHER_NAMES[w] == c.id
        }
    }

    /**
     * Named people first (that's what people look for), then the automatic groups that have anything
     * in them. [name] turns a group's id into what it is called on screen.
     */
    fun build(all: List<Sticker>, people: List<Person>, extras: Boolean, name: (String) -> String = { ENGLISH.getValue(it) }): List<Chip> {
        val out = ArrayList<Chip>()
        fun add(id: String, matches: (Sticker) -> Boolean) = out.add(Chip(id, name(id), matches))
        add(ALL) { true }
        // Only worth a chip while it would narrow the list.
        if (all.any { it.saved } && !all.all { it.saved }) add(SAVED) { it.saved }
        for (person in people.map { it.name }.filter { it.isNotBlank() }.distinct().sorted()) {
            val words = Search.words(person).toSet()
            out.add(Chip("person:$person", person) { s -> Search.words(s.people).any { it in words } })
        }
        for (g in GROUP_ORDER) {
            // A detected face is better evidence of a person than the picture model's opinion.
            val test: (Sticker) -> Boolean =
                if (g == "People") { s -> s.group == g || s.personIds.isNotEmpty() } else { s -> s.group == g }
            if (all.any(test)) add(GROUP + g, test)
        }
        if (all.any { it.animated }) add(ANIMATED) { it.animated }
        // WhatsApp's sound stickers: they play a sound in the chat when tapped.
        if (all.any { it.hasSound }) add(SOUND) { it.hasSound }
        if (all.any { it.source == Sticker.PACKS }) add(PACKS) { it.source == Sticker.PACKS }
        if (all.any { it.source == Sticker.ADDED }) add(ADDED) { it.source == Sticker.ADDED }
        if (extras) {
            add(TAGGED) { it.tags.isNotBlank() }
            add(NO_TEXT) { it.indexed && it.text.isBlank() }
        }
        return out
    }
}
