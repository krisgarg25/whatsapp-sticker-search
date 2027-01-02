package app.stickerfind.pack

import app.stickerfind.ml.WebpFrames
import app.stickerfind.ml.WebpWriter
import app.stickerfind.sound.OggOpus

/**
 * What WhatsApp demands of a sticker pack from another app, as published with its sample app
 * (github.com/WhatsApp/stickers, December 2026). One sticker or sound that breaks a rule gets the
 * whole pack turned down, so everything is checked here before WhatsApp is asked.
 */
object PackRules {
    const val MIN_STICKERS = 3
    const val MAX_STICKERS = 30
    const val MAX_SOUND_BYTES = 256 * 1024
    const val MAX_SOUND_MS = 10_000L
    const val MAX_ABOUT = 125
    const val MAX_TRAY_BYTES = 50 * 1024

    /** The first WhatsApp for Android that reads sounds from other apps' packs. Older ones add the pack silent. */
    const val SOUND_VERSION = "2.26.48.10"

    /**
     * The same for WhatsApp Business. Those in between don't leave the sounds out, they turn the whole
     * pack down (github.com/WhatsApp/stickers/issues/1185).
     */
    const val SOUND_VERSION_BUSINESS = "2.26.49.71"

    /** What is wrong with a sound, or null if WhatsApp will take it. */
    fun soundProblem(b: ByteArray): String? {
        if (b.isEmpty()) return "the sound is empty"
        if (b.size > MAX_SOUND_BYTES) return "the sound is ${b.size / 1024} KB, over ${MAX_SOUND_BYTES / 1024}"
        val info = OggOpus.read(b) ?: return "the sound isn't an intact Ogg Opus file"
        if (info.durationMs <= 0) return "the sound has no length"
        if (info.durationMs > MAX_SOUND_MS) return "the sound is ${info.durationMs} ms long, over $MAX_SOUND_MS"
        return null
    }

    /** What is wrong with a picture for a pack of moving ([animated]) or still stickers, or null. */
    fun pictureProblem(b: ByteArray, animated: Boolean): String? {
        val v = WebpWriter.check(b)
        if (!v.ok) return v.problems.joinToString()
        if (animated && !v.moving) return "a still picture in a pack of moving ones"
        if (!animated && WebpFrames.isAnimated(b)) return "a moving picture in a pack of still ones"
        if (!animated && b.size > WebpWriter.MAX_STILL_BYTES) return "the picture is ${b.size / 1024} KB, over ${WebpWriter.MAX_STILL_BYTES / 1024}"
        return null
    }

    /** Whether version [have] is [need] or newer; both are numbers with dots between them. */
    fun atLeast(have: String, need: String): Boolean {
        val a = have.split('.').map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val b = need.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return true
    }
}
