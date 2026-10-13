package app.stickerfind

import android.content.Context
import android.net.Uri

object Prefs {
    private const val FILE = "prefs"
    private const val KEY_TREE = "tree_uri"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun treeUri(ctx: Context): Uri? = prefs(ctx).getString(KEY_TREE, null)?.let(Uri::parse)

    fun setTreeUri(ctx: Context, uri: Uri) {
        prefs(ctx).edit().putString(KEY_TREE, uri.toString()).apply()
    }

    /** The user chose to copy and paste rather than turn on the keyboard and helper; stop asking on the main screen. */
    fun setupSkipped(ctx: Context) = prefs(ctx).getBoolean("setup_skipped", false)

    fun setSetupSkipped(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("setup_skipped", on).apply()

    /** The user has been told what the helper's accessibility service does and agreed to it; asked once, before the first trip to its switch. */
    fun helperAgreed(ctx: Context) = prefs(ctx).getBoolean("helper_agreed", false)

    fun setHelperAgreed(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("helper_agreed", on).apply()

    /** The "How to send a sticker" card has been opened or closed, so it needn't be offered again. */
    fun guideSeen(ctx: Context) = prefs(ctx).getBoolean("guide_seen", false)

    fun setGuideSeen(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("guide_seen", on).apply()

    /** The user closed the card offering WhatsApp's packs and saved stickers; Settings still has both. */
    fun moreSkipped(ctx: Context) = prefs(ctx).getBoolean("more_skipped", false)

    fun setMoreSkipped(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("more_skipped", on).apply()

    /** The folder of stickers from WhatsApp's own sticker shop, if the user has added it. */
    fun packsUri(ctx: Context): Uri? = prefs(ctx).getString("packs_uri", null)?.let(Uri::parse)

    fun setPacksUri(ctx: Context, uri: Uri?) = prefs(ctx).edit().putString("packs_uri", uri?.toString()).apply()

    /**
     * WhatsApp's backup of its own sticker collection. The files are locked, but their names say
     * which stickers WhatsApp has kept.
     */
    fun savedUri(ctx: Context): Uri? = prefs(ctx).getString("saved_uri", null)?.let(Uri::parse)

    fun setSavedUri(ctx: Context, uri: Uri?) = prefs(ctx).edit().putString("saved_uri", uri?.toString()).apply()

    /** Show only the stickers WhatsApp has kept in its own collection. */
    fun onlySaved(ctx: Context) = prefs(ctx).getBoolean("only_saved", false)

    fun setOnlySaved(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("only_saved", on).apply()

    const val OPEN_TYPING = "type"
    const val OPEN_BROWSING = "browse"

    /** Whether the sheet opens with the keyboard up, ready to search, or tall, for looking through. */
    fun sheetOpens(ctx: Context): String = prefs(ctx).getString("sheet_opens", OPEN_TYPING) ?: OPEN_TYPING

    fun setSheetOpens(ctx: Context, how: String) = prefs(ctx).edit().putString("sheet_opens", how).apply()

    /** After a sticker is sent, switch straight back to the user's normal keyboard. */
    fun returnAfterSend(ctx: Context) = prefs(ctx).getBoolean("return_after_send", true)

    fun setReturnAfterSend(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("return_after_send", on).apply()

    const val AS_GIF = "gif"
    const val AS_STICKER = "sticker"
    const val AS_WEBP = "webp"

    /**
     * How animated stickers are handed over. As a WhatsApp sticker is the default: it goes in
     * directly, where a GIF makes WhatsApp show a preview and ask how to send it. GIF and the
     * plain image are there if a chat app doesn't take the sticker form.
     */
    fun animatedAs(ctx: Context): String = prefs(ctx).getString("animated_as", AS_STICKER) ?: AS_STICKER

    fun setAnimatedAs(ctx: Context, how: String) = prefs(ctx).edit().putString("animated_as", how).apply()

    /**
     * Bring each sticker within WhatsApp's rules for a sticker (512 x 512, under 500 KB) before
     * handing it over. Without this, small or heavy animated ones arrive frozen or are refused.
     */
    fun fit(ctx: Context) = prefs(ctx).getBoolean("fit", true)

    fun setFit(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("fit", on).apply()

    /** Draw small stickers again at full size (true), or keep their exact pixels, small in the middle (false). */
    fun enlargeSmall(ctx: Context) = prefs(ctx).getBoolean("enlarge_small", true)

    fun setEnlargeSmall(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("enlarge_small", on).apply()

    /** Get stickers ready for sending ahead of time, so the first send of each isn't slow. */
    fun prepareAhead(ctx: Context) = prefs(ctx).getBoolean("prepare_ahead", true)

    fun setPrepareAhead(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("prepare_ahead", on).apply()

    /** What happened the last time a sticker was sent, for showing in settings when something looks wrong. */
    fun lastSend(ctx: Context): String = prefs(ctx).getString("last_send", "") ?: ""

    fun setLastSend(ctx: Context, summary: String) = prefs(ctx).edit().putString("last_send", summary).apply()

    /** Floating button position: distance from the left edge, and how far above the keyboard. -1 = not placed yet. */
    fun bubbleX(ctx: Context) = prefs(ctx).getInt("bubble_x", -1)

    fun bubbleLift(ctx: Context) = prefs(ctx).getInt("bubble_lift", -1)

    fun setBubblePosition(ctx: Context, x: Int, lift: Int) =
        prefs(ctx).edit().putInt("bubble_x", x).putInt("bubble_lift", lift).apply()

    /** Whether the helper shows its round button above the keyboard; direct sending works either way. */
    fun bubbleOn(ctx: Context) = prefs(ctx).getBoolean("bubble_on", true)

    fun setBubbleOn(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("bubble_on", on).apply()

    const val SMALL = "s"
    const val MEDIUM = "m"
    const val LARGE = "l"

    fun bubbleSize(ctx: Context): String = prefs(ctx).getString("bubble_size", MEDIUM) ?: MEDIUM

    fun setBubbleSize(ctx: Context, size: String) = prefs(ctx).edit().putString("bubble_size", size).apply()

    fun bubbleDp(ctx: Context) = when (bubbleSize(ctx)) {
        SMALL -> 38
        LARGE -> 56
        else -> 46
    }

    /** How big stickers are drawn in the sheet that slides up over the chat. */
    fun sheetSize(ctx: Context): String = prefs(ctx).getString("sheet_size", MEDIUM) ?: MEDIUM

    fun setSheetSize(ctx: Context, size: String) = prefs(ctx).edit().putString("sheet_size", size).apply()

    fun sheetCellDp(ctx: Context) = when (sheetSize(ctx)) {
        SMALL -> 72
        LARGE -> 120
        else -> 92
    }

    /** Whether the sheet shows a row of the people found in your stickers. */
    fun facesInSheet(ctx: Context) = prefs(ctx).getBoolean("faces_in_sheet", true)

    fun setFacesInSheet(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("faces_in_sheet", on).apply()

    /** Whether animated stickers move while being browsed. */
    fun playInLists(ctx: Context) = prefs(ctx).getBoolean("play_in_lists", true)

    fun setPlayInLists(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("play_in_lists", on).apply()
}
