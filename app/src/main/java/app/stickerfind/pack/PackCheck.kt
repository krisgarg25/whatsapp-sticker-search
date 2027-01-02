package app.stickerfind.pack

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri

/**
 * Reads a pack the way WhatsApp is about to, through the same door, and holds every file against
 * WhatsApp's rules. Whatever is wrong is then known here, by name, instead of coming back as "failed".
 */
object PackCheck {
    /** Everything wrong with [pack], or an empty list. Reads every file: not for the main thread. */
    fun problems(ctx: Context, pack: Pack, quiet: Boolean): List<String> {
        val out = ArrayList<String>()
        if (pack.stickers.size !in PackRules.MIN_STICKERS..PackRules.MAX_STICKERS) out.add("${pack.stickers.size} stickers")
        fun check(file: String, problem: (ByteArray) -> String?) {
            val bytes = try {
                read(ctx, pack.id, file)
            } catch (e: Exception) {
                null
            }
            (if (bytes == null) "can't be read" else problem(bytes))?.let { out.add("$file: $it") }
        }
        check(Pack.TRAY, ::trayProblem)
        for (s in pack.stickers) {
            check(s.picture) { PackRules.pictureProblem(it, pack.animated) }
            if (s.sound != null && !quiet) check(s.sound, PackRules::soundProblem)
            if (s.emojis.isEmpty()) out.add("${s.picture}: no emoji")
        }
        return out
    }

    private fun trayProblem(b: ByteArray): String? {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(b, 0, b.size, size)
        return when {
            b.size > PackRules.MAX_TRAY_BYTES -> "the tray picture is ${b.size / 1024} KB"
            size.outWidth !in 24..512 || size.outHeight !in 24..512 -> "the tray picture is ${size.outWidth} x ${size.outHeight}"
            else -> null
        }
    }

    private fun read(ctx: Context, id: String, file: String): ByteArray? {
        val uri = Uri.Builder().scheme("content").authority(PackProvider.authority(ctx)).appendPath("stickers_asset").appendPath(id).appendPath(file).build()
        return ctx.contentResolver.openAssetFileDescriptor(uri, "r")?.use { fd -> fd.createInputStream().use { it.readBytes() } }
    }
}
