package app.stickerfind.pack

import android.content.Context
import android.content.Intent
import android.net.Uri

/** The WhatsApp apps on this phone, and what each can do with a sticker pack of ours. */
object WhatsApp {
    const val PERSONAL = "com.whatsapp"
    const val BUSINESS = "com.whatsapp.w4b"

    /** WhatsApp and WhatsApp Business, whichever of them are installed. */
    fun installed(ctx: Context): List<String> = listOf(PERSONAL, BUSINESS).filter { version(ctx, it) != null }

    fun version(ctx: Context, pkg: String): String? = try {
        ctx.packageManager.getPackageInfo(pkg, 0).versionName.orEmpty()
    } catch (e: Exception) {
        null
    }

    /** Whether [pkg] is new enough to read sounds from a pack; an older one adds the stickers silent or not at all. */
    fun takesSounds(ctx: Context, pkg: String) =
        PackRules.atLeast(version(ctx, pkg).orEmpty(), if (pkg == BUSINESS) PackRules.SOUND_VERSION_BUSINESS else PackRules.SOUND_VERSION)

    /**
     * Whether the user has added pack [id] to [pkg]. WhatsApp answers this itself, and only about an
     * app's own packs. Asks another app, so not for the main thread.
     */
    fun has(ctx: Context, pkg: String, id: String): Boolean = try {
        val ask = Uri.parse("content://$pkg.provider.sticker_whitelist_check/is_whitelisted").buildUpon()
            .appendQueryParameter("authority", PackProvider.authority(ctx))
            .appendQueryParameter("identifier", id)
            .build()
        ctx.contentResolver.query(ask, null, null, null, null)?.use { c ->
            c.moveToFirst() && c.getInt(c.getColumnIndexOrThrow("result")) == 1
        } == true
    } catch (e: Exception) {
        false
    }

    /** Opens WhatsApp's own "add these stickers?" question for [pack]. */
    fun addIntent(ctx: Context, pkg: String, pack: Pack): Intent = Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK")
        .setPackage(pkg)
        .putExtra("sticker_pack_id", pack.id)
        .putExtra("sticker_pack_authority", PackProvider.authority(ctx))
        .putExtra("sticker_pack_name", pack.name)

    fun open(ctx: Context): Intent? = installed(ctx).firstNotNullOfOrNull { ctx.packageManager.getLaunchIntentForPackage(it) }
}
