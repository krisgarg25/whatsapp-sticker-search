package app.stickerfind.index

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldersTest {
    @Test
    fun `a folder inside another counts as the same stickers twice`() {
        val wa = "primary:Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers"
        assertTrue(Folders.overlap(wa, wa))
        assertTrue(Folders.overlap(wa, "primary:Android/media/com.whatsapp"))
        assertTrue(Folders.overlap("primary:Android/media/com.whatsapp/", wa))
        assertTrue("the whole storage", Folders.overlap("primary:", wa))
    }

    @Test
    fun `folders side by side don't`() {
        assertFalse(Folders.overlap("primary:Pictures/Stickers", "primary:Pictures/Stickers 2"))
        assertFalse(Folders.overlap("primary:Android/media/com.whatsapp/x", "primary:Android/media/com.whatsapp.w4b/x"))
        assertFalse("a memory card", Folders.overlap("1A2B-3C4D:Stickers", "primary:Stickers"))
        assertFalse(Folders.overlap("1A2B-3C4D:", "primary:Stickers"))
    }
}
