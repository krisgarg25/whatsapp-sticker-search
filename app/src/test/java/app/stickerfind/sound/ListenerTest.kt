package app.stickerfind.sound

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ListenerTest {
    private val india = Locale("en", "IN")

    @Test
    fun `the user's languages that are on the phone, their own country first`() {
        val installed = listOf("en-US", "en-IN", "hi-IN", "de-DE", "es_MX")
        assertEquals(listOf("en-IN", "hi-IN"), Listener.choose(installed, listOf("en", "hi-Latn", "hi"), india))
        assertEquals(listOf("es_MX", "en-US"), Listener.choose(installed, listOf("es", "en"), Locale("es", "ES")))
        assertEquals(emptyList<String>(), Listener.choose(installed, listOf("ta"), india))
        assertEquals(3, Listener.choose(installed, listOf("en", "hi", "de", "es"), india).size)
    }
}
