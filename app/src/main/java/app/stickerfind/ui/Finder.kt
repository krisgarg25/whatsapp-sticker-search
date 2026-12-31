package app.stickerfind.ui

import android.content.Context
import android.content.res.Resources
import android.os.SystemClock
import android.util.Log
import android.view.inputmethod.InputMethodManager
import app.stickerfind.data.Lexicon
import app.stickerfind.data.Search
import app.stickerfind.data.Semantic
import app.stickerfind.data.Sticker
import java.util.Locale

/**
 * A search, the same everywhere in the app: by the words on a sticker, by the same thing said in
 * another of the user's languages, and by what the picture shows.
 */
object Finder {
    @Volatile
    private var lexicon: Lexicon? = null

    /** Not for the main thread the first time; until it is done, searches go by the words alone. */
    @Synchronized
    fun load(ctx: Context): Lexicon? = lexicon ?: try {
        Lexicon(ctx.assets.open("words/lexicon.txt").bufferedReader(Charsets.UTF_8).use { it.readLines() }).also { lexicon = it }
    } catch (e: Exception) {
        Log.w("Finder", "no word list", e)
        null
    }

    fun meaning(ctx: Context, query: String): Lexicon.Meaning? = lexicon?.look(query, tongues(ctx))

    /** [query] as the picture model understands it. Not for the main thread. */
    fun english(ctx: Context, query: String): String = load(ctx)?.look(query, tongues(ctx))?.english ?: query

    fun find(ctx: Context, pool: List<Sticker>, query: String, picture: FloatArray?, limit: Int = 300): List<Sticker> {
        var found = Search.query(pool, query, limit)
        if (query.isBlank()) return found
        for (other in meaning(ctx, query)?.others.orEmpty()) found = Semantic.merge(found, Search.exactly(pool, other))
        return if (picture != null) Semantic.merge(found, Semantic.rank(pool, picture)) else found
    }

    // ---- which languages someone searches in ----

    private var known: List<String> = emptyList()
    private var knownAt = 0L

    /**
     * The app's language, the phone's, and those of the keyboards that are switched on: someone with
     * an English phone who types Spanish has a Spanish keyboard. In and around India, Hindi typed in
     * Latin letters as well.
     */
    @Synchronized
    fun tongues(ctx: Context): List<String> {
        val now = SystemClock.elapsedRealtime()
        if (known.isNotEmpty() && now - knownAt < FRESH_MS) return known
        val locales = ArrayList<Locale>()
        fun add(list: android.os.LocaleList) = (0 until list.size()).forEach { locales.add(list[it]) }
        add(Languages.speaking(ctx).resources.configuration.locales)
        add(Resources.getSystem().configuration.locales)
        try {
            val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            for (ime in imm.enabledInputMethodList) {
                for (type in imm.getEnabledInputMethodSubtypeList(ime, true)) {
                    type.languageTag.ifEmpty { null }?.let { locales.add(Locale.forLanguageTag(it)) }
                }
            }
        } catch (e: Exception) {
            // The phone's own languages will do.
        }
        known = of(locales)
        knownAt = now
        return known
    }

    internal fun of(locales: List<Locale>): List<String> {
        val out = LinkedHashSet<String>()
        for (l in locales) {
            // Older Androids still say "in" for Indonesian.
            val language = if (l.language == "in") "id" else l.language
            out.add(if (language == "hi" && l.script == "Latn") Languages.HINGLISH else language)
        }
        if (locales.any { it.country in SOUTH_ASIA || it.language in INDIAN }) out.add(Languages.HINGLISH)
        return out.toList()
    }

    /** Whether the desi packs belong near the top for this user. */
    fun isDesi(ctx: Context) = Languages.HINGLISH in tongues(ctx)

    private const val FRESH_MS = 60_000L
    private val SOUTH_ASIA = setOf("IN", "PK", "BD", "NP")
    private val INDIAN = setOf("hi", "mr", "bn", "ta", "ur", "gu", "pa", "te", "kn", "ml", "ne", "or", "as")
}
