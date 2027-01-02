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

    /** Any other folders of stickers the user has added: WhatsApp Business, downloads, ones they made. */
    fun moreFolders(ctx: Context): List<Uri> = prefs(ctx).getStringSet("more_folders", null).orEmpty().sorted().map(Uri::parse)

    fun setMoreFolders(ctx: Context, uris: Collection<Uri>) =
        prefs(ctx).edit().putStringSet("more_folders", uris.mapTo(HashSet()) { it.toString() }).apply()

    /**
     * WhatsApp's backup of its own sticker collection. The files are locked, but their names say
     * which stickers WhatsApp has kept.
     */
    fun savedUri(ctx: Context): Uri? = prefs(ctx).getString("saved_uri", null)?.let(Uri::parse)

    fun setSavedUri(ctx: Context, uri: Uri?) = prefs(ctx).edit().putString("saved_uri", uri?.toString()).apply()

    /** Show only the stickers WhatsApp has kept in its own collection. */
    /** Copies of the same sticker are shown as one. */
    fun showOnce(ctx: Context) = prefs(ctx).getBoolean("show_once", true)

    fun setShowOnce(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("show_once", on).apply()

    fun onlySaved(ctx: Context) = prefs(ctx).getBoolean("only_saved", false)

    fun setOnlySaved(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("only_saved", on).apply()

    const val OPEN_TYPING = "type"
    const val OPEN_BROWSING = "browse"

    /** Whether the sheet opens with the keyboard up, ready to search, or tall, for looking through. */
    fun sheetOpens(ctx: Context): String = prefs(ctx).getString("sheet_opens", OPEN_TYPING) ?: OPEN_TYPING

    fun setSheetOpens(ctx: Context, how: String) = prefs(ctx).edit().putString("sheet_opens", how).apply()

    /**
     * After a sticker goes in, the stickers stay up for another, the way WhatsApp's own tray does.
     * Off, or for someone who chose "go back to my keyboard" in an earlier version: one, and back to typing.
     */
    fun stayOpen(ctx: Context) = prefs(ctx).run { getBoolean("stay_open", !getBoolean("return_after_send", false)) }

    fun setStayOpen(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("stay_open", on).apply()

    const val BUBBLE_SEARCH = "search"
    const val BUBBLE_STICKERS = "stickers"

    /** What a tap on the round button opens: the sheet, searched with the user's keyboard, or the stickers in the keyboard's place. */
    fun bubbleOpens(ctx: Context): String = prefs(ctx).getString("bubble_opens", BUBBLE_SEARCH) ?: BUBBLE_SEARCH

    fun setBubbleOpens(ctx: Context, what: String) = prefs(ctx).edit().putString("bubble_opens", what).apply()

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

    /** Which version of sticker pack [id] WhatsApp last took, so it can be told when there is a newer one. */
    fun packTaken(ctx: Context, id: String): String? = prefs(ctx).getString("pack_taken_$id", null)

    fun setPackTaken(ctx: Context, id: String, version: String) = prefs(ctx).edit().putString("pack_taken_$id", version).apply()

    /** WhatsApp app [pkg] turned the sounds of pack [id] down, so it is given the pack without them. */
    fun packQuiet(ctx: Context, pkg: String, id: String) = prefs(ctx).getBoolean("pack_quiet_${pkg}_$id", false)

    /** Written at once: WhatsApp reads the pack right after. */
    fun setPackQuiet(ctx: Context, pkg: String, id: String, on: Boolean) = prefs(ctx).edit().apply {
        if (on) putBoolean("pack_quiet_${pkg}_$id", true) else remove("pack_quiet_${pkg}_$id")
    }.apply()

    /** What happened the last time WhatsApp turned a pack down, for a report. */
    fun lastPack(ctx: Context): String = prefs(ctx).getString("last_pack", "") ?: ""

    fun setLastPack(ctx: Context, what: String) = prefs(ctx).edit().putString("last_pack", what).apply()

    /** Until when (as the clock counts) there are no ads among the stickers, because a video was watched for it. */
    fun adsRestUntil(ctx: Context) = prefs(ctx).getLong("ads_rest_until", 0L)

    fun setAdsRestUntil(ctx: Context, at: Long) = prefs(ctx).edit().putLong("ads_rest_until", at).apply()

    /** A pack that ships closed has been opened with a video, for good. */
    fun packOpened(ctx: Context, id: String) = prefs(ctx).getBoolean("pack_opened_$id", false)

    fun setPackOpened(ctx: Context, id: String) = prefs(ctx).edit().putBoolean("pack_opened_$id", true).apply()

    /** The day (counted from 1970) someone first tried to open pack [id], or null. */
    fun packAskedDay(ctx: Context, id: String): Long? = prefs(ctx).getLong("pack_asked_$id", -1L).takeIf { it >= 0 }

    fun setPackAskedDay(ctx: Context, id: String, day: Long) = prefs(ctx).edit().putLong("pack_asked_$id", day).apply()

    /**
     * Ads that stand still among the stickers and sounds: there unless they are switched off in
     * Settings. Up to 0.9 the app asked first, and whoever said no then goes on having none.
     * A video is another matter and always asked about; see ui/AskVideo.kt.
     */
    fun adsOn(ctx: Context) = prefs(ctx).getBoolean("ads", true)

    fun setAdsOn(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("ads", on).apply()

    /** The user has gone to the Play Store or GitHub from the card that asks for it, so it isn't asked again. */
    fun starDone(ctx: Context) = prefs(ctx).getBoolean("star_done", false)

    fun setStarDone(ctx: Context) = prefs(ctx).edit().putBoolean("star_done", true).apply()

    /** How often that has been asked, and when last. */
    fun starTimes(ctx: Context) = prefs(ctx).getInt("star_times", 0)

    fun starLast(ctx: Context) = prefs(ctx).getLong("star_last", 0L)

    fun setStarAskedNow(ctx: Context) =
        prefs(ctx).edit().putInt("star_times", starTimes(ctx) + 1).putLong("star_last", System.currentTimeMillis()).apply()

    /** The user wants one notification when there is a newer version. */
    fun tellUpdates(ctx: Context) = prefs(ctx).getBoolean("tell_updates", false)

    fun setTellUpdates(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("tell_updates", on).apply()

    /** The card offering that notification has been answered or closed. */
    fun hearAsked(ctx: Context) = prefs(ctx).getBoolean("hear_asked", false)

    fun setHearAsked(ctx: Context) = prefs(ctx).edit().putBoolean("hear_asked", true).apply()

    /** The newest version a notification has been shown for. */
    fun toldVersion(ctx: Context) = prefs(ctx).getInt("told_version", 0)

    fun setToldVersion(ctx: Context, code: Int) = prefs(ctx).edit().putInt("told_version", code).apply()

    /** "Later" was said to version [code] of the app, and when; the line about it stays away for a few days. */
    fun updateLater(ctx: Context, code: Int, now: Long) =
        prefs(ctx).getInt("later_version", 0) == code && now - prefs(ctx).getLong("later_at", 0) in 0 until LATER_MS

    fun setUpdateLater(ctx: Context, code: Int, now: Long) = prefs(ctx).edit().putInt("later_version", code).putLong("later_at", now).apply()

    private const val LATER_MS = 3 * 24 * 60 * 60_000L

    /**
     * Notices that this is a newer version than last time, for the card saying what is new. Someone
     * who has only just installed the app has nothing to catch up on. Versions before 0.9 left no
     * mark of their own, but they did leave settings behind.
     */
    fun noteVersion(ctx: Context, code: Int) {
        val p = prefs(ctx)
        val before = p.getInt("version_seen", if (p.all.isEmpty()) code else 0)
        if (before == code && p.contains("version_seen")) return
        p.edit().putInt("version_seen", code).putBoolean("news", before in 0 until code).apply()
    }

    fun newsDue(ctx: Context) = prefs(ctx).getBoolean("news", false)

    fun setNewsSeen(ctx: Context) = prefs(ctx).edit().putBoolean("news", false).apply()

    /** The voice last chosen for spoken stickers, by the name the speech engine has for it. */
    fun voice(ctx: Context): String = prefs(ctx).getString("voice", "") ?: ""

    fun setVoice(ctx: Context, name: String) = prefs(ctx).edit().putString("voice", name).apply()

    /** Videos shared from here carry a line with the app's address as their caption. */
    fun videoCredit(ctx: Context) = prefs(ctx).getBoolean("video_credit", true)

    fun setVideoCredit(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("video_credit", on).apply()

    /** Whether animated stickers move while being browsed. */
    fun playInLists(ctx: Context) = prefs(ctx).getBoolean("play_in_lists", true)

    fun setPlayInLists(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("play_in_lists", on).apply()
}
