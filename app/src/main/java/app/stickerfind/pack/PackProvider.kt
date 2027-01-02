package app.stickerfind.pack

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import app.stickerfind.Prefs

/**
 * Where WhatsApp reads this app's sticker packs from, in the form its sample app lays down
 * (github.com/WhatsApp/stickers): the names of the paths and columns below are WhatsApp's.
 *
 * Only an app holding WhatsApp's own permission can ask, it can only read, and it can only have
 * files that belong to a pack. Nothing else in the app is reachable from here.
 */
class PackProvider : ContentProvider() {

    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val ctx = requireNotNull(context)
        val path = uri.pathSegments
        PackLog.add("$callingPackage asks for ${path.joinToString("/")}${if (STICKERS in path) " " + projection?.joinToString(",") else ""}")
        return when {
            path == listOf(METADATA) -> packs(Packs.all(ctx))
            path.size == 2 && path[0] == METADATA -> packs(listOfNotNull(Packs.find(ctx, path[1])))
            path.size == 2 && path[0] == STICKERS -> stickers(Packs.find(ctx, path[1]))
            else -> throw IllegalArgumentException("Unknown URI: $uri")
        }.apply { setNotificationUri(ctx.contentResolver, uri) }
    }

    private fun packs(list: List<Pack>): MatrixCursor {
        val store = "https://play.google.com/store/apps/details?id=app.stickerfind"
        val out = MatrixCursor(
            arrayOf(
                "sticker_pack_identifier", "sticker_pack_name", "sticker_pack_publisher", "sticker_pack_icon",
                "android_play_store_link", "ios_app_download_link", "sticker_pack_publisher_email",
                "sticker_pack_publisher_website", "sticker_pack_privacy_policy_website",
                "sticker_pack_license_agreement_website", "image_data_version",
                "whatsapp_will_not_cache_stickers", "animated_sticker_pack",
            ),
        )
        for (p in list) {
            out.addRow(
                arrayOf<Any?>(
                    p.id, p.name, "Sticker Search", Pack.TRAY, store, "", "", SITE, "${SITE}privacy/", "",
                    if (quiet(p.id)) p.version + Pack.QUIET else p.version, 0, if (p.animated) 1 else 0,
                ),
            )
        }
        return out
    }

    private fun stickers(pack: Pack?): MatrixCursor {
        val out = MatrixCursor(arrayOf("sticker_file_name", "sticker_emoji", "sticker_accessibility_text", "sticker_sound_file_name"))
        val quiet = pack != null && quiet(pack.id)
        for (s in pack?.stickers.orEmpty()) {
            out.addRow(arrayOf<Any?>(s.picture, s.emojis.take(3).joinToString(","), s.about.take(PackRules.MAX_ABOUT), if (quiet) null else s.sound))
        }
        return out
    }

    /** Whether the WhatsApp that is asking is to have pack [id] without its sounds, because it can't take them. */
    private fun quiet(id: String) = callingPackage?.let { Prefs.packQuiet(requireNotNull(context), it, id) } == true

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        val ctx = requireNotNull(context)
        val path = uri.pathSegments
        if (path.size != 3 || path[0] != ASSET || mode != "r") return null
        val (_, id, file) = path
        val pack = Packs.find(ctx, id)
        // The name has to be one the pack lists, so a path can't be made to lead anywhere else.
        if (pack == null || !pack.holds(file)) {
            PackLog.add("$file: not in $id")
            return null
        }
        return try {
            val own = when {
                OwnPacks.isOwn(id) -> OwnPacks.file(ctx, id, file)
                id == Packs.MINE && file != Pack.TRAY -> Packs.mineFile(ctx, file)
                else -> null
            }
            if (own != null) {
                AssetFileDescriptor(ParcelFileDescriptor.open(own, ParcelFileDescriptor.MODE_READ_ONLY), 0, AssetFileDescriptor.UNKNOWN_LENGTH)
            } else {
                ctx.assets.openFd(Packs.assetPath(id, file))
            }.also { if (callingPackage != ctx.packageName) PackLog.add("took $file") }
        } catch (e: Exception) {
            Log.w("StickerPack", "couldn't hand over $file", e)
            PackLog.add("$file: $e")
            null
        }
    }

    override fun getType(uri: Uri): String {
        val file = uri.lastPathSegment.orEmpty()
        val authority = authority(requireNotNull(context))
        return when (uri.pathSegments.firstOrNull()) {
            METADATA -> "vnd.android.cursor.${if (uri.pathSegments.size == 1) "dir" else "item"}/vnd.$authority.$METADATA"
            STICKERS -> "vnd.android.cursor.dir/vnd.$authority.$STICKERS"
            ASSET -> when (file.substringAfterLast('.')) {
                "opus" -> "audio/ogg"
                "png" -> "image/png"
                else -> "image/webp"
            }
            else -> throw IllegalArgumentException("Unknown URI: $uri")
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()

    companion object {
        private const val METADATA = "metadata"
        private const val STICKERS = "stickers"
        private const val ASSET = "stickers_asset"
        private const val SITE = "https://stickersearch.krisgarg.in/"

        /** WhatsApp insists that this begins with the app's own package name. */
        fun authority(ctx: Context) = "${ctx.packageName}.packs"
    }
}
