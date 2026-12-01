package app.stickerfind.data

import app.stickerfind.ml.WebpFrames
import app.stickerfind.ml.WebpWriter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StickerMetaTest {
    private val animated = javaClass.getResourceAsStream("/animated.webp")!!.readBytes()

    /** Byte for byte the EXIF block of a real WhatsApp sound sticker (WhatsApp 2.26.46, November 2026). */
    private val soundStickerExif = hex(
        "4d4d002a000000080001574100070000004100" + "00001a00000000",
    ) + "{\"sound-sha256\":\"AD9T6KQz\\/p4vC6qNAHsMlSV8AStuE1L3\\/4e4vlzqv74=\"}".toByteArray()

    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    @Test
    fun aWhatsAppSoundStickerIsRecognisedByItsSoundFingerprint() {
        val json = StickerMeta.jsonIn(soundStickerExif)
        assertNotNull(json)
        val meta = StickerMeta.fromJson(json!!)!!
        assertTrue(meta.hasSound)
        // JSON escapes "/" as "\/"; the fingerprint is the plain base-64 text.
        assertEquals("AD9T6KQz/p4vC6qNAHsMlSV8AStuE1L3/4e4vlzqv74=", meta.soundSha)
    }

    @Test
    fun anOrdinaryStickerHasNoSound() {
        val meta = StickerMeta.fromJson(
            "{\"accessibility-text\":\"Chacha aaaah....\",\"is-from-sticker-maker\":1,\"sticker-maker-source-type\":4}",
        )!!
        assertFalse(meta.hasSound)
        assertEquals("Chacha aaaah....", meta.about)
        assertTrue(meta.fromMaker)
    }

    @Test
    fun whatTheMakerWroteAndThePackNameAreSearchableButPlaceholdersAreNot() {
        val named = StickerMeta.fromJson("{\"sticker-pack-name\":\"GIF PAAJI\",\"accessibility-text\":\"It's done bro\"}")!!
        assertEquals("It's done bro\nGIF PAAJI", named.searchText)
        val generic = StickerMeta.fromJson("{\"sticker-pack-name\":\"My stickers [W8MC5D]\",\"sticker-pack-publisher\":\"WhatsApp Sticker Maker\"}")!!
        assertEquals("", generic.searchText)
    }

    @Test
    fun emojisNumbersAndUnicodeEscapesAreRead() {
        val meta = StickerMeta.fromJson("{\"emojis\":[\"\\ud83d\\ude02\",\"\"],\"is-from-sticker-maker\":0,\"accessibility-text\":\"line one\\nline two\"}")!!
        assertEquals(listOf("😂"), meta.emojis)
        assertFalse(meta.fromMaker)
        assertEquals("line one\nline two", meta.about)
    }

    @Test
    fun brokenJsonIsNoMetadataRatherThanACrash() {
        assertNull(StickerMeta.fromJson("{\"sound-sha256\":"))
        assertNull(StickerMeta.fromJson("not json"))
        assertNull(StickerMeta.read(ByteArray(40)))
    }

    @Test
    fun theBlockWrittenForAMadeStickerHasWhatsAppsOwnLayout() {
        val json = "{\"sound-sha256\":\"AD9T6KQz\\/p4vC6qNAHsMlSV8AStuE1L3\\/4e4vlzqv74=\"}"
        assertArrayEquals(soundStickerExif, StickerMeta.exifFor(json))
    }

    @Test
    fun aMadeStickersLabelReadsBack() {
        val exif = StickerMeta.exifFor(StickerMeta.jsonFor("Chai \"time\"", "Sticker Search sounds", "Sticker Search"))
        val meta = StickerMeta.fromJson(StickerMeta.jsonIn(exif)!!)!!
        assertEquals("Chai \"time\"", meta.about)
        assertEquals("Sticker Search sounds", meta.packName)
        assertFalse(meta.hasSound)
    }

    @Test
    fun replacingTheLabelOfAnAnimationLeavesEveryFrameAlone() {
        val exif = StickerMeta.exifFor(StickerMeta.jsonFor("dance", "p", "q"))
        val labelled = WebpWriter.replaceExif(animated, exif)
        assertEquals("dance", StickerMeta.read(labelled)!!.about)
        val before = WebpFrames.parse(animated)!!
        val after = WebpFrames.parse(labelled)!!
        assertEquals(before.frames.size, after.frames.size)
        for ((a, b) in before.frames.zip(after.frames)) {
            assertArrayEquals(
                animated.copyOfRange(a.dataStart, a.dataStart + a.dataLength),
                labelled.copyOfRange(b.dataStart, b.dataStart + b.dataLength),
            )
        }
        assertTrue(WebpWriter.check(labelled).ok)

        // Replacing it again swaps the label rather than adding a second one.
        val relabelled = WebpWriter.replaceExif(labelled, StickerMeta.exifFor(StickerMeta.jsonFor("jump", "p", "q")))
        assertEquals("jump", StickerMeta.read(relabelled)!!.about)
        assertEquals(1, String(relabelled, Charsets.ISO_8859_1).windowed(4).count { it == "EXIF" })
        // The RIFF header's length is kept right, or players reject the file.
        val riff = (relabelled[4].toInt() and 0xFF) or ((relabelled[5].toInt() and 0xFF) shl 8) or
            ((relabelled[6].toInt() and 0xFF) shl 16) or ((relabelled[7].toInt() and 0xFF) shl 24)
        assertEquals(relabelled.size - 8, riff)

        // And taking it out leaves a sticker with no label.
        assertNull(StickerMeta.read(WebpWriter.replaceExif(labelled, null)))
    }

    @Test
    fun littleEndianBlocksFromOtherAppsAreReadToo() {
        val body = "{\"sticker-pack-name\":\"Fun\"}".toByteArray()
        val tiff = byteArrayOf(
            'I'.code.toByte(), 'I'.code.toByte(), 0x2A, 0, 8, 0, 0, 0,
            1, 0,
            0x41, 0x57, 7, 0, body.size.toByte(), 0, 0, 0, 26, 0, 0, 0,
            0, 0, 0, 0,
        ) + body
        assertEquals("Fun", StickerMeta.fromJson(StickerMeta.jsonIn(tiff)!!)!!.packName)
    }
}
