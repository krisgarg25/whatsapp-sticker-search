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

    fun put(s: Sticker, returnTo: String?, keyboardHeight: Int, keepKeyboard: Boolean) {
        this.returnTo = returnTo
        this.keyboardHeight = keyboardHeight
        this.keepKeyboard = keepKeyboard
        stickerId = s.id
        at = System.currentTimeMillis()
    }

    val waiting: Boolean
        get() = stickerId >= 0 && System.currentTimeMillis() - at < FRESH_MS

    @Volatile
    private var parkedId: Long = -1

    @Volatile
    private var parkedAt: Long = 0

    /**
     * Without the helper a picked sticker can't go into the chat by itself. It is parked here
     * instead, and the sticker keyboard offers it as one tap, for as long as it stays fresh.
     */
    fun park(s: Sticker) {
        parkedId = s.id
        parkedAt = System.currentTimeMillis()
    }

    /** The parked sticker, if one was picked recently enough to still be what the user wants. */
    fun parked(): Sticker? {
        val id = parkedId
        if (id < 0 || System.currentTimeMillis() - parkedAt > PARK_MS) return null
        return Repo.all.firstOrNull { it.id == id }
    }

    fun unpark() {
        parkedId = -1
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
