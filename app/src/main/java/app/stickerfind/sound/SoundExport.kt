package app.stickerfind.sound

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

/**
 * Puts a made sound sticker's pieces where WhatsApp (and anything else) can pick them: the
 * picture in the phone's photos, the sound in Downloads, the video in Movies, each in a
 * "Sticker Search" folder. Android lets an app add its own files there without asking for any
 * permission. Saving the same sticker again replaces its earlier copy instead of piling up more.
 */
object SoundExport {
    const val FOLDER = "Sticker Search"

    /** A file name made from what the user called the sticker, safe on every file system. */
    fun baseName(name: String, id: Long): String {
        val clean = name.trim()
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "")
            .replace(Regex("\\s+"), " ")
            .take(48)
            .trim('.', ' ')
        return clean.ifBlank { "Sound sticker $id" }
    }

    /** The picture, as a PNG in Pictures/Sticker Search. */
    fun savePicture(ctx: Context, base: String, png: ByteArray): Uri =
        save(ctx, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Pictures/$FOLDER", "$base.png", "image/png") { it.write(png) }

    /**
     * The sound, as an .m4a in Download/Sticker Search: where the file picker WhatsApp opens for
     * "Add sound" > "File" shows it among recent files, and where music players don't list it.
     */
    fun saveSound(ctx: Context, base: String, clip: File): Uri =
        save(ctx, MediaStore.Downloads.EXTERNAL_CONTENT_URI, "Download/$FOLDER", "$base.m4a", "audio/mp4") { out ->
            out.write(Mp4.withoutEditList(clip.readBytes()))
        }

    /** The sticker with its sound as a video, in Movies/Sticker Search, where WhatsApp's "Create sticker" lists videos. */
    fun saveVideo(ctx: Context, base: String, video: File): Uri =
        save(ctx, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Movies/$FOLDER", "$base.mp4", "video/mp4") { out ->
            video.inputStream().use { it.copyTo(out) }
        }

    private fun save(
        ctx: Context,
        collection: Uri,
        relativePath: String,
        displayName: String,
        mime: String,
        write: (java.io.OutputStream) -> Unit,
    ): Uri {
        val resolver = ctx.contentResolver
        val existing = find(ctx, collection, relativePath, displayName)
        if (existing != null) {
            val ok = try {
                resolver.openOutputStream(existing, "wt")?.use(write) != null
            } catch (e: Exception) {
                false
            }
            if (ok) return existing
            // The old copy is gone or no longer ours; make a new one.
            try {
                resolver.delete(existing, null, null)
            } catch (e: Exception) {
                // Not ours to delete; a new file gets a numbered name instead.
            }
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: error("Android wouldn't create $displayName")
        try {
            resolver.openOutputStream(uri, "w")?.use(write) ?: error("couldn't write $displayName")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
        return uri
    }

    /** An earlier copy this app saved under the same name, if it is still there. */
    private fun find(ctx: Context, collection: Uri, relativePath: String, displayName: String): Uri? = try {
        ctx.contentResolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} IN (?, ?)",
            arrayOf(displayName, relativePath, "$relativePath/"),
            null,
        )?.use { c -> if (c.moveToFirst()) Uri.withAppendedPath(collection, c.getLong(0).toString()) else null }
    } catch (e: Exception) {
        null
    }

    /** A file of ours, lent to whichever app the user shares it with. [caption] is a suggestion the user can still change there. */
    fun shareIntent(ctx: Context, file: File, mime: String, title: String, caption: String? = null): Intent {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (caption != null) send.putExtra(Intent.EXTRA_TEXT, caption)
        send.clipData = android.content.ClipData.newUri(ctx.contentResolver, title, uri)
        return Intent.createChooser(send, title)
    }

    /** Somewhere to build files that are about to be shared; cleared out as the app prunes its cache. */
    fun shareDir(ctx: Context) = File(ctx.cacheDir, "send/share").apply { mkdirs() }
}
