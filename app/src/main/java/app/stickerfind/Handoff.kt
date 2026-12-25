package app.stickerfind

import app.stickerfind.data.Repo
import app.stickerfind.data.Sticker

/**
 * A sticker picked in the "Find sticker" sheet, waiting to be put into the chat.
 *
 * Only a keyboard may put a picture into another app's message box. So the sheet leaves the
 * sticker here, the helper service switches to the Sticker Search keyboard for a moment, the
 * keyboard sends it and switches straight back to [returnTo].
 */
object Handoff {
    private const val FRESH_MS = 8_000L
    private const val PARK_MS = 10 * 60_000L

    /** How long the user has to find the chat. */
    private const val OFFER_MS = 3 * 60_000L

    @Volatile
    private var stickerId: Long = -1

    @Volatile
    private var at: Long = 0

    /** The keyboard the user was typing on, to go back to afterwards. */
    @Volatile
    var returnTo: String? = null

    /** How tall the user's keyboard was, in pixels, so ours can stand in for it at the same height. 0 = not known. */
    @Volatile
    var keyboardHeight: Int = 0

    /**
     * The chat should be left with the user's keyboard up after the sticker goes in. The sheet
     * closing takes the keyboard down with it, so the sticker keyboard brings it back.
     */
    @Volatile
    var keepKeyboard: Boolean = false

    /** When the helper last tapped the message box to bring the keyboard up, by the uptime clock. */
    @Volatile
    var ownTapAt: Long = 0

    /** What the sheet was showing: the search, the group, and the stickers of a chosen person if there was one. */
    class Look(val query: String, val chipId: String, val only: Set<Long>? = null)

    /** Lets the sticker keyboard carry on where the sheet left off, once the first sticker is in. */
    @Volatile
    var look: Look? = null
        private set

    @Volatile
    private var visitAt: Long = 0

    /** The helper is about to bring up the sticker keyboard itself, for as long as the user wants it. */
    fun visit(returnTo: String?, keyboardHeight: Int) {
        this.returnTo = returnTo
        this.keyboardHeight = keyboardHeight
        look = null
        visitAt = System.currentTimeMillis()
    }

    /** True once after [visit]. */
    fun takeVisit(): Boolean {
        val fresh = System.currentTimeMillis() - visitAt < FRESH_MS
        visitAt = 0
        return fresh
    }

    fun put(s: Sticker, returnTo: String?, keyboardHeight: Int, keepKeyboard: Boolean, look: Look? = null) {
        this.look = look
        this.returnTo = returnTo
        this.keyboardHeight = keyboardHeight
        this.keepKeyboard = keepKeyboard
        stickerId = s.id
        at = System.currentTimeMillis()
    }

    val waiting: Boolean
        get() = stickerId >= 0 && System.currentTimeMillis() - at < FRESH_MS

    @Volatile
    private var parkedIds: List<Long> = emptyList()

    @Volatile
    private var parkedAt: Long = 0

    @Volatile
    private var offerAt: Long = 0

    /**
     * Stickers that can't go into a chat by themselves: picked without the helper, or in this app's
     * own screens with no chat open. They are parked here, and the sticker keyboard offers them as
     * one tap, for as long as they stay fresh. With [offer], the helper brings the sticker keyboard
     * up by itself the next time a message box is opened in a chat app. Only the user's tap sends.
     */
    fun park(stickers: List<Sticker>, offer: Boolean = false) {
        parkedIds = stickers.map { it.id }
        parkedAt = System.currentTimeMillis()
        offerAt = if (offer) parkedAt else 0
    }

    /** The parked stickers, if picked recently enough to still be what the user wants. */
    fun parked(): List<Sticker> {
        val ids = parkedIds
        if (ids.isEmpty() || System.currentTimeMillis() - parkedAt > PARK_MS) return emptyList()
        return ids.mapNotNull { id -> Repo.all.firstOrNull { it.id == id } }
    }

    /** True once after parking with an offer, for a little while. */
    fun takeOffer(): Boolean {
        val fresh = System.currentTimeMillis() - offerAt < OFFER_MS
        offerAt = 0
        return fresh
    }

    /** [s] has gone into a chat, so it no longer waits. The others do. */
    fun sent(s: Sticker) {
        parkedIds = parkedIds - s.id
    }

    fun unpark() {
        parkedIds = emptyList()
        offerAt = 0
    }

    /** Hands the sticker over once; a stale one is dropped rather than sent into the wrong chat. */
    @Synchronized
    fun take(): Sticker? {
        val id = stickerId
        val fresh = waiting
        stickerId = -1
        return if (fresh) Repo.all.firstOrNull { it.id == id } else null
    }
}
