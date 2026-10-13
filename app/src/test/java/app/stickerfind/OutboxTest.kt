package app.stickerfind

import app.stickerfind.Outbox.GIF
import app.stickerfind.Outbox.WA_STICKER
import org.junit.Assert.assertEquals
import org.junit.Test

class OutboxTest {
    @Test
    fun animatedGoesAsWhatsAppStickerByDefault() {
        // A GIF makes WhatsApp show a preview and "send as" question; the sticker form goes straight in.
        assertEquals(listOf(WA_STICKER, "image/webp", GIF), Outbox.formsFor(true, Prefs.AS_STICKER, "image/webp"))
    }

    @Test
    fun animatedGifChoiceStillOffersGifFirst() {
        assertEquals(listOf(GIF, WA_STICKER, "image/webp"), Outbox.formsFor(true, Prefs.AS_GIF, "image/webp"))
    }

    @Test
    fun animatedPlainChoiceOffersThePlainImageFirst() {
        assertEquals(listOf("image/webp", WA_STICKER, GIF), Outbox.formsFor(true, Prefs.AS_WEBP, "image/webp"))
    }

    @Test
    fun stillStickersAlwaysGoAsStickersFirst() {
        assertEquals(listOf(WA_STICKER, "image/webp", "image/png"), Outbox.formsFor(false, Prefs.AS_GIF, "image/webp"))
        assertEquals(listOf(WA_STICKER, "image/webp", "image/png"), Outbox.formsFor(false, Prefs.AS_STICKER, "image/webp"))
    }

    @Test
    fun stillStickersNeverBecomeGif() {
        for (how in listOf(Prefs.AS_GIF, Prefs.AS_STICKER, Prefs.AS_WEBP)) {
            assertEquals(false, Outbox.formsFor(false, how, "image/webp").contains(GIF))
        }
    }

    @Test
    fun noDuplicateForms() {
        assertEquals(listOf(WA_STICKER, "image/png"), Outbox.formsFor(false, Prefs.AS_STICKER, WA_STICKER))
    }
}
