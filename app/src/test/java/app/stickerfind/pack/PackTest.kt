package app.stickerfind.pack

import app.stickerfind.ml.WebpFrames
import app.stickerfind.ml.WebpWriter
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PackTest {
    private val assets = File("src/main/assets/packs")

    private fun shipped(id: String) = Pack.fromJson(File(assets, "$id/pack.json").readText())!!

    @Test
    fun `the packs that ship keep to WhatsApp's rules`() {
        for (id in Packs.SHIPPED) {
            val p = shipped(id)
            assertEquals(id, p.id)
            assertTrue(p.stickers.size in PackRules.MIN_STICKERS..PackRules.MAX_STICKERS)
            assertFalse(p.animated)
            assertEquals("no file twice", p.stickers.size, p.stickers.map { it.picture }.toSet().size)
            for (s in p.stickers) {
                assertNull("${s.picture} in $id", PackRules.pictureProblem(File(assets, "$id/${s.picture}").readBytes(), animated = false))
                assertNull("${s.sound} in $id", PackRules.soundProblem(File("src/main/assets", Packs.assetPath(id, s.sound!!)).readBytes()))
                assertTrue(s.emojis.size in 1..3)
                assertTrue(s.about.isNotBlank() && s.about.length <= PackRules.MAX_ABOUT)
                assertTrue(s.name.isNotBlank())
            }
        }
        assertTrue(File(assets, Pack.TRAY).length() in 1..PackRules.MAX_TRAY_BYTES.toLong())
    }

    @Test
    fun `people are shown packs in the languages they read`() {
        assertEquals(listOf("funny-es", "everyday", "funny-en"), Packs.shownTo(listOf("es", "en"), newYear = false))
        assertEquals(listOf("new-year", "desi-memes", "office-memes", "yaari-memes", "everyday", "funny-en"), Packs.shownTo(listOf("en", "hi-Latn"), newYear = true))
        assertEquals("funny-hi", Packs.shownTo(listOf("hi", "en", "hi-Latn"), newYear = false).first())
        assertEquals(listOf("funny-en", "everyday"), Packs.shownTo(listOf("en"), newYear = false))
        // A language there are no memes in yet.
        assertEquals(listOf("everyday", "funny-en"), Packs.shownTo(listOf("ja"), newYear = false))
        assertTrue(Packs.shownTo(Packs.FUNNY_LANGUAGES, newYear = true).all { it in Packs.SHIPPED })
    }

    @Test
    fun `a pack survives being written and read`() {
        val p = Pack(
            "my-sounds", "My \"sounds\"", "abc", true,
            listOf(
                PackSticker("1-a.webp", "1-a.opus", "Chalo \\ चलो", "line\nbreak", listOf("🔊", "🎵"), 1234),
                PackSticker("2-b.webp", null, "", "", listOf("🔊")),
            ),
        )
        assertEquals(p, Pack.fromJson(p.toJson()))
        assertNull(Pack.fromJson("nonsense"))
        assertNull(Pack.fromJson("{}"))
    }

    @Test
    fun `only a pack's own files are handed out`() {
        val p = shipped(Packs.EVERYDAY)
        assertTrue(p.holds("lol.webp"))
        assertTrue(p.holds("lol.opus"))
        assertTrue(p.holds(Pack.TRAY))
        for (f in listOf("pack.json", "../new-year/2027-fireworks.webp", "..", "", "lol", "/data/data/app.stickerfind/databases/stickers.db")) assertFalse(f, p.holds(f))
    }

    @Test
    fun `versions are compared as numbers`() {
        val need = PackRules.SOUND_VERSION
        for (v in listOf("2.26.48.10", "2.26.49.97", "2.26.48.11", "2.27.1.1", "3.0", "2.26.48.10-beta")) assertTrue(v, PackRules.atLeast(v, need))
        // WhatsApp Business turned every pack with a sound down until this one.
        assertFalse(PackRules.atLeast("2.26.48.77", PackRules.SOUND_VERSION_BUSINESS))
        assertTrue(PackRules.atLeast("2.26.49.71", PackRules.SOUND_VERSION_BUSINESS))
        for (v in listOf("2.26.48.9", "2.26.46.82", "2.25.99.99", "2.26.48", "", "2.9.50")) assertFalse(v, PackRules.atLeast(v, need))
    }

    @Test
    fun `a still sticker made to move passes as a moving one and only then`() {
        val still = File(assets, "everyday/lol.webp").readBytes()
        assertNotNull(PackRules.pictureProblem(still, animated = true))
        val data = WebpWriter.frameData(still)!!
        val moving = WebpWriter.assemble(512, 512, listOf(WebpWriter.Frame(data, 900), WebpWriter.Frame(data, 900)), null)
        assertNull(PackRules.pictureProblem(moving, animated = true))
        assertNotNull(PackRules.pictureProblem(moving, animated = false))
    }

    /** What kept a user's sticker out of WhatsApp in 0.9: many stickers are an "animation" of a single frame. */
    @Test
    fun `a still picture saved as an animation of one frame goes into either kind of pack`() {
        val exif = "what its maker wrote".toByteArray()
        val one = WebpWriter.assemble(512, 512, listOf(WebpWriter.Frame(WebpWriter.frameData(File(assets, "desi-memes/uth-jaa.webp").readBytes())!!, 100)), exif)
        assertTrue(WebpFrames.isAnimated(one))
        assertFalse(WebpFrames.moves(one))
        assertNotNull("as it is, neither", PackRules.pictureProblem(one, animated = true))
        assertNotNull("as it is, neither", PackRules.pictureProblem(one, animated = false))
        val still = WebpFrames.asStill(one)!!
        assertNull(PackRules.pictureProblem(still, animated = false))
        val moving = Packs.moving(one, 3_500)
        assertNull(PackRules.pictureProblem(moving, animated = true))
        assertEquals(3_500, WebpFrames.info(moving)!!.durationMs)
        for (b in listOf(still, moving)) assertEquals(String(exif), String(WebpWriter.chunk(b, "EXIF")!!))
        // One that really moves is left alone.
        assertNull(WebpFrames.asStill(moving))
        assertTrue(Packs.moving(moving, 1_000) === moving)
    }

    @Test
    fun `sounds outside the rules are turned away`() {
        assertNotNull(PackRules.soundProblem(ByteArray(0)))
        assertNotNull(PackRules.soundProblem(ByteArray(300 * 1024)))
        assertNotNull(PackRules.soundProblem("not a sound".toByteArray()))
        assertNotEquals(null, PackRules.soundProblem(File(assets, "everyday/lol.opus").readBytes().copyOf(4000)))
    }
}
