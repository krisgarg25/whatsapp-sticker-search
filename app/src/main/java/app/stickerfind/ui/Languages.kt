package app.stickerfind.ui

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import android.os.SystemClock
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.LocaleManagerCompat
import androidx.core.os.LocaleListCompat
import app.stickerfind.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

/**
 * The languages the app is written in (res/values-*), and choosing one here rather than in Android's
 * settings. Without a choice the app follows the phone. Android keeps the choice; before Android 13,
 * AppCompat does.
 */
object Languages {
    /** Hindi in Latin letters, the way it is typed in chats. */
    const val HINGLISH = "hi-Latn"

    /** The same list as in res/xml/locales_config.xml, which is where Android's own language page gets it. */
    val ALL = listOf("en", "hi", HINGLISH, "bn", "mr", "ta", "ur", "ar", "id", "es", "pt", "tr", "fr", "de", "it", "ru")

    /** What was chosen here, or null while the app follows the phone. */
    fun current(): String? {
        val chosen = AppCompatDelegate.getApplicationLocales()[0] ?: return null
        return ALL.firstOrNull { matches(it, chosen) }
    }

    private fun matches(tag: String, locale: Locale) = key(Locale.forLanguageTag(tag)) == key(locale)

    private fun key(l: Locale) = l.language + if (l.language == "hi" && l.script == "Latn") "-Latn" else ""

    /** The name of the language [ctx]'s texts are in: the one chosen, or the nearest to the phone's own. */
    fun spokenBy(ctx: Context): String = nameOf(ctx.getString(R.string.language_tag))

    /** Each language by its own name, so it can be found by whoever reads no other. */
    fun nameOf(tag: String): String {
        if (tag == HINGLISH) return "Hinglish"
        val l = Locale.forLanguageTag(tag)
        return l.getDisplayLanguage(l).replaceFirstChar { it.titlecase(l) }
    }

    fun ask(activity: Activity) {
        val tags = listOf<String?>(null) + ALL
        val names = tags.map { if (it == null) activity.getString(R.string.set_language_phone) else nameOf(it) }
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.set_language)
            .setSingleChoiceItems(names.toTypedArray(), tags.indexOf(current())) { d, i ->
                d.dismiss()
                val tag = tags[i]
                synchronized(this) { texts = null }
                // The screens on show are drawn again by themselves.
                AppCompatDelegate.setApplicationLocales(if (tag == null) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /**
     * The app's texts in the language chosen here, for the parts that don't get it from Android: the
     * keyboard, the helper, and work in the background. (Screens do, by themselves.) For texts only,
     * not for views.
     */
    @Synchronized
    fun speaking(ctx: Context): Context {
        val now = SystemClock.elapsedRealtime()
        texts?.let { if (now - textsAt < FRESH_MS) return it }
        val app = ctx.applicationContext
        val chosen = try {
            LocaleManagerCompat.getApplicationLocales(app)
        } catch (e: Exception) {
            LocaleListCompat.getEmptyLocaleList()
        }
        val tags = chosen.toLanguageTags()
        // Whatever else changes, night or font size, still reaches a context that only sets the language.
        val made = texts?.takeIf { tags == textsTags && tags.isNotEmpty() }
            ?: if (chosen.isEmpty) app else app.createConfigurationContext(Configuration().apply { setLocales(chosen.unwrap() as LocaleList) })
        texts = made
        textsTags = tags
        textsAt = now
        return made
    }

    private var texts: Context? = null
    private var textsTags = ""
    private var textsAt = 0L
    private const val FRESH_MS = 2_000L
}
