package app.stickerfind.data

import app.stickerfind.Outbox
import app.stickerfind.Prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SoundSearchTest {
    private var nextId = 1L

    private fun sticker(text: String = "", sound: String = "", about: String = "", animated: Boolean = false) = Sticker(
        id = nextId++, uri = "u$nextId", name = "n", modified = nextId, size = 0, text = text, alt = "",
        group = "", tags = "", uses = 0, lastUsed = 0, animated = animated, indexed = true, sound = sound, about = about,
    )

    @Test
    fun theSoundGroupAppearsOnlyWhenThereAreSoundStickers() {
        val plain = sticker("hello")
        assertNull(Chips.build(listOf(plain), emptyList(), extras = false).firstOrNull { it.id == Chips.SOUND })
        val loud = sticker("laugh", sound = "abc=", animated = true)
        val chip = Chips.build(listOf(plain, loud), emptyList(), extras = false).first { it.id == Chips.SOUND }
        assertEquals("Sound", chip.label)
        assertEquals(listOf(loud), listOf(plain, loud).filter(chip.matches))
    }

    @Test
    fun wordsForSoundOpenTheSoundGroup() {
        val chips = Chips.build(listOf(sticker(sound = "abc=")), emptyList(), extras = false)
        for (w in listOf("sound", "Sounds", "audio", "voice")) assertEquals(w, "Sound", Chips.forWord(w, chips)?.label)
    }

    @Test
    fun whatTheMakerWroteFindsTheSticker() {
        val all = listOf(sticker("", about = "Chacha aaaah...."), sticker("good night"))
        assertEquals(1, Search.query(all, "chacha").size)
        assertEquals("Chacha aaaah....", Search.query(all, "chacha").first().about)
    }

    @Test
    fun aSoundStickerAlwaysGoesAsAStickerFirstEvenWhenGifsArePreferred() {
        assertEquals(
            listOf(Outbox.WA_STICKER, "image/webp", Outbox.GIF),
            Outbox.formsFor(true, Prefs.AS_GIF, "image/webp", sound = true),
        )
        assertEquals(
            listOf(Outbox.WA_STICKER, "image/webp", Outbox.GIF),
            Outbox.formsFor(true, Prefs.AS_WEBP, "image/webp", sound = true),
        )
    }
}
