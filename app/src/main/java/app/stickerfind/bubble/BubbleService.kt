package app.stickerfind.bubble

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.Toast
import app.stickerfind.Handoff
import app.stickerfind.Outbox
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.data.Repo
import app.stickerfind.data.Search
import app.stickerfind.data.Sticker
import app.stickerfind.ui.FindActivity
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * The helper. Gboard and other keyboards can't be extended, so this adds the two things a
 * keyboard add-on would have given:
 *
 *  - a small button floating above whatever keyboard is open in WhatsApp, which opens the
 *    sticker sheet;
 *  - putting the picked sticker straight into the chat, by switching to the Sticker Search
 *    keyboard for an instant and back (Android lets only an accessibility service switch
 *    keyboards on the user's behalf).
 *
 * It looks at which app and keyboard are on screen and nothing else.
 */
class BubbleService : AccessibilityService() {

    private val ui = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val check = Runnable { update() }
    private var bubble: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var keyboardTop = 0
    private var keyboardHeight = 0
    private var lastApp: String? = null
    private var glide: ValueAnimator? = null

    private val targets by lazy { setOf("com.whatsapp", "com.whatsapp.w4b", packageName) }
    private val ourKeyboard by lazy { "$packageName/.ime.StickerIme" }

    override fun onServiceConnected() {
        instance = this
        update()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            // Remember the last real app to come forward; keyboards and system panels don't count.
            val pkg = event.packageName?.toString()
            if (pkg != null && pkg != "com.android.systemui" && !isKeyboard(pkg)) lastApp = pkg
        }
        // Outside WhatsApp with no button up there is nothing to do, so don't even look at the windows.
        if (bubble == null && lastApp != null && lastApp !in targets) {
            ui.removeCallbacks(check)
            return
        }
        // Window changes arrive in bursts while a keyboard slides in; act once it settles.
        ui.removeCallbacks(check)
        ui.postDelayed(check, SETTLE_EVENTS_MS)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        ui.removeCallbacksAndMessages(null)
        io.shutdown()
        hide()
        super.onDestroy()
    }

    // ---- the button ----

    private fun update() {
        val all = try {
            windows
        } catch (e: Exception) {
            emptyList()
        }
        val keyboard = all.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        // The sheet has a search box of its own, so a keyboard is up over it too; no button on top of it.
        if (keyboard == null || FindActivity.showing || currentKeyboard().startsWith("$packageName/") || !targetInFront(all)) {
            hideSoon()
            return
        }
        val bounds = Rect()
        keyboard.getBoundsInScreen(bounds)
        if (bounds.height() < dp(120)) {
            // A thin strip at the bottom is a hardware-keyboard toolbar, not a keyboard.
            hideSoon()
            return
        }
        keyboardHeight = bounds.height()
        warmSheet()
        if (!Prefs.bubbleOn(this)) {
            hideSoon()
            return
        }
        cancelHide()
        show(bounds.top)
    }

    /**
     * The keyboard window blinks out for a moment while it slides in or the chat re-lays itself
     * out. Waiting before hiding stops the button popping away and back in on every blink.
     */
    private fun hideSoon() {
        ui.removeCallbacks(hideLater)
        if (bubble != null) ui.postDelayed(hideLater, HIDE_GRACE_MS)
    }

    private fun cancelHide() = ui.removeCallbacks(hideLater)

    private val hideLater = Runnable { hide() }

    /**
     * Whether a chat app we care about is the one being typed into. Phones differ in which window
     * they mark "active" while a keyboard is up (Samsung adds panels of its own), so accept the
     * window holding input focus or the active one, and fall back to the last app seen opening.
     */
    private fun targetInFront(all: List<AccessibilityWindowInfo>): Boolean {
        val apps = all.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        var sawAnyName = false
        for (w in apps) {
            // Asking a window for its contents is a call into that app; only the ones in front matter.
            if (!w.isFocused && !w.isActive) continue
            val pkg = try {
                w.root?.packageName?.toString()
            } catch (e: Exception) {
                null
            } ?: continue
            sawAnyName = true
            if ((w.isFocused || w.isActive) && pkg in targets) return true
        }
        return !sawAnyName && lastApp in targets
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun show(top: Int) {
        keyboardTop = top
        val size = dp(Prefs.bubbleDp(this))
        // A new size in settings means a new button; the one on screen can't be resized in place.
        if (params?.width != null && params?.width != size) hide()
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val screenWidth = resources.displayMetrics.widthPixels
        // By default: right-hand side, far enough above the keyboard to clear WhatsApp's message bar.
        val lift = Prefs.bubbleLift(this).takeIf { it >= 0 } ?: dp(64)
        val x = (Prefs.bubbleX(this).takeIf { it >= 0 } ?: (screenWidth - size - dp(8))).coerceIn(0, screenWidth - size)
        val y = (top - lift - size).coerceAtLeast(0)

        params?.let { p ->
            // Glide to the new spot instead of jumping; tiny shifts while the keyboard settles are ignored.
            if (abs(p.x - x) > 1 || abs(p.y - y) > dp(2)) glideTo(x, y)
            return
        }

        val view = ImageView(this).apply {
            setImageResource(R.drawable.ic_sticker)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = getString(R.string.bubble_label)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(getColor(R.color.brand))
            }
            elevation = dp(6).toFloat()
        }
        val p = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }

        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        view.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    glide?.cancel()
                    downX = e.rawX
                    downY = e.rawY
                    startX = p.x
                    startY = p.y
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt()
                    val dy = (e.rawY - downY).toInt()
                    if (abs(dx) > slop || abs(dy) > slop) dragging = true
                    if (dragging) {
                        p.x = (startX + dx).coerceIn(0, screenWidth - size)
                        p.y = (startY + dy).coerceAtLeast(0)
                        wm.updateViewLayout(v, p)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        // Remembered relative to the keyboard, so it follows keyboards of different heights.
                        Prefs.setBubblePosition(this, p.x, (keyboardTop - p.y - size).coerceAtLeast(0))
                    } else {
                        openSheet()
                    }
                }
            }
            true
        }

        try {
            view.alpha = 0f
            wm.addView(view, p)
            view.animate().alpha(1f).setDuration(FADE_MS).start()
            bubble = view
            params = p
        } catch (e: Exception) {
            // Some phones refuse overlays for a moment during transitions; the next window change retries.
        }
    }

    /** Moves the button to ([x], [y]) over a short ease, so a keyboard sliding in doesn't make it hop. */
    private fun glideTo(x: Int, y: Int) {
        val p = params ?: return
        val view = bubble ?: return
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        glide?.cancel()
        glide = ValueAnimator.ofInt(p.y, y).apply {
            duration = MOVE_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener { a ->
                p.x = x
                p.y = a.animatedValue as Int
                try {
                    wm.updateViewLayout(view, p)
                } catch (e: Exception) {
                    // Gone mid-glide; the next window change will place it again.
                }
            }
            start()
        }
    }

    private fun hide() {
        cancelHide()
        glide?.cancel()
        val view = bubble ?: return
        try {
            (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(view)
        } catch (e: Exception) {
            // already gone
        }
        bubble = null
        params = null
    }

    /** The sticker sheet, over the chat. The user searches it with their own keyboard. */
    private fun openSheet() {
        hide()
        startActivity(
            Intent(this, FindActivity::class.java)
                .setAction(FindActivity.ACTION_BROWSE)
                // Always a fresh task of its own, over whatever is on screen, and nothing brought along.
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or Intent.FLAG_ACTIVITY_NO_ANIMATION,
                ),
        )
    }

    // ---- direct sending ----

    /**
     * Sends [s] into the chat the user just came from. Called as the sheet closes: once the chat
     * is back in front, switch to our keyboard, which finds the sticker in [Handoff] and sends it.
     */
    private fun send(s: Sticker) {
        Handoff.put(
            s,
            currentKeyboard().takeIf { it.isNotEmpty() && !it.startsWith("$packageName/") },
            keyboardHeight,
            keepKeyboard = Prefs.sheetOpens(this) == Prefs.OPEN_TYPING,
        )
        val started = SystemClock.uptimeMillis()
        ui.postDelayed(object : Runnable {
            override fun run() {
                // Switch the moment the sheet has gone rather than after a fixed wait: less of a pause.
                if (SystemClock.uptimeMillis() - started < SETTLE_MS && sheetStillUp()) {
                    ui.postDelayed(this, 40)
                    return
                }
                val switched = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && softKeyboardController.switchToInputMethod(ourKeyboard)
                if (!switched) fallBackToClipboard()
            }
        }, FIRST_LOOK_MS)
        // If the keyboard never got its chance (the chat lost focus, say), don't leave it hanging.
        ui.postDelayed({ if (Handoff.waiting) fallBackToClipboard() }, GIVE_UP_MS)
    }

    /**
     * A keyboard is up in the chat, so the sheet may be asked for any moment: have its first
     * screenful of pictures decoded already, so it opens complete instead of filling in.
     */
    private fun warmSheet() {
        val now = SystemClock.uptimeMillis()
        if (now - warmedAt < WARM_EVERY_MS) return
        warmedAt = now
        io.execute {
            try {
                Repo.init(this)
                val first = Search.query(Repo.all, "", FIRST_SCREEN).map { it.uri }
                Thumbs.preload(this, first, dp(Prefs.sheetCellDp(this) + 4))
            } catch (e: Exception) {
                // Only a head start; the sheet loads its own pictures regardless.
            }
        }
    }

    private var warmedAt = 0L

    /**
     * The sticker went in and the user's keyboard is selected again. Some chat apps leave it down
     * after the sheet has been over them; if so, tap the message box, as the user would, so it
     * comes back up. Waits while the switch back is still under way.
     */
    private fun reopenKeyboard(tries: Int) {
        ui.postDelayed({
            val all = try {
                windows
            } catch (e: Exception) {
                emptyList()
            }
            when {
                all.any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD } -> Unit
                currentKeyboard().startsWith("$packageName/") -> if (tries > 1) reopenKeyboard(tries - 1)
                else -> {
                    val box = try {
                        findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                    } catch (e: Exception) {
                        null
                    }
                    if (box != null && box.isEditable) box.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
            }
        }, REOPEN_AFTER_MS)
    }

    private fun sheetStillUp(): Boolean = try {
        windows.any { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.root?.packageName?.toString() == packageName }
    } catch (e: Exception) {
        false
    }

    private fun fallBackToClipboard() {
        val s = Handoff.take() ?: return
        io.execute {
            val ok = try {
                Outbox.copy(this, s)
                true
            } catch (e: Exception) {
                false
            }
            ui.post {
                // Our keyboard may be left selected if the switch half-happened; put the user's back.
                val back = Handoff.returnTo
                if (back != null && currentKeyboard().startsWith("$packageName/") && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    softKeyboardController.switchToInputMethod(back)
                }
                Toast.makeText(
                    this,
                    if (ok) getString(R.string.find_copied) else "Couldn't read that sticker",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    private fun currentKeyboard() =
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()

    /** Called for every screen change in every app, so the list of keyboards is looked up once a minute, not each time. */
    private fun isKeyboard(pkg: String): Boolean {
        val now = SystemClock.uptimeMillis()
        if (keyboardsAt == 0L || now - keyboardsAt > KEYBOARDS_EVERY_MS) {
            keyboards = (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).enabledInputMethodList.map { it.packageName }.toSet()
            keyboardsAt = now
        }
        return pkg in keyboards
    }

    private var keyboards: Set<String> = emptySet()
    private var keyboardsAt = 0L

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        private const val SETTLE_MS = 350L
        private const val SETTLE_EVENTS_MS = 200L
        private const val FIRST_LOOK_MS = 80L
        private const val WARM_EVERY_MS = 60_000L
        private const val KEYBOARDS_EVERY_MS = 60_000L
        private const val REOPEN_AFTER_MS = 450L
        private const val FIRST_SCREEN = 24
        private const val GIVE_UP_MS = 4_000L
        private const val HIDE_GRACE_MS = 600L
        private const val MOVE_MS = 180L
        private const val FADE_MS = 160L

        @Volatile
        private var instance: BubbleService? = null

        /** True while Android has the helper switched on and running. */
        val running: Boolean get() = instance != null

        /** Settings changed how the button should look: draw it again the next time it's due. */
        fun refresh() {
            val service = instance ?: return
            service.ui.post {
                service.hide()
                service.update()
            }
        }

        /**
         * Whether a picked sticker can go straight into the chat: the helper is running, the
         * Sticker Search keyboard is turned on, and this Android can switch keyboards for the user.
         */
        fun canSendDirectly(ctx: Context): Boolean {
            if (instance == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
            val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            return imm.enabledInputMethodList.any { it.packageName == ctx.packageName }
        }

        /** The sticker keyboard has switched back to the user's after a send; see [reopenKeyboard]. */
        fun keyboardReturned() {
            val service = instance ?: return
            service.ui.post { service.reopenKeyboard(3) }
        }

        /** Returns false if the helper has gone away, in which case the caller should copy instead. */
        fun sendDirectly(s: Sticker): Boolean {
            val service = instance ?: return false
            service.ui.post { service.send(s) }
            return true
        }
    }
}
