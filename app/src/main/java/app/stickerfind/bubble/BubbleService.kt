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
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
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
import app.stickerfind.ui.GuideActivity
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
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

    /**
     * Everything that asks another app something (which app it is, where its cursor stands) runs
     * here. The answer comes from that app's own main thread and can take seconds if it is busy;
     * asked on ours, a slow chat app would freeze the button, the sheet and the keyboard with it.
     */
    private val asks = Executors.newSingleThreadExecutor()
    private val check = Runnable {
        planned = false
        update()
    }

    /** A look is on its way. Another event doesn't put it off: in a busy moment it would never come. */
    private var planned = false

    /** One more look after everything has gone quiet, in case Android's own list was a step behind. */
    private val lastLook = Runnable { update() }
    private var bubble: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var keyboardTop = 0
    private var keyboardHeight = 0
    @Volatile
    private var lastApp: String? = null
    private var glide: ValueAnimator? = null

    /** A finger is on the button: it goes where the finger goes, whatever the keyboard does meanwhile. */
    private var touched = false

    private val targets by lazy { setOf("com.whatsapp", "com.whatsapp.w4b", packageName) }
    private val ourKeyboard by lazy { android.content.ComponentName(this, app.stickerfind.ime.StickerIme::class.java).flattenToShortString() }

    override fun onServiceConnected() {
        instance = this
        update()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        note { "event ${event.eventType} ${event.packageName} changes=${event.windowChanges} age=${SystemClock.uptimeMillis() - event.eventTime}" }
        val opened = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        if (opened) {
            // Remember the last real app to come forward; keyboards and system panels don't count.
            val pkg = event.packageName?.toString()
            if (pkg != null) {
                if (event.windowId >= 0) apps.put(event.windowId, pkg)
                // (Our own button is a window that opens, too, and is no app.)
                if (pkg != "com.android.systemui" && !isKeyboard(pkg) && (pkg != packageName || event.className?.startsWith("app.stickerfind") == true)) {
                    lastApp = pkg
                    lastScreen = event.className?.toString().orEmpty()
                }
            }
        }
        // Outside WhatsApp with no button up, only a window that comes or gets the cursor matters. (Not nothing at
        // all: a panel that slid over the chat counts as the last app, though the chat never went away.)
        if (bubble == null && lastApp != null && lastApp !in targets && (opened || event.windowChanges and ARRIVALS == 0)) return
        lookIn(SOON_MS)
        ui.removeCallbacks(lastLook)
        ui.postDelayed(lastLook, QUIET_MS)
    }

    private fun lookIn(ms: Long) {
        if (planned) return
        planned = true
        ui.postDelayed(check, ms)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        ui.removeCallbacksAndMessages(null)
        io.shutdown()
        asks.shutdownNow()
        hide(fade = false)
        super.onDestroy()
    }

    // ---- the button ----

    private fun update() {
        // Known without asking anyone: no button over our own sheet or our own keyboard.
        if (goingToSheet || FindActivity.showing || currentKeyboard().startsWith("$packageName/")) {
            looks++
            hideSoon()
            return
        }
        val look = ++looks
        ask {
            // A slow answer may have kept this one waiting until it was out of date.
            if (look != looks) return@ask
            val asked = SystemClock.uptimeMillis()
            val all = screens()
            val keyboard = all.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
            val bounds = Rect().also { keyboard?.getBoundsInScreen(it) }
            // A thin strip at the bottom is a hardware-keyboard toolbar, not a keyboard.
            val up = bounds.height() >= dp(120)
            // Whose chat it is, is only asked with a keyboard up.
            val chat = if (up) chatInFront(all) else Chat.NO
            note { "look keyboard=$bounds chat=$chat took=${SystemClock.uptimeMillis() - asked}" }
            ui.post {
                // Something newer has been seen since.
                if (look != looks || instance !== this) return@post
                if (chat != Chat.YES) {
                    seenTop = -1
                    waits = 0
                    rested = false
                    leavingToo = false
                    hideSoon()
                    // A keyboard, and no telling whose: the app is busy drawing itself. Ask again shortly.
                    if (chat == Chat.UNKNOWN && unsure++ < MAX_UNSURE) lookIn(STEADY_MS * unsure)
                    return@post
                }
                unsure = 0
                // Stickers chosen in the app are waiting for a chat, and this is one: show them, ready to send.
                if (!onChatList() && Handoff.takeOffer()) {
                    keyboardHeight = bounds.height()
                    openStickers()
                    return@post
                }
                warmSheet()
                if (!Prefs.bubbleOn(this)) {
                    hideSoon()
                    return@post
                }
                cancelHide()
                place(bounds)
            }
        }
    }

    /**
     * While a keyboard slides, its window is given as standing partly below the screen. A button put there would
     * stand over the keys and then climb. So on the way up the button goes straight to where the keyboard will come
     * to rest: where this one did the last time or, until that is known, its own height above the bottom. On the
     * way down it leaves with the keyboard.
     */
    private fun place(bounds: Rect) {
        val tall = screenHeight()
        val key = "$tall ${currentKeyboard()}"
        val sliding = bounds.bottom > tall + dp(4)
        val before = seenTop
        seenTop = bounds.top
        if (!sliding) {
            leavingToo = false
            rested = true
            if (bounds.top != before && waits < MAX_WAITS && bubble == null && rests[key] != bounds.top) {
                // One never seen here before: place the button once two looks agree.
                waits++
                lookIn(STEADY_MS)
                return
            }
            waits = 0
            rests[key] = bounds.top
            keyboardHeight = bounds.height()
            show(bounds.top)
            return
        }
        // Android may say nothing more once a keyboard has arrived. Not for ever: some phone may always call it sliding.
        if (waits < MAX_WAITS) {
            waits++
            lookIn(STEADY_MS)
        }
        if (rested && bubble != null && !touched) {
            leavingToo = true
            hide()
        }
        rested = false
        // Turned back up before it was gone.
        if (leavingToo && before >= 0 && bounds.top < before) leavingToo = false
        if (leavingToo) return
        val top = rests[key] ?: (tall - bounds.height()).takeIf { it > tall / 4 } ?: return
        keyboardHeight = tall - top
        show(top)
    }

    /** The keyboard has stood still at its place since it came up, so if it moves now it is leaving. */
    private var rested = false

    /** The keyboard is on its way out and the button has gone ahead. */
    private var leavingToo = false

    /** Where each keyboard's top edge comes to rest, by the screen's height (so by which way up it is) and the keyboard. */
    private val rests = HashMap<String, Int>()

    /** Looks in a row that found a keyboard but not whose. */
    private var unsure = 0

    /** Which app each window belongs to. A window never changes hands, so it is asked once at most. */
    private val apps = android.util.LruCache<Int, String>(64)

    private enum class Chat { YES, NO, UNKNOWN }

    @Volatile
    private var looks = 0

    /** Where the keyboard's top edge was at the last look, or -1 without a keyboard. */
    private var seenTop = -1

    /** How often in a row the button has been put off because the keyboard was still moving. */
    private var waits = 0

    /** All of the screen, the parts behind the system's bars included. */
    @Suppress("DEPRECATION")
    private fun screenHeight() = android.graphics.Point().also {
        (getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealSize(it)
    }.y

    /** Which screen of [lastApp] came forward last, by its class. */
    @Volatile
    private var lastScreen = ""

    /** WhatsApp's first screen: a keyboard there is for looking up a chat, not for writing in one. */
    private fun onChatList() = lastScreen.endsWith("HomeActivity")

    private fun ask(what: () -> Unit) = try {
        asks.execute {
            try {
                what()
            } catch (e: Exception) {
                // The app being asked went away, or the helper was switched off halfway through.
            }
        }
    } catch (e: RejectedExecutionException) {
        // Switched off already.
    }

    private fun screens(): List<AccessibilityWindowInfo> = try {
        windows
    } catch (e: Exception) {
        emptyList()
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

    private val hideLater = Runnable { if (!touched) hide() }

    /**
     * Whether a chat app we care about is the one being typed into. Phones differ in which window
     * they mark "active" while a keyboard is up (Samsung adds panels of its own), so accept the
     * window holding input focus or the active one, and fall back to the last app seen opening.
     */
    private fun chatInFront(all: List<AccessibilityWindowInfo>): Chat {
        var sawAnyName = false
        for (w in all) {
            if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION || !w.isFocused && !w.isActive) continue
            // Usually known from when the window opened. Asking it is a call into that app, which may be busy.
            val pkg = apps[w.id] ?: try {
                w.root?.packageName?.toString()?.also { apps.put(w.id, it) }
            } catch (e: Exception) {
                null
            } ?: continue
            sawAnyName = true
            // In this app itself, only on the page for trying it out.
            if (pkg == packageName && !GuideActivity.showing) continue
            if (pkg in targets) return Chat.YES
        }
        return if (sawAnyName) Chat.NO else if (lastApp in targets && (lastApp != packageName || GuideActivity.showing)) Chat.YES else Chat.UNKNOWN
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun show(top: Int) {
        keyboardTop = top
        if (touched) return
        val size = dp(Prefs.bubbleDp(this))
        // Its window is a little larger than the button, so the shadow and the bounce aren't cut off,
        // and a small button is still easy to hit.
        val pad = dp(PAD_DP)
        val whole = size + 2 * pad
        // A new size in settings means a new button; the one on screen can't be resized in place.
        if (params?.width != null && params?.width != whole) hide(fade = false)
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        // Asked for each time: the phone may have been turned since.
        fun screenWidth() = resources.displayMetrics.widthPixels
        // By default: right-hand side, far enough above the keyboard to clear WhatsApp's message bar.
        val lift = Prefs.bubbleLift(this).takeIf { it >= 0 } ?: dp(64)
        // Kept as the button's own place; the window starts [pad] before it.
        val x = (Prefs.bubbleX(this).takeIf { it >= 0 } ?: (screenWidth() - size - dp(8))).coerceIn(0, screenWidth() - size) - pad
        val y = (top - lift - size).coerceAtLeast(0) - pad

        params?.let { p ->
            // Glide to the new spot instead of jumping; tiny shifts while the keyboard settles are ignored.
            if (abs(p.x - x) > 1 || abs(p.y - y) > dp(2)) glideTo(x, y)
            return
        }

        val view = ImageView(this).apply {
            setImageResource(R.drawable.ic_sticker)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = app.stickerfind.ui.Languages.speaking(context).getString(R.string.bubble_label)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(getColor(R.color.brand))
            }
            elevation = dp(4).toFloat()
        }
        val box = FrameLayout(this).apply {
            clipToPadding = false
            clipChildren = false
            addView(view, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
        }
        val p = WindowManager.LayoutParams(
            whole,
            whole,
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
        var held = false
        // Holding the button opens the other one of its two: the search sheet, or the stickers themselves.
        val hold = Runnable {
            if (dragging) return@Runnable
            held = true
            view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            touched = false
            open(if (Prefs.bubbleOpens(this) == Prefs.BUBBLE_SEARCH) Prefs.BUBBLE_STICKERS else Prefs.BUBBLE_SEARCH)
        }
        box.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    glide?.cancel()
                    touched = true
                    press(view, true)
                    downX = e.rawX
                    downY = e.rawY
                    startX = p.x
                    startY = p.y
                    dragging = false
                    held = false
                    ui.postDelayed(hold, ViewConfiguration.getLongPressTimeout().toLong())
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!dragging && !held && (abs(e.rawX - downX) > slop || abs(e.rawY - downY) > slop)) {
                        dragging = true
                        ui.removeCallbacks(hold)
                        // Counted from here, or the button would leap by the distance it took to notice the drag.
                        downX = e.rawX
                        downY = e.rawY
                    }
                    if (dragging) {
                        val nx = (startX + (e.rawX - downX).toInt()).coerceIn(-pad, screenWidth() - size - pad)
                        val ny = (startY + (e.rawY - downY).toInt()).coerceAtLeast(-pad)
                        if ((nx != p.x || ny != p.y) && v.isAttachedToWindow) {
                            p.x = nx
                            p.y = ny
                            wm.updateViewLayout(v, p)
                        }
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    ui.removeCallbacks(hold)
                    touched = false
                    if (bubble === v) press(view, false)
                    settle()
                }
                MotionEvent.ACTION_UP -> {
                    ui.removeCallbacks(hold)
                    touched = false
                    if (bubble === v) press(view, false)
                    if (held) {
                        // Already acted on while the finger was still down.
                    } else if (dragging) {
                        // Remembered relative to the keyboard, so it follows keyboards of different heights.
                        val lifted = (keyboardTop - p.y - pad - size).coerceAtLeast(0)
                        Prefs.setBubblePosition(this, p.x + pad, lifted)
                        // Let go over the keyboard, it slides back up to the edge rather than cover the keys.
                        glideTo(p.x, keyboardTop - lifted - size - pad)
                        // The keyboard may have gone while the finger was down.
                        settle()
                    } else {
                        open(Prefs.bubbleOpens(this))
                    }
                }
            }
            true
        }

        try {
            // With animations off, as they are while the phone saves power, one that is started may never
            // move on from its first step. The button would then be there, and not to be seen.
            val grow = ValueAnimator.areAnimatorsEnabled()
            if (grow) {
                view.alpha = 0f
                view.scaleX = SMALL
                view.scaleY = SMALL
            }
            wm.addView(box, p)
            if (grow) {
                view.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(ARRIVE_MS).setInterpolator(OvershootInterpolator(1.4f)).start()
                ui.postDelayed({ if (bubble === box && !touched) whole(view) }, ARRIVE_MS + 60)
            }
            bubble = box
            params = p
            refused = 0
            note { "SHOWN at ${p.y}" }
        } catch (e: Exception) {
            // Some phones refuse overlays for a moment during transitions.
            if (refused++ < MAX_WAITS) lookIn(STEADY_MS)
        }
    }

    /** All of the button, at once, whatever became of the animation that was to bring it. */
    private fun whole(view: View) {
        if (view.alpha == 1f && view.scaleX == 1f) return
        view.animate().cancel()
        view.alpha = 1f
        view.scaleX = 1f
        view.scaleY = 1f
    }

    /** The button gives a little under the finger, so a touch is felt to have landed. */
    private fun press(view: View, down: Boolean) {
        if (!ValueAnimator.areAnimatorsEnabled()) return whole(view)
        val to = if (down) PRESSED else 1f
        view.animate().alpha(1f).scaleX(to).scaleY(to)
            .setDuration(if (down) 90L else 220L)
            .setInterpolator(if (down) DecelerateInterpolator() else OvershootInterpolator(2f))
            .start()
    }

    /** Has another look once a finger has let go, for whatever was put off while it was down. */
    private fun settle() = lookIn(STEADY_MS)

    /** Moves the button to ([x], [y]) over a short ease, so a keyboard sliding in doesn't make it hop. */
    private fun glideTo(x: Int, y: Int) {
        val p = params ?: return
        val view = bubble ?: return
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (p.x == x && p.y == y) return
        if (!ValueAnimator.areAnimatorsEnabled()) {
            glide?.cancel()
            p.x = x
            p.y = y
            try {
                wm.updateViewLayout(view, p)
            } catch (e: Exception) {
                // Gone already; the next window change will place it again.
            }
            return
        }
        // Already on its way there: starting over would make it stutter.
        if (glide?.isRunning == true && glideX == x && glideY == y) return
        glide?.cancel()
        glideX = x
        glideY = y
        val fromX = p.x
        val fromY = p.y
        glide = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = MOVE_MS
            interpolator = DecelerateInterpolator(1.8f)
            addUpdateListener { a ->
                if (view !== bubble) return@addUpdateListener
                val t = a.animatedValue as Float
                p.x = fromX + ((x - fromX) * t).toInt()
                p.y = fromY + ((y - fromY) * t).toInt()
                try {
                    wm.updateViewLayout(view, p)
                } catch (e: Exception) {
                    // Gone mid-glide; the next window change will place it again.
                }
            }
            start()
        }
    }

    /** How often in a row Android wouldn't take the button. */
    private var refused = 0

    private var glideX = 0
    private var glideY = 0

    /** Takes the button away: shrinking out of sight, or with no [fade] at once. */
    private fun hide(fade: Boolean = true) {
        cancelHide()
        glide?.cancel()
        touched = false
        val box = bubble
        val p = params
        bubble = null
        params = null
        // One still on its way out makes room at once for the next.
        dropLeaving()
        if (box == null) return
        leaving = box
        if (!fade || p == null) {
            dropLeaving()
            return
        }
        try {
            // It can't be tapped while it goes; the tap is for what is underneath.
            p.flags = p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            (getSystemService(Context.WINDOW_SERVICE) as WindowManager).updateViewLayout(box, p)
        } catch (e: Exception) {
            dropLeaving()
            return
        }
        (box as FrameLayout).getChildAt(0).animate().alpha(0f).scaleX(SMALL).scaleY(SMALL)
            .setDuration(LEAVE_MS).setInterpolator(AccelerateInterpolator())
            .start()
        // By the clock, not the animation's end: an animation can be cut short, and a button must never be left behind.
        ui.postDelayed({ if (leaving === box) dropLeaving() }, LEAVE_MS + 20)
    }

    private var leaving: View? = null

    private fun dropLeaving() {
        val box = leaving ?: return
        leaving = null
        try {
            (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeViewImmediate(box)
        } catch (e: Exception) {
            // already gone
        }
    }

    private fun open(what: String) = if (what == Prefs.BUBBLE_STICKERS) openStickers() else openSheet()

    /**
     * The stickers in the keyboard's place, with the chat in full view: every tap sends one, for as
     * many as the user likes. It is the sticker keyboard, brought up and put away without the user
     * having to find Android's own switch for it.
     */
    private fun openStickers() {
        if (!canSendDirectly(this)) {
            openSheet()
            return
        }
        hide()
        noteMessageBox()
        Handoff.visit(currentKeyboard().takeIf { it.isNotEmpty() && !it.startsWith("$packageName/") }, keyboardHeight)
        val switched = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && softKeyboardController.switchToInputMethod(ourKeyboard)
        if (!switched) openSheet()
    }

    /** The sticker sheet, over the chat. The user searches it with their own keyboard. */
    private fun openSheet() {
        hide()
        noteMessageBox()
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

    /**
     * One thing after the other: with the sheet opening while keyboards are being swapped, Android
     * for a moment gives out a keyboard as tall as the screen. The chat behind shrinks to nothing,
     * its message box loses the cursor, and the sticker picked next has nowhere to go.
     */
    private fun openSheetWhenHome() {
        goingToSheet = true
        val started = SystemClock.uptimeMillis()
        ui.postDelayed(object : Runnable {
            override fun run() {
                // Asked of Android itself, which answers at once.
                val home = !currentKeyboard().startsWith("$packageName/") && screens().any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
                if (!home && SystemClock.uptimeMillis() - started < HOME_MS) {
                    ui.postDelayed(this, 40)
                    return
                }
                // And a moment for the chat to settle around it.
                ui.postDelayed({
                    goingToSheet = false
                    openSheet()
                }, 120)
            }
        }, FIRST_LOOK_MS)
    }

    /** The sheet is on its way, so the round button needn't show itself over the keyboard first. */
    private var goingToSheet = false

    // ---- direct sending ----

    /**
     * Sends [s] into the chat the user just came from. Called as the sheet closes: once the chat
     * is back in front, switch to our keyboard, which finds the sticker in [Handoff] and sends it.
     */
    private fun send(s: Sticker, look: Handoff.Look?) {
        Handoff.put(
            s,
            currentKeyboard().takeIf { it.isNotEmpty() && !it.startsWith("$packageName/") },
            keyboardHeight,
            keepKeyboard = Prefs.sheetOpens(this) == Prefs.OPEN_TYPING,
            look = look,
        )
        val started = SystemClock.uptimeMillis()
        ui.postDelayed(object : Runnable {
            override fun run() {
                // Switch the moment the sheet has gone rather than after a fixed wait: less of a pause.
                if (SystemClock.uptimeMillis() - started < SETTLE_MS && FindActivity.showing) {
                    ui.postDelayed(this, 40)
                    return
                }
                val switched = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && softKeyboardController.switchToInputMethod(ourKeyboard)
                if (!switched) fallBackToClipboard() else bringUp(BRING_UP_TRIES)
            }
        }, FIRST_LOOK_MS)
        // If the keyboard never got its chance (the chat lost focus, say), don't leave it hanging.
        ui.postDelayed({ if (Handoff.waiting) fallBackToClipboard() }, GIVE_UP_MS)
    }

    /**
     * The sticker keyboard is selected and should come up in the chat by itself. Now and then
     * Android gives the chat its focus back a moment too late and leaves the keyboard down; then
     * tap the message box, as the user would.
     */
    private fun bringUp(tries: Int) {
        if (tries == 0) return
        ui.postDelayed({
            if (!currentKeyboard().startsWith("$packageName/")) return@postDelayed
            // Up isn't enough while the sticker still waits: it may be up with no box to put it in.
            if (screens().any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD } && !Handoff.waiting) return@postDelayed
            ask(::tapMessageBox)
            bringUp(tries - 1)
        }, REOPEN_AFTER_MS)
    }

    /** Where the user was typing when they asked for their stickers. */
    @Volatile
    private var messageBox: AccessibilityNodeInfo? = null

    private fun focusedBox(): AccessibilityNodeInfo? = try {
        findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }
    } catch (e: Exception) {
        null
    }

    private fun noteMessageBox() = ask { focusedBox()?.let { messageBox = it } }

    private fun tapMessageBox() {
        val box = focusedBox() ?: messageBox?.takeIf { b ->
            // Android can take the cursor out of the box while keyboards are being swapped. The box
            // the user came from will do, provided it is still there and its app still in front.
            try {
                b.refresh() && b.isEditable && b.isVisibleToUser && b.packageName == rootInActiveWindow?.packageName
            } catch (e: Exception) {
                false
            }
        } ?: return
        // For the sticker keyboard a tap there means "back to typing". This one doesn't.
        Handoff.ownTapAt = SystemClock.uptimeMillis()
        box.performAction(AccessibilityNodeInfo.ACTION_CLICK)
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
            if (currentKeyboard().startsWith("$packageName/")) {
                if (tries > 1) reopenKeyboard(tries - 1)
                return@postDelayed
            }
            val up = screens().any { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
            // Up, and with a box to type in, or none that is known of: all is well.
            ask { if (!up || messageBox != null && focusedBox() == null) tapMessageBox() }
        }, REOPEN_AFTER_MS)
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
                    app.stickerfind.ui.Languages.speaking(this).getString(if (ok) R.string.find_copied else R.string.sticker_unreadable),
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

    /** For timing the button on a phone: adb shell setprop log.tag.StickerButton DEBUG. Says which app and keyboard, nothing else. */
    private inline fun note(what: () -> String) {
        if (android.util.Log.isLoggable("StickerButton", android.util.Log.DEBUG)) android.util.Log.d("StickerButton", what())
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        private const val SETTLE_MS = 350L
        /** Between two looks at a keyboard that may still be moving. */
        private const val STEADY_MS = 50L
        private const val MAX_WAITS = 14
        private const val MAX_UNSURE = 6

        /** Gathers changes that arrive together into one look. */
        private const val SOON_MS = 16L
        private const val QUIET_MS = 250L
        private const val ARRIVALS = AccessibilityEvent.WINDOWS_CHANGE_ADDED or AccessibilityEvent.WINDOWS_CHANGE_FOCUSED or
            AccessibilityEvent.WINDOWS_CHANGE_ACTIVE
        private const val FIRST_LOOK_MS = 80L
        private const val WARM_EVERY_MS = 60_000L
        private const val KEYBOARDS_EVERY_MS = 60_000L
        private const val REOPEN_AFTER_MS = 450L

        /** The longest to wait for the user's keyboard before opening the sheet regardless. */
        private const val HOME_MS = 1_200L

        /** How many times to look whether the sticker keyboard has come up. */
        private const val BRING_UP_TRIES = 3
        private const val FIRST_SCREEN = 24
        private const val GIVE_UP_MS = 4_000L
        private const val HIDE_GRACE_MS = 180L
        private const val MOVE_MS = 240L
        private const val ARRIVE_MS = 160L
        private const val LEAVE_MS = 110L

        /** How far the button shrinks under a finger, and how small it is as it comes and goes. */
        private const val PRESSED = 0.88f
        private const val SMALL = 0.6f

        /** Room around the button in its window. */
        private const val PAD_DP = 8

        @Volatile
        private var instance: BubbleService? = null

        /** True while Android has the helper switched on and running. */
        val running: Boolean get() = instance != null

        /** Whether the last app to come forward was a chat app; panels and keyboards over it don't count. */
        val chatBehind: Boolean get() = instance?.let { it.lastApp in it.targets } == true

        /** Settings changed how the button should look: draw it again the next time it's due. */
        fun refresh() {
            val service = instance ?: return
            service.ui.post {
                service.hide(fade = false)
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
        fun sendDirectly(s: Sticker, look: Handoff.Look?): Boolean {
            val service = instance ?: return false
            service.ui.post { service.send(s, look) }
            return true
        }

        /** The sticker keyboard is giving way to the user's: open the search sheet once that one is up. */
        fun searchWhenHome() {
            val service = instance ?: return
            service.ui.post { service.openSheetWhenHome() }
        }
    }
}
