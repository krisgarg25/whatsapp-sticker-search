package app.stickerfind

import app.stickerfind.data.Lexicon
import app.stickerfind.ui.Languages
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Whether nothing is missing in a language is checked by tools/l10n.py; this checks that what the texts promise is true. */
class TranslationsTest {
    private val res = File("src/main/res")
    private val lexicon = Lexicon(File("src/main/assets/words/lexicon.txt").readLines())

    private fun folder(tag: String) = when (tag) {
        "en" -> "values"
        "id" -> "values-in"
        Languages.HINGLISH -> "values-b+hi+Latn"
        else -> "values-$tag"
    }

    private fun text(tag: String, name: String) =
        Regex("<string name=\"$name\">(.*?)</string>").find(File(res, "${folder(tag)}/strings_settings.xml").readText())!!.groupValues[1].replace("\\'", "'")

    @Test
    fun `the searches shown as examples work in every language`() {
        for (tag in Languages.ALL - "en") {
            fun english(name: String): String {
                val typed = text(tag, name)
                val m = lexicon.look(typed, listOf(tag))
                assertNotNull("$tag: nothing known about “$typed”", m)
                return m!!.english
            }
            val cat = english("demo_cat").split(' ').toSet()
            assertEquals("$tag: ${text(tag, "demo_cat")}", setOf("cat", "crying"), cat)
            assertEquals(tag, "good morning", english("demo_morning"))
            assertEquals(tag, "good night", english("demo_night"))
            assertEquals(tag, "happy birthday", english("demo_birthday_word"))
            assertTrue(tag, english("demo_monday").startsWith("monday"))
        }
    }

    @Test
    fun `Android is told about the same languages as the app offers`() {
        val config = Regex("android:name=\"(.*?)\"").findAll(File(res, "xml/locales_config.xml").readText()).map { it.groupValues[1] }.toList()
        assertEquals(Languages.ALL, config)
        for (tag in Languages.ALL) {
            assertTrue(tag, "<string name=\"language_tag\">$tag</string>" in File(res, "${folder(tag)}/strings.xml").readText())
        }
        assertEquals("one column each", Languages.ALL.toSet(), lexicon.languages.toSet())
    }
}
