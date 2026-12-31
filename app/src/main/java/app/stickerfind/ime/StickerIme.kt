package app.stickerfind.ime

import android.annotation.SuppressLint
import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.SystemClock
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.stickerfind.Handoff
import app.stickerfind.Outbox
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.bubble.BubbleService
import app.stickerfind.data.Chip
import app.stickerfind.data.Chips
import app.stickerfind.data.Repo
import app.stickerfind.data.Sticker
import app.stickerfind.index.Indexer
import app.stickerfind.ui.Finder
import app.stickerfind.ui.Groups
import app.stickerfind.ui.Languages
import app.stickerfind.ui.MainActivity
import app.stickerfind.ui.PictureLookup
import app.stickerfind.ui.StickerDiff
import app.stickerfind.ui.Ui
import app.stickerfind.ui.spoken
import java.util.concurrent.Executors

/**
 * A keyboard whose only job is finding a sticker and dropping it into the chat. It has its own
 * small letter rows because a keyboard can't borrow another keyboard to type its search.
 */
class StickerIme : InputMethodService() {
    /** Android gives a keyboard the phone's language, whatever has been chosen for the app. */
    private val texts: Context get() = Languages.speaking(this)
    private var builtIn = ""

    private class Palette(
        val bg: Int,
        val key: Int,
        val keySpecial: Int,
        val keyPressed: Int,
        val text: Int,
        val dim: Int,
        val accent: Int,
        val onAccent: Int,
        val tile: Int,
    )

    private val ui = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()

    private val query = StringBuilder()
    private val tagBuf = StringBuilder()
    private var tagTarget: Sticker? = null
    private var lettersVisible = true
    private var chipId = Chips.ALL
    private var shownKey: String? = null

    /**
     * Where each sticker stands while the same search is on screen. Sending one makes it the most
     * recent, which would move it to the front and everything else along: with several to send,
     * the next tap would land on a different sticker than the one aimed at.
     */
    private val places = HashMap<Long, Int>()
    private var chipsShown: String? = null
    private var notice: String? = null
    private var handingOff = false
    private var windowUp = false
    private var waitingToReturn = false

    /**
     * Brought up by the helper, or left up after a sticker picked in the sheet: a visit in the place
     * of the user's own keyboard, which ends when they go back to typing or put the keyboard away.
     */
    private var visiting = false

    /** A person chosen in the sheet narrows the stickers here too, until something else is chosen. */
    private var only: Set<Long>? = null

    private lateinit var pictures: PictureLookup

    private var built = false
    private lateinit var pal: Palette
    private lateinit var barIcon: ImageView
    private lateinit var queryView: TextView
    private lateinit var countView: TextView
    private lateinit var saveBtn: ImageView
    private lateinit var toggleBtn: ImageView
    private lateinit var chipScroll: HorizontalScrollView
    private lateinit var chipRow: LinearLayout
    private lateinit var gridFrame: FrameLayout
    private lateinit var grid: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var letterRows: LinearLayout
    private var ownLetters = true
    private lateinit var spaceKey: TextView
    private lateinit var parkedBar: TextView
    private lateinit var keys: View
    private lateinit var cover: LinearLayout
    private lateinit var frame: Frame
    private lateinit var coverImage: ImageView
    private var bottomInset = 0

    private val adapter = ResultAdapter()
    private val repoListener: () -> Unit = { refresh() }
    private val clearNotice = Runnable {
        notice = null
        refresh()
    }

    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
        Repo.addListener(repoListener)
        pictures = PictureLookup(this) { refresh() }
        io.execute { Outbox.prune(this) }
    }

    override fun onDestroy() {
        Repo.removeListener(repoListener)
        ui.removeCallbacksAndMessages(null)
        io.shutdown()
        pictures.close()
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onWindowShown() {
        super.onWindowShown()
        windowUp = true
        // Up at last, so switching now leaves the user's keyboard up in the chat.
        if (waitingToReturn) {
            ui.removeCallbacks(switchBack)
            ui.post(switchBack)
        }
    }

    override fun onWindowHidden() {
        windowUp = false
        super.onWindowHidden()
        // Put away, so the next tap on a message box should bring up the keyboard the user types on.
        // A moment's grace: turning the phone takes the window down and puts it straight back.
        if (!handingOff && !waitingToReturn) ui.postDelayed(goHomeIfAway, AWAY_MS)
    }

    private val goHomeIfAway = Runnable { if (!windowUp && !handingOff && !waitingToReturn && !Handoff.waiting) goHome() }

    /** A tap on the message box means typing. */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onViewClicked(focusChanged: Boolean) {
        super.onViewClicked(focusChanged)
        val byHelper = SystemClock.uptimeMillis() - Handoff.ownTapAt < OWN_TAP_MS
        if (visiting && !handingOff && windowUp && !byHelper) goHomeToType()
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        takeHandoff(attribute)
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        // Another language has been chosen since these keys were made.
        if (built && builtIn != texts.getString(R.string.language_tag)) setInputView(onCreateInputView())
        // Android's own two buttons under the keys: dark on the light keyboard, light on the dark one.
        window?.window?.let {
            androidx.core.view.WindowInsetsControllerCompat(it, it.decorView).isAppearanceLightNavigationBars = resources.getBoolean(R.bool.light_system_bars)
        }
        // Here only to deliver a sticker picked in the sheet: no need to set the keyboard up.
        if (handingOff || takeHandoff(info) || Handoff.waiting) {
            showCover(true)
            return
        }
        if (Handoff.takeVisit()) beginVisit(null)
        showCover(false)
        if (visiting) {
            // The box may have changed under the visit, to one that takes no pictures: that one is for typing.
            if (EditorInfoCompat.getContentMimeTypes(info).isEmpty()) {
                goHome()
                return
            }
        } else if (!restarting) {
            lettersVisible = true
            if (built) applyLetterVisibility()
            only = null
            query.setLength(0)
            exitTagMode()
            // A box that can't take pictures (a search bar, a password) has no use for this
            // keyboard, so hand straight back to the regular one.
            if (EditorInfoCompat.getContentMimeTypes(info).isEmpty() && leave()) {
                Toast.makeText(this, texts.getString(R.string.ime_no_stickers), Toast.LENGTH_SHORT).show()
                return
            }
        }
        // The chat app may set its box up anew after every sticker; that is no reason to start over.
        if (!visiting || !windowUp) shownKey = null
        refresh()
        // Stickers that arrived since last time get indexed while the user is still looking.
        Indexer.kick(this)
    }

    // ---- view ----

    override fun onCreateInputView(): View {
        builtIn = texts.getString(R.string.language_tag)
        // The app's own colours, light or dark as the phone is, so the keyboard looks like part of it.
        pal = Palette(
            bg = getColor(R.color.ime_background),
            key = getColor(R.color.ime_key),
            keySpecial = getColor(R.color.ime_key_special),
            keyPressed = getColor(R.color.ime_key_pressed),
            text = getColor(R.color.ime_text),
            dim = getColor(R.color.ime_dim),
            accent = getColor(R.color.primary),
            onAccent = getColor(R.color.on_primary),
            tile = getColor(R.color.tile),
        )

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pal.bg)
        }
        root.addView(buildBar(), LinearLayout.LayoutParams(MATCH_PARENT, dp(BAR_DP)))

        // A sticker picked in the sheet without the helper waits here: one tap puts it in the chat.
        parkedBar = TextView(this).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(pal.onAccent)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setPadding(dp(12), 0, dp(12), 0)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(pal.accent)
            }
            visibility = View.GONE
            setOnClickListener { sendParked() }
        }

        chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), 0, dp(6), 0)
        }
        chipScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(chipRow, FrameLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT))
        }
        // The send bar for a parked sticker takes the chip row's place, so the keyboard keeps its height.
        val chipSlot = FrameLayout(this)
        chipSlot.addView(chipScroll, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        chipSlot.addView(
            parkedBar,
            FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT).apply { setMargins(dp(6), dp(3), dp(6), dp(3)) },
        )
        root.addView(chipSlot, LinearLayout.LayoutParams(MATCH_PARENT, dp(CHIPS_DP)))

        gridFrame = FrameLayout(this)
        grid = RecyclerView(this).apply {
            adapter = this@StickerIme.adapter
            overScrollMode = View.OVER_SCROLL_NEVER
            itemAnimator = null
        }
        emptyView = TextView(this).apply {
            gravity = Gravity.CENTER
            setTextColor(pal.dim)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(24), 0, dp(24), 0)
            setOnClickListener { openApp() }
        }
        gridFrame.addView(grid, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        gridFrame.addView(emptyView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        root.addView(gridFrame, LinearLayout.LayoutParams(MATCH_PARENT, dp(GRID_DP)))

        root.addView(buildKeys(), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // While a sticker picked in the sheet is being delivered, the keys give way to a plain panel
        // the height of the user's own keyboard, so the swap there and back barely shows.
        coverImage = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        cover = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            addView(coverImage, LinearLayout.LayoutParams(dp(84), dp(84)))
            addView(
                TextView(context).apply {
                    text = texts.getString(R.string.sending)
                    setTextColor(pal.dim)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    gravity = Gravity.CENTER
                    setPadding(0, dp(8), 0, 0)
                },
            )
        }
        keys = root
        frame = Frame(this).apply {
            setBackgroundColor(pal.bg)
            addView(root, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(cover, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }

        // Keep the bottom row clear of the gesture bar.
        ViewCompat.setOnApplyWindowInsetsListener(frame) { v, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            v.setPadding(0, 0, 0, bottom)
            if (bottom != bottomInset) {
                bottomInset = bottom
                // Only known once the window is up, and the grid's height counts on it.
                if (built) v.post { applyLetterVisibility() }
            }
            insets
        }

        built = true
        applyLetterVisibility()
        shownKey = null
        chipsShown = null
        refresh()
        showCover(handingOff || Handoff.waiting)
        return FrameLayout(this).apply {
            addView(frame, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
        }
    }

    // ---- the window ----
    //
    // As tall as the screen, with the keyboard at the bottom of it and the rest see-through, the way
    // Gboard and Android's own keyboard have theirs. Going from such a window to one only as tall as
    // its keyboard, Android at times keeps the first one's place and leaves the second at the top of
    // the screen.

    override fun setInputView(view: View) {
        super.setInputView(view)
        view.layoutParams = view.layoutParams.apply { height = MATCH_PARENT }
        window.window?.findViewById<View>(android.R.id.inputArea)?.let { area ->
            area.layoutParams = area.layoutParams.apply { height = MATCH_PARENT }
        }
    }

    override fun onConfigureWindow(win: Window, isFullscreen: Boolean, isCandidatesOnly: Boolean) {
        win.setLayout(MATCH_PARENT, MATCH_PARENT)
    }

    /** Which part of the window is keyboard. Everything above it belongs to the chat, touches included. */
    override fun onComputeInsets(out: Insets) {
        super.onComputeInsets(out)
        if (!built || !frame.isShown || frame.height == 0) return
        val at = IntArray(2)
        frame.getLocationInWindow(at)
        out.contentTopInsets = at[1]
        out.visibleTopInsets = at[1]
        out.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        out.touchableRegion.set(at[0], at[1], at[0] + frame.width, at[1] + frame.height)
    }

    /**
     * The whole keyboard at a set height, whatever is inside. While it stands in for the user's own
     * keyboard its window must never change size: Android only moves a keyboard's window once it has
     * drawn at its new size, and one that changed just as it came up was left at the top of the screen.
     */
    private class Frame(ctx: Context) : FrameLayout(ctx) {
        /** In pixels, the strip along the bottom included; 0 leaves it to what is inside. */
        var fixed = 0
            set(value) {
                if (field == value) return
                field = value
                requestLayout()
            }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val most = MeasureSpec.getSize(heightMeasureSpec)
            val height = if (fixed in 1..most) MeasureSpec.makeMeasureSpec(fixed, MeasureSpec.EXACTLY) else heightMeasureSpec
            super.onMeasure(widthMeasureSpec, height)
        }
    }

    /** How tall to be in place of the user's keyboard, or 0 when this keyboard is there in its own right. */
    private fun standInHeight(): Int {
        val here = visiting || handingOff || Handoff.waiting
        if (!here || lettersVisible && visiting || tagTarget != null || Handoff.keyboardHeight <= 0) return 0
        return Handoff.keyboardHeight.coerceIn(dp(ROWS_DP + GRID_DP + STRIP_DP), dp(ROWS_DP + MAX_GRID_DP + STRIP_DP))
    }

    private fun showCover(on: Boolean) {
        if (!built) return
        frame.fixed = standInHeight()
        keys.visibility = if (on) View.GONE else View.VISIBLE
        cover.visibility = if (on) View.VISIBLE else View.GONE
        if (!on) {
            coverImage.setImageDrawable(null)
            return
        }
        cover.minimumHeight = dp(BAR_DP + CHIPS_DP + GRID_DP + KEY_DP * 4 + 6)
    }

    private fun buildBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, dp(4), 0)
        }
        barIcon = ImageView(this).apply { setColorFilter(pal.dim) }
        bar.addView(barIcon, LinearLayout.LayoutParams(dp(20), dp(20)))

        queryView = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.START
            setPadding(dp(10), 0, dp(8), 0)
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { searchTapped() }
        }
        bar.addView(queryView, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))

        countView = TextView(this).apply {
            setTextColor(pal.dim)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(4), 0, dp(4), 0)
        }
        bar.addView(countView, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))

        saveBtn = barButton(R.drawable.ic_check, texts.getString(R.string.ime_save_tags)) { saveTags() }.apply {
            setColorFilter(pal.accent)
            visibility = View.GONE
        }
        bar.addView(saveBtn, LinearLayout.LayoutParams(dp(44), MATCH_PARENT))

        toggleBtn = barButton(R.drawable.ic_expand_more, texts.getString(R.string.ime_more)) {
            if (tagTarget != null) {
                exitTagMode()
                refresh()
            } else {
                lettersVisible = !lettersVisible
                applyLetterVisibility()
                refresh()
            }
        }
        bar.addView(toggleBtn, LinearLayout.LayoutParams(dp(44), MATCH_PARENT))
        return bar
    }

    private fun barButton(icon: Int, label: String, onClick: () -> Unit) = ImageView(this).apply {
        setImageResource(icon)
        setColorFilter(pal.text)
        scaleType = ImageView.ScaleType.CENTER
        contentDescription = label
        background = ripple()
        setOnClickListener { onClick() }
    }

    private fun buildKeys(): View {
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(3), dp(2), dp(3), dp(4))
        }
        letterRows = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // Letters stand in the same places on every keyboard, in Arabic too.
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        layLetters()
        column.addView(letterRows)

        column.addView(
            keyRow().apply {
                addView(
                    iconKey(R.drawable.ic_keyboard, texts.getString(R.string.ime_home)) { backToKeyboard() }.apply {
                        setOnLongClickListener {
                            imm().showInputMethodPicker()
                            true
                        }
                    },
                    weight(2f),
                )
                val own = OWN_LETTERS[builtIn]
                if (own != null) {
                    addView(
                        textKey(if (ownLetters) LATIN_NAME else own.name, special = true) {}.apply {
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                            setOnClickListener {
                                it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                ownLetters = !ownLetters
                                text = if (ownLetters) LATIN_NAME else own.name
                                layLetters()
                            }
                        },
                        weight(1.5f),
                    )
                }
                addView(
                    textKey(texts.getString(R.string.ime_space), special = false) { if (standingIn()) backToKeyboard() else type(' ') }.apply {
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        setTextColor(pal.dim)
                        spaceKey = this
                    },
                    weight(if (own == null) 6f else 4.5f),
                )
                addView(iconKey(R.drawable.ic_close, texts.getString(R.string.clear_search)) { clearInput() }, weight(2f))
            },
        )
        return column
    }

    /** The letters of the app's language, or Latin ones, which is also how most people type Hindi, Marathi or Urdu. */
    private fun layLetters() {
        letterRows.removeAllViews()
        val rows = OWN_LETTERS[builtIn]?.takeIf { ownLetters }?.rows ?: LATIN
        val across = rows.maxOf { it.length }.toFloat()
        rows.forEachIndexed { i, letters ->
            val last = i == rows.lastIndex
            val spare = across - letters.length - if (last) BACKSPACE_WIDE else 0f
            letterRows.addView(
                keyRow().apply {
                    fun gap(w: Float) = if (w > 0) addView(View(context), weight(w)) else Unit
                    gap(if (last) spare else spare / 2)
                    letters.forEach { addView(letterKey(it), weight(1f)) }
                    if (last) addView(backspaceKey(), weight(BACKSPACE_WIDE)) else gap(spare / 2)
                },
            )
        }
    }

    private fun keyRow() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(KEY_DP))
    }

    private fun weight(w: Float) = LinearLayout.LayoutParams(0, MATCH_PARENT, w).apply {
        setMargins(dp(2), dp(3), dp(2), dp(3))
    }

    private fun letterKey(ch: Char) = textKey(ch.toString(), special = false) { type(ch) }

    private fun textKey(label: String, special: Boolean, onTap: () -> Unit) = TextView(this).apply {
        text = label
        gravity = Gravity.CENTER
        setTextColor(pal.text)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
        typeface = Typeface.DEFAULT
        background = keyBackground(special)
        isHapticFeedbackEnabled = true
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onTap()
        }
    }

    private fun iconKey(icon: Int, label: String, onTap: () -> Unit) = ImageView(this).apply {
        setImageResource(icon)
        setColorFilter(pal.text)
        scaleType = ImageView.ScaleType.CENTER
        contentDescription = label
        background = keyBackground(special = true)
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onTap()
        }
    }

    /** Deletes once on press, then keeps deleting while held. */
    @SuppressLint("ClickableViewAccessibility")
    private fun backspaceKey(): View {
        val key = iconKey(R.drawable.ic_backspace, texts.getString(R.string.use_delete)) {}
        val repeat = object : Runnable {
            override fun run() {
                backspace()
                ui.postDelayed(this, 60)
            }
        }
        key.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    backspace()
                    ui.postDelayed(repeat, 400)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    ui.removeCallbacks(repeat)
                }
            }
            true
        }
        return key
    }

    private fun keyBackground(special: Boolean): Drawable {
        fun shape(color: Int) = GradientDrawable().apply {
            cornerRadius = dp(8).toFloat()
            setColor(color)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(pal.keyPressed))
            addState(intArrayOf(), shape(if (special) pal.keySpecial else pal.key))
        }
    }

    private fun ripple(): Drawable? {
        val out = TypedValue()
        return if (theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, out, true)) {
            getDrawable(out.resourceId)
        } else {
            null
        }
    }

    /** Hiding the letters trades them for a third row of stickers; the keyboard keeps its height. */
    private fun applyLetterVisibility() {
        val show = lettersVisible || tagTarget != null
        letterRows.visibility = if (show) View.VISIBLE else View.GONE
        // Nothing to put a space in while the letters are away, so the wide key is the way back.
        spaceKey.text = if (standingIn()) texts.getString(R.string.ime_back) else texts.getString(R.string.ime_space)
        spaceKey.setTextColor(if (standingIn()) pal.text else pal.dim)
        // On a visit it stands in for the user's keyboard at the same height, so the chat doesn't jump.
        frame.fixed = standInHeight()
        val asTall = if (visiting && frame.fixed > 0) frame.fixed - bottomInset - dp(ROWS_DP) else 0
        val height = if (asTall > 0) asTall else dp(GRID_DP) + if (show) 0 else dp(KEY_DP) * 3
        val rows = if (show || height < dp(MIN_CELL_DP) * 3) 2 else 3
        if (gridFrame.layoutParams.height != height) {
            gridFrame.layoutParams = gridFrame.layoutParams.apply { this.height = height }
        }
        // Change the span in place rather than swapping the layout manager, so the grid keeps its scroll.
        val manager = grid.layoutManager as? GridLayoutManager
        if (manager == null) {
            grid.layoutManager = GridLayoutManager(this, rows, RecyclerView.HORIZONTAL, false)
        } else if (manager.spanCount != rows) {
            manager.spanCount = rows
        }
        val cell = height / rows
        if (adapter.cell != cell) {
            adapter.cell = cell
            adapter.notifyItemRangeChanged(0, adapter.itemCount)
        }
    }

    // ---- typing ----

    private fun buffer() = if (tagTarget != null) tagBuf else query

    private fun type(ch: Char) {
        val b = buffer()
        if (ch == ' ' && (b.isEmpty() || b.last() == ' ')) return
        if (tagTarget == null) only = null
        b.append(ch)
        refresh()
    }

    private fun backspace() {
        val b = buffer()
        if (b.isEmpty()) return
        b.setLength(b.length - 1)
        refresh()
    }

    private fun clearInput() {
        if (tagTarget == null) only = null
        // Nothing left to clear but the stickers waiting to be sent: not here, then.
        if (buffer().isEmpty() && tagTarget == null) Handoff.unpark()
        buffer().setLength(0)
        refresh()
    }

    private fun backToKeyboard() {
        val done = if (visiting) goHomeToType() else goHome()
        if (!done) imm().showInputMethodPicker()
    }

    // ---- visits ----

    /** Settles in where the user's keyboard was, showing what the sheet was showing if it came from there. */
    private fun beginVisit(look: Handoff.Look?) {
        visiting = true
        exitTagMode()
        query.setLength(0)
        query.append(look?.query.orEmpty())
        chipId = look?.chipId ?: Chips.ALL
        only = look?.only
        lettersVisible = false
        shownKey = null
        if (built) {
            applyLetterVisibility()
            refresh()
        }
    }

    /** Ends a visit: back to the very keyboard the user came from. */
    /** Here on a visit, in place of the user's keyboard, with the letters put away. */
    private fun standingIn() = visiting && !lettersVisible && tagTarget == null

    /** Back to the user's keyboard to type something, so it has to come up. */
    private fun goHomeToType(): Boolean {
        if (!goHome()) return false
        BubbleService.keyboardReturned()
        return true
    }

    private fun goHome(): Boolean {
        val back = Handoff.returnTo.takeIf { visiting }
        visiting = false
        if (back != null && imm().enabledInputMethodList.any { it.id == back }) {
            switchInputMethod(back)
            return true
        }
        return leave()
    }

    /** The search bar: typed with the user's own keyboard where the helper can arrange it, else with the letters here. */
    private fun searchTapped() {
        if (tagTarget != null || lettersVisible) return
        if (visiting && BubbleService.running) {
            goHome()
            BubbleService.searchWhenHome()
            return
        }
        lettersVisible = true
        applyLetterVisibility()
        refresh()
    }

    /** Back to the keyboard the user came from; if Android has no record of one, any other typing keyboard. */
    private fun leave(): Boolean {
        if (switchToPreviousInputMethod()) return true
        val others = imm().enabledInputMethodList.filter { it.packageName != packageName }
        // Voice typing is enabled alongside real keyboards and declares no keyboard layouts, so
        // take one that does before settling for anything else.
        val other = others.firstOrNull { ime ->
            imm().getEnabledInputMethodSubtypeList(ime, true).any { it.mode == "keyboard" }
        } ?: others.firstOrNull() ?: return false
        switchInputMethod(other.id)
        return true
    }

    private fun imm() = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

    // ---- tagging ----

    private fun enterTagMode(s: Sticker) {
        tagTarget = s
        tagBuf.setLength(0)
        if (s.tags.isNotEmpty()) tagBuf.append(s.tags).append(' ')
        applyLetterVisibility()
        refresh()
    }

    private fun exitTagMode() {
        if (tagTarget == null) return
        tagTarget = null
        tagBuf.setLength(0)
        if (built) applyLetterVisibility()
    }

    private fun saveTags() {
        val target = tagTarget ?: return
        val tags = tagBuf.toString()
        exitTagMode()
        Repo.setTags(listOf(target.id), tags) // reloads, which refreshes this view
    }

    // ---- results ----

    private fun refresh() {
        if (!built) return
        val target = tagTarget
        val q = query.toString().trim()
        val chips = Groups.chips(texts, extras = false)
        var chip = chips.firstOrNull { it.id == chipId } ?: chips.first().also { chipId = it.id }
        // Word matches show at once; look-alikes join them a moment after typing stops.
        val vector = if (target == null) pictures.get(q) else null
        fun find(within: Chip): List<Sticker> {
            var pool = if (within.id == Chips.ALL) Repo.all else Repo.all.filter(within.matches)
            only?.let { ids -> pool = pool.filter { it.id in ids } }
            return Finder.find(this, pool, q, vector)
        }
        var results = if (target != null) listOf(target) else find(chip)
        if (target == null && results.isEmpty() && q.isNotEmpty() && chip.id != Chips.ALL) {
            // Nothing in the chosen group: a search is more useful across everything than empty.
            val everywhere = find(chips.first())
            if (everywhere.isNotEmpty()) {
                chip = chips.first()
                chipId = chip.id
                results = everywhere
            }
        }
        val key = "$q|${chip.id}|${only?.hashCode()}"
        val sameAsBefore = key == shownKey
        if (target == null) {
            if (sameAsBefore) results = results.sortedBy { places[it.id] ?: Int.MAX_VALUE }
            places.clear()
            results.forEachIndexed { i, s -> places[s.id] = i }
        }
        adapter.submit(results)
        if (target == null && !sameAsBefore) {
            grid.scrollToPosition(0)
            shownKey = key
        }
        renderChips(chips, chip, target != null)

        if (target != null) {
            barIcon.setImageResource(R.drawable.ic_tag)
            queryView.text = withCursor(texts.getString(R.string.ime_tag, tagBuf))
            queryView.setTextColor(pal.text)
            countView.visibility = View.GONE
            saveBtn.visibility = View.VISIBLE
            toggleBtn.setImageResource(R.drawable.ic_close)
            toggleBtn.contentDescription = texts.getString(R.string.cancel)
        } else {
            barIcon.setImageResource(R.drawable.ic_search)
            if (query.isEmpty()) {
                queryView.text = texts.getString(R.string.search_hint)
                queryView.setTextColor(pal.dim)
            } else {
                queryView.text = withCursor(query.toString())
                queryView.setTextColor(pal.text)
            }
            countView.visibility = View.VISIBLE
            countView.text = notice ?: results.size.toString()
            countView.setTextColor(if (notice != null) pal.accent else pal.dim)
            saveBtn.visibility = View.GONE
            toggleBtn.setImageResource(if (lettersVisible) R.drawable.ic_expand_more else R.drawable.ic_expand_less)
            toggleBtn.contentDescription = texts.getString(if (lettersVisible) R.string.ime_more else R.string.ime_letters)
        }

        val parked = if (target == null) Handoff.parked() else emptyList()
        parkedBar.visibility = if (parked.isEmpty()) View.GONE else View.VISIBLE
        if (parked.size == 1) {
            val name = parked[0].text.ifBlank { parked[0].tags.ifBlank { texts.getString(R.string.send_parked_hint) } }
            parkedBar.text = texts.getString(R.string.send_parked, name.take(40))
        } else if (parked.isNotEmpty()) {
            parkedBar.text = texts.getString(R.string.send_parked_many, parked.size)
        }

        val message = when {
            results.isNotEmpty() -> null
            Prefs.treeUri(this) == null -> texts.getString(R.string.empty_choose_folder)
            Repo.all.isEmpty() -> texts.getString(R.string.empty_not_read)
            q.isEmpty() -> texts.getString(R.string.empty_group_named, chip.label)
            pictures.looking(q) -> texts.getString(R.string.looking_title)
            else -> texts.getString(R.string.empty_search_title, q)
        }
        emptyView.text = message
        emptyView.visibility = if (message == null) View.GONE else View.VISIBLE
        // Only the two setup messages lead anywhere.
        emptyView.isClickable = Repo.all.isEmpty()
    }

    private fun renderChips(chips: List<Chip>, selected: Chip, disabled: Boolean) {
        chipScroll.alpha = if (disabled) 0.4f else 1f
        val signature = chips.joinToString("|") { it.id } + ">" + selected.id + ">" + disabled
        if (signature == chipsShown) return
        chipsShown = signature
        chipRow.removeAllViews()
        for (chip in chips) {
            val on = chip.id == selected.id
            val view = TextView(this).apply {
                text = chip.label
                gravity = Gravity.CENTER
                maxLines = 1
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(if (on) pal.onAccent else pal.text)
                setPadding(dp(12), 0, dp(12), 0)
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(if (on) pal.accent else pal.keySpecial)
                }
                if (!disabled) {
                    setOnClickListener {
                        only = null
                        chipId = if (on) Chips.ALL else chip.id
                        refresh()
                    }
                }
            }
            chipRow.addView(
                view,
                LinearLayout.LayoutParams(WRAP_CONTENT, dp(28)).apply { setMargins(dp(3), 0, dp(3), 0) },
            )
        }
    }

    private fun withCursor(s: String): CharSequence = SpannableString("$s|").apply {
        setSpan(ForegroundColorSpan(pal.accent), length - 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun flash(message: String) {
        notice = message
        ui.removeCallbacks(clearNotice)
        ui.postDelayed(clearNotice, 1500)
        refresh()
    }

    private fun openApp() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private inner class ResultAdapter : RecyclerView.Adapter<ResultAdapter.Holder>() {
        var cell = 0
        private var items: List<Sticker> = emptyList()

        inner class Holder(val cellView: FrameLayout, val image: ImageView, val sound: ImageView) : RecyclerView.ViewHolder(cellView)

        fun submit(list: List<Sticker>) {
            // Rebinding restarts every animation, so leave the grid alone when nothing changed.
            if (list == items) return
            val old = items
            items = list
            StickerDiff.apply(old, list, this)
        }

        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val frame = FrameLayout(this@StickerIme).apply { layoutParams = RecyclerView.LayoutParams(cell, MATCH_PARENT) }
            val image = ImageView(this@StickerIme).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(7), dp(7), dp(7), dp(7))
                // A mid-tone tile, so white lettering shows up as well as black does.
                background = InsetDrawable(
                    GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        setColor(pal.tile)
                    },
                    dp(3),
                )
                foreground = ripple()
            }
            frame.addView(image, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            val sound = Ui.soundBadge(this@StickerIme)
            frame.addView(sound, Ui.soundBadgeParams(this@StickerIme))
            return Holder(frame, image, sound)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val s = items[position]
            holder.cellView.layoutParams = holder.cellView.layoutParams.apply { width = cell }
            holder.image.contentDescription = s.spoken(texts)
            holder.sound.visibility = if (s.hasSound) View.VISIBLE else View.GONE
            Thumbs.into(holder.image, s.uri, cell, s.animated)
            holder.image.setOnClickListener { if (tagTarget == null) send(s) }
            holder.image.setOnLongClickListener {
                if (tagTarget == null) enterTagMode(s)
                true
            }
        }
    }

    // ---- sending ----

    /**
     * [handingOff] means the sticker was picked in the sheet and this keyboard was switched in
     * just to deliver it: send without any show, then give the user's keyboard straight back.
     */
    /** [then] hears whether it went in; without one, this is a single sticker and the user is told here. */
    private fun send(s: Sticker, handingOff: Boolean = false, then: ((Boolean) -> Unit)? = null) {
        val info = currentInputEditorInfo
        if (info == null) {
            if (handingOff) giveUp(s)
            return
        }
        val accepted = EditorInfoCompat.getContentMimeTypes(info)
        // Fitting an animation to WhatsApp's rules takes a moment the first time.
        if (s.animated && !handingOff) flash(texts.getString(R.string.ime_preparing))
        io.execute {
            val parcel = try {
                Outbox.prepare(this, s, accepted, info.packageName)
            } catch (e: Exception) {
                null
            }
            val file = when {
                parcel == null -> ""
                // Both, when a fitted copy went instead: the difference is what explains a surprise.
                parcel.note.startsWith("original file") -> "${parcel.note}: ${Outbox.describe(parcel.file)}"
                else -> "${parcel.note}: ${Outbox.describe(parcel.file)}. The original was ${Outbox.describe(this, s)}"
            }
            ui.post {
                val done = parcel != null && commit(parcel, s.name)
                when {
                    done && parcel != null -> sent(s, info, accepted, parcel.mime, file, handingOff, last = then == null)
                    handingOff -> giveUp(s)
                    else -> flash(texts.getString(R.string.ime_failed))
                }
                then?.invoke(done)
            }
        }
    }

    private fun commit(parcel: Outbox.Parcel, label: String): Boolean {
        val info = currentInputEditorInfo ?: return false
        val ic = currentInputConnection ?: return false
        return InputConnectionCompat.commitContent(
            ic,
            info,
            InputContentInfoCompat(parcel.uri, ClipDescription(label, arrayOf(parcel.mime)), null),
            InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,
            null,
        )
    }

    private fun sendParked() {
        val all = Handoff.parked()
        if (all.isEmpty()) return
        Handoff.unpark()
        refresh()
        sendInTurn(all, 0)
    }

    /**
     * One after the other, a moment apart. Stops the instant the user puts the keyboard away or goes
     * elsewhere: the rest were meant for the chat that was open when they tapped.
     */
    private fun sendInTurn(all: List<Sticker>, at: Int) {
        if (!windowUp || at >= all.size) return
        val box = currentInputEditorInfo?.let { it.packageName to it.fieldId }
        send(all[at]) { done ->
            if (!done) return@send
            if (at + 1 < all.size) {
                flash(texts.getString(R.string.sent_some, at + 1, all.size))
                ui.postDelayed({
                    if (currentInputEditorInfo?.let { it.packageName to it.fieldId } == box) sendInTurn(all, at + 1)
                }, IN_TURN_MS)
            } else {
                flash(texts.getString(R.string.sent_all))
                if (!Prefs.stayOpen(this)) ui.postDelayed({ goHome() }, 400)
            }
        }
    }

    private fun sent(s: Sticker, info: EditorInfo, accepted: Array<String>, mime: String, file: String, handingOff: Boolean, last: Boolean) {
        Repo.markUsed(s.id)
        Handoff.sent(s)
        // Kept so that "it arrived frozen" can be diagnosed from the settings screen.
        Prefs.setLastSend(
            this,
            "${if (s.animated) "Animated" else "Still"} sticker to ${info.packageName} as $mime. " +
                "Sent ${if (file.isEmpty()) "as it was" else file}. That box accepts: ${accepted.joinToString(", ")}.",
        )
        if (handingOff) {
            if (Prefs.stayOpen(this)) stay() else returnKeyboard()
            return
        }
        if (!last) return
        flash(texts.getString(R.string.sent_all))
        if (!Prefs.stayOpen(this)) ui.postDelayed({ goHome() }, 400)
    }

    // ---- hand-offs from the sticker sheet ----

    /**
     * If a sticker is waiting in [Handoff] and [info] is a box that can take it, sends it. The
     * sheet's own search box takes no pictures, so a hand-off simply waits there until the chat's
     * message box is back in focus.
     */
    private fun takeHandoff(info: EditorInfo?): Boolean {
        if (info == null || !Handoff.waiting) return false
        if (EditorInfoCompat.getContentMimeTypes(info).isEmpty()) return false
        val s = Handoff.take() ?: return false
        handingOff = true
        // The sheet took the keyboard down as it closed. Coming up now, while the sticker is
        // prepared, means the user's keyboard takes over already up instead of staying down.
        if (Handoff.keepKeyboard && !windowUp) requestShowSelf(0)
        showCover(true)
        if (built) Thumbs.into(coverImage, s.uri, dp(84))
        send(s, handingOff = true)
        return true
    }

    /** The direct route didn't work out: leave the sticker on the clipboard so nothing is lost. */
    private fun giveUp(s: Sticker) {
        io.execute {
            val ok = try {
                Outbox.copy(this, s)
                true
            } catch (e: Exception) {
                false
            }
            ui.post {
                Toast.makeText(this, texts.getString(if (ok) R.string.find_copied else R.string.sticker_unreadable), Toast.LENGTH_SHORT).show()
                returnKeyboard()
            }
        }
    }

    /** The first sticker is in. Rather than handing the keyboard back, show the stickers, ready for another tap. */
    private fun stay() {
        handingOff = false
        beginVisit(Handoff.look)
        showCover(false)
        if (!windowUp) requestShowSelf(0)
        flash(texts.getString(R.string.sent_all))
    }

    private fun returnKeyboard() {
        handingOff = false
        // Put the keys back only once the user's keyboard has taken over, so they never flash up.
        ui.postDelayed({ if (!handingOff && !Handoff.waiting) showCover(false) }, 600)
        // Android keeps a keyboard up or down as it switches, so switch once this one is showing.
        if (Handoff.keepKeyboard && !windowUp) {
            waitingToReturn = true
            ui.postDelayed(switchBack, SHOW_WAIT_MS)
            return
        }
        switchBack.run()
    }

    private val switchBack = Runnable {
        waitingToReturn = false
        val back = Handoff.returnTo
        if (back != null && imm().enabledInputMethodList.any { it.id == back }) switchInputMethod(back) else leave()
        // Should the chat still end up without a keyboard, the helper taps its message box.
        if (Handoff.keepKeyboard) BubbleService.keyboardReturned()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()

    private companion object {
        /** How long after the helper's own tap on the message box one is still taken to be that tap. */
        const val OWN_TAP_MS = 700L

        /** Between stickers sent in one go, so the chat shows them in the order they were picked. */
        const val IN_TURN_MS = 450L

        const val BAR_DP = 42
        const val CHIPS_DP = 34
        const val GRID_DP = 140
        const val KEY_DP = 44

        /** Everything but the grid: the search bar, the groups and the bottom row. */
        /** Three rows of letters each, with what the key that brings them back says. */
        class Letters(val name: String, val rows: List<String>)

        const val LATIN_NAME = "ABC"
        val LATIN = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        const val BACKSPACE_WIDE = 1.5f
        val OWN_LETTERS = mapOf(
            "ru" to Letters("АБВ", listOf("йцукенгшщзхъ", "фывапролджэ", "ячсмитьбю")),
            "ar" to Letters("أبج", listOf("ضصثقفغعهخحجد", "شسيبلاتنمكط", "ئءؤرىةوزظذ")),
        )

        const val ROWS_DP = BAR_DP + CHIPS_DP + KEY_DP + 6

        /** The most Android's own strip along the bottom takes. */
        const val STRIP_DP = 48
        const val SHOW_WAIT_MS = 700L
        const val AWAY_MS = 300L
        const val MAX_GRID_DP = 320
        const val MIN_CELL_DP = 72
    }
}
