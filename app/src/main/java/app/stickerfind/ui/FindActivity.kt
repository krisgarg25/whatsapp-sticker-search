package app.stickerfind.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.stickerfind.Handoff
import app.stickerfind.Outbox
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.bubble.BubbleService
import app.stickerfind.data.Chips
import app.stickerfind.data.Repo
import app.stickerfind.data.Search
import app.stickerfind.data.Semantic
import app.stickerfind.data.Sticker
import app.stickerfind.index.Indexer
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.color.MaterialColors
import java.util.concurrent.Executors

/**
 * "Find sticker" in the menu that appears when text is selected. Type a word in any chat with any
 * keyboard, select it, pick this, and a sheet of matching stickers slides up. Needs no permissions.
 *
 * The menu can only hand text back to the chat box. With the helper on, the chosen sticker is
 * sent into the chat as the sheet closes; without it, the sticker goes on the clipboard and the
 * typed word is removed, ready for a paste.
 */
class FindActivity : AppCompatActivity() {

    private val ui = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var pictures: PictureLookup
    private lateinit var search: EditText
    private lateinit var clear: ImageView
    private lateinit var chipRow: LinearLayout
    private lateinit var sheet: BottomSheetDialog
    private lateinit var empty: TextView
    private lateinit var column: LinearLayout
    private lateinit var gridFrame: FrameLayout
    private val adapter = SheetAdapter()
    private lateinit var faces: RecyclerView
    private val faceStrip = FaceStrip { card ->
        personKey = if (personKey == card.key) null else card.key
        render()
    }
    private var personKey: String? = null
    private var showFaces = true

    private var chipId = Chips.ALL
    private var chipsShown: String? = null
    private var readOnly = true
    private var thumbPx = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(this)
        showing = true
        toWhatsApp = intent.action == ACTION_ANYWHERE && Setup.keyboardOn(this) && !(BubbleService.canSendDirectly(this) && BubbleService.chatBehind)
        // Background work stands aside while the sheet is up, so it opens and scrolls smoothly.
        Outbox.holdBackground(true)
        thumbPx = dp(Prefs.sheetCellDp(this) + 4)
        showFaces = Prefs.facesInSheet(this)
        pictures = PictureLookup(this) { render() }

        val selected = (
            intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)
                ?: intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
            )?.toString().orEmpty().trim().take(80)
        // Only a selection in an editable box can be replaced; a shared or read-only one can't.
        readOnly = intent.action != Intent.ACTION_PROCESS_TEXT ||
            intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)

        // A word that names a group or a person opens that group; "all" opens everything.
        val chips = Chips.build(Repo.all, Repo.people, extras = false)
        val shortcut = Chips.forWord(selected, chips)
        if (shortcut != null) chipId = shortcut.id

        val typing = Prefs.sheetOpens(this) == Prefs.OPEN_TYPING
        sheet = BottomSheetDialog(this)
        sheet.setContentView(buildContent(if (shortcut != null) "" else selected))
        sheet.behavior.skipCollapsed = true
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.setOnDismissListener { finish() }
        sheet.window?.let { w ->
            // The chat stays readable behind the sheet rather than going dark.
            w.setDimAmount(0.12f)
            // Opened to type: the keyboard the user already had up stays up, so nothing slides away and back.
            w.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    if (typing) WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE else WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN,
            )
        }
        if (typing) search.requestFocus()
        // Filled in before it appears, so it slides up complete.
        render()
        sheet.show()
        column.viewTreeObserver.addOnGlobalLayoutListener { fitGrid() }
        if (Prefs.playInLists(this)) ui.postDelayed({ adapter.playing = true }, SETTLE_MS)
        // Stickers that arrived since last time get picked up once the sheet is on screen.
        ui.postDelayed({ Indexer.kick(applicationContext) }, 2 * SETTLE_MS)
    }

    /**
     * Gives the stickers whatever height is left between the top of the screen and the keyboard,
     * up to a comfortable most, so the sheet is never taller than the room it has.
     */
    private fun fitGrid() {
        val decor = sheet.window?.decorView ?: return
        val insets = ViewCompat.getRootWindowInsets(decor) ?: return
        val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val rest = column.height - gridFrame.height
        val room = decor.height - maxOf(keyboard, bars.bottom) - bars.top - rest - dp(24)
        // With the keyboard up the sheet stays compact, two rows or so, so the chat is still in view above it.
        val most = if (keyboard > bars.bottom) TYPING_GRID_DP else MAX_GRID_DP
        val wanted = room.coerceIn(dp(MIN_GRID_DP), dp(most))
        if (kotlin.math.abs(wanted - gridFrame.layoutParams.height) > dp(2)) {
            gridFrame.layoutParams = gridFrame.layoutParams.apply { height = wanted }
        }
    }

    override fun onDestroy() {
        if (sheet.isShowing) {
            sheet.setOnDismissListener(null)
            sheet.dismiss()
        }
        ui.removeCallbacksAndMessages(null)
        showing = false
        Outbox.holdBackground(false)
        pictures.close()
        io.shutdown()
        super.onDestroy()
    }

    private fun buildContent(initial: String): View {
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(12), dp(8))
        }
        column.addView(BottomSheetDragHandleView(this), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val dim = MaterialColors.getColorStateListOrNull(this, com.google.android.material.R.attr.colorOnSurfaceVariant)
        search = EditText(this).apply {
            setHint(R.string.find_hint)
            setHintTextColor(dim)
            setText(initial)
            setSelection(text.length)
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            textSize = 16f
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0)
            compoundDrawablePadding = dp(12)
            compoundDrawableTintList = dim
            // A filled pill, like the search boxes in the user's own apps, rather than a bare underline.
            background = Ui.rounded(Ui.color(context, com.google.android.material.R.attr.colorSurfaceContainerHighest), dp(24))
            // Room on the right for the clear button that sits over the pill.
            setPaddingRelative(dp(16), 0, dp(44), 0)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) = render()
            })
        }
        clear = ImageView(this).apply {
            setImageResource(R.drawable.ic_close)
            imageTintList = dim
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = getString(R.string.clear_search)
            visibility = View.GONE
            setOnClickListener { search.setText("") }
        }
        column.addView(
            FrameLayout(this).apply {
                addView(search, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                addView(clear, FrameLayout.LayoutParams(dp(44), MATCH_PARENT).apply { gravity = Gravity.END })
            },
            LinearLayout.LayoutParams(MATCH_PARENT, dp(48)).apply { bottomMargin = dp(6) },
        )

        // The people found in your stickers; tap a face to see only theirs.
        faces = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
            adapter = faceStrip
            itemAnimator = null
            visibility = View.GONE
            // The sheet hands vertical drags to the first nested-scrolling view it finds. That has to be
            // the sticker grid below, not this row, or the grid can't be scrolled while faces are showing.
            isNestedScrollingEnabled = false
        }
        column.addView(faces, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        column.addView(
            HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                addView(chipRow)
            },
            LinearLayout.LayoutParams(MATCH_PARENT, dp(44)),
        )

        val columns = maxOf(2, (resources.configuration.screenWidthDp - 24) / Prefs.sheetCellDp(this))
        val grid = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(context, columns)
            adapter = this@FindActivity.adapter
            itemAnimator = null
        }
        empty = TextView(this).apply {
            gravity = Gravity.CENTER
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
            setTextColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant))
            setPadding(dp(24), 0, dp(24), 0)
        }
        gridFrame = FrameLayout(this).apply {
            addView(grid, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(empty, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        column.addView(gridFrame, LinearLayout.LayoutParams(MATCH_PARENT, dp(MAX_GRID_DP)))

        column.addView(footer())
        return column
    }

    /**
     * Says what a tap will do. When stickers can't go straight in, it names the one thing that is
     * switched off and opens the place to switch it on, rather than leaving the user to wonder why
     * the sticker was only copied.
     */
    private fun footer(): TextView {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        val keyboardOn = imm.enabledInputMethodList.any { it.packageName == packageName }
        val direct = BubbleService.canSendDirectly(this)
        return TextView(this).apply {
            gravity = Gravity.CENTER
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
            setPadding(dp(8), dp(8), dp(8), dp(2))
            if (direct || toWhatsApp) {
                setText(
                    when {
                        toWhatsApp -> R.string.find_footer_anywhere
                        Prefs.stayOpen(context) -> R.string.find_footer_several
                        else -> R.string.find_footer_direct
                    },
                )
                setTextColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant))
                return@apply
            }
            // Something to act on, so it looks like it: a filled strip in the accent colour, with an arrow.
            val ink = Ui.color(context, com.google.android.material.R.attr.colorOnTertiaryContainer)
            setText(if (!keyboardOn) R.string.find_footer_keyboard_off else R.string.find_footer_helper_off)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(ink)
            gravity = Gravity.CENTER_VERTICAL
            minHeight = dp(48)
            setPaddingRelative(dp(16), dp(8), dp(8), dp(8))
            background = Ui.rounded(Ui.color(context, com.google.android.material.R.attr.colorTertiaryContainer), dp(16))
            setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_chevron_right, 0)
            compoundDrawableTintList = android.content.res.ColorStateList.valueOf(ink)
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) }
            setOnClickListener {
                val settings = if (!keyboardOn) {
                    Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                } else {
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                }
                val go = {
                    try {
                        startActivity(settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (e: Exception) {
                        // No such screen on this phone; the app's own settings explain the steps.
                    }
                    sheet.dismiss()
                }
                // The helper's switch is only reached once what it does has been explained and agreed to.
                if (keyboardOn) Setup.openHelperSettings(this@FindActivity, go) else go()
            }
        }
    }

    private fun render() {
        val all = Repo.all
        val chips = Chips.build(all, Repo.people, extras = false)
        var chip = chips.firstOrNull { it.id == chipId } ?: chips.first().also { chipId = it.id }
        val q = search.text.toString().trim()
        val vector = pictures.get(q)
        clear.visibility = if (search.text.isEmpty()) View.GONE else View.VISIBLE

        val cards = if (showFaces) PersonCard.build(all, Repo.people) else emptyList()
        val person = cards.firstOrNull { it.key == personKey }
        if (person == null) personKey = null
        faces.visibility = if (cards.isEmpty()) View.GONE else View.VISIBLE
        faceStrip.submit(cards, personKey)

        fun find(within: app.stickerfind.data.Chip): List<Sticker> {
            var pool = if (within.id == Chips.ALL) all else all.filter(within.matches)
            if (person != null) pool = pool.filter(person::has)
            val byWords = Search.query(pool, q)
            return if (vector != null) Semantic.merge(byWords, Semantic.rank(pool, vector)) else byWords
        }
        var results = find(chip)
        if (results.isEmpty() && q.isNotEmpty() && chip.id != Chips.ALL) {
            // Nothing in the chosen group: a search is more useful across everything than empty.
            val everywhere = find(chips.first())
            if (everywhere.isNotEmpty()) {
                chip = chips.first()
                chipId = chip.id
                results = everywhere
            }
        }
        adapter.submit(results)

        empty.text = when {
            results.isNotEmpty() -> ""
            all.isEmpty() -> "Open Sticker Search once to choose your sticker folder."
            q.isEmpty() && person != null -> "None of their stickers are in ${chip.label}"
            q.isEmpty() -> "Nothing in ${chip.label} yet"
            pictures.looking(q) -> getString(R.string.looking_title)
            else -> "Nothing matches “$q”"
        }

        val signature = chips.joinToString("|") { it.id } + ">" + chip.id
        if (signature != chipsShown) {
            chipsShown = signature
            chipRow.removeAllViews()
            for (c in chips) {
                val on = c.id == chip.id
                chipRow.addView(
                    Ui.chip(this, c.label, on) {
                        chipId = if (on) Chips.ALL else c.id
                        render()
                    },
                    Ui.chipParams(this),
                )
            }
            // A group opened by a typed word may sit off the end of the row; bring it into view.
            val at = chips.indexOfFirst { it.id == chip.id }
            chipRow.post {
                val view = chipRow.getChildAt(at) ?: return@post
                (chipRow.parent as HorizontalScrollView).smoothScrollTo((view.left - dp(40)).coerceAtLeast(0), 0)
            }
        }
    }

    /** No chat to put a sticker into, as far as is known, so WhatsApp asks which one it is for. */
    private var toWhatsApp = false

    private fun pick(s: Sticker) {
        // Take the search word back out of the message box; the sticker replaces it.
        if (!readOnly) setResult(RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, ""))

        if (toWhatsApp) {
            SendTo.chats(this, listOf(s)) { if (!isFinishing && !isDestroyed) sheet.dismiss() }
            return
        }

        // Fitting it for WhatsApp starts now, so it is under way before the keyboard asks for it.
        Outbox.warm(this, s)

        // With the helper and the sticker keyboard on, it goes straight into the chat as this closes.
        val people = PersonCard.build(Repo.all, Repo.people).firstOrNull { it.key == personKey }
        val look = Handoff.Look(search.text.toString().trim(), chipId, people?.let { p -> Repo.all.filter(p::has).mapTo(HashSet()) { it.id } })
        if (BubbleService.canSendDirectly(this) && BubbleService.sendDirectly(s, look)) {
            // Gone at once rather than sliding away: the sooner the chat is back, the sooner the sticker lands.
            sheet.window?.setWindowAnimations(0)
            sheet.dismiss() // which finishes the activity
            overridePendingTransition(0, 0)
            return
        }

        // Otherwise it is parked for the sticker keyboard to offer as one tap, and also copied so a paste works.
        Handoff.park(listOf(s))
        val app = applicationContext
        io.execute {
            val ok = try {
                Outbox.copy(app, s)
                true
            } catch (e: Exception) {
                false
            }
            ui.post {
                if (ok) Repo.markUsed(s.id)
                // Android 13+ shows its own "copied" preview; older versions need telling.
                if (!ok || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    Toast.makeText(app, if (ok) getString(R.string.find_parked) else "Couldn't read that sticker", Toast.LENGTH_LONG).show()
                }
                if (!isFinishing && !isDestroyed) sheet.dismiss()
            }
        }
    }

    /** The touch ripple, kept inside the tile's rounded corners. */
    private fun tileRipple() = android.graphics.drawable.RippleDrawable(
        android.content.res.ColorStateList.valueOf(Ui.color(this, com.google.android.material.R.attr.colorOnSurface) and 0x00FFFFFF or 0x29000000),
        null,
        Ui.rounded(android.graphics.Color.WHITE, dp(16)),
    )

    private fun dp(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        /** Opened from the floating button rather than from selected text: just show everything. */
        const val ACTION_BROWSE = "app.stickerfind.BROWSE"

        /** Opened from Quick Settings, over whatever is on screen: maybe a chat, maybe not. */
        const val ACTION_ANYWHERE = "app.stickerfind.ANYWHERE"

        /** True while a sheet is on screen, so the round button knows to stay out of its way. */
        @Volatile
        var showing = false
            private set

        private const val SETTLE_MS = 350L
        private const val MIN_GRID_DP = 120
        private const val MAX_GRID_DP = 340
        private const val TYPING_GRID_DP = 236
    }

    private inner class SheetAdapter : RecyclerView.Adapter<SheetAdapter.Holder>() {
        private var items: List<Sticker> = emptyList()

        /** Stills only until the sheet has finished sliding up; then the animated ones start moving. */
        var playing = false
            set(value) {
                if (field == value) return
                field = value
                notifyItemRangeChanged(0, itemCount)
            }

        inner class Holder(val cell: SquareFrameLayout, val image: ImageView, val sound: ImageView) : RecyclerView.ViewHolder(cell)

        fun submit(list: List<Sticker>) {
            // Rebinding restarts every animation, so leave the grid alone when nothing changed.
            if (list == items) return
            val old = items
            items = list
            StickerDiff.apply(old, list, this)
        }

        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val cell =SquareFrameLayout(parent.context).apply {
                layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            val image = ImageView(parent.context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(6), dp(6), dp(6), dp(6))
                setBackgroundResource(R.drawable.bg_tile)
                foreground = tileRipple()
            }
            cell.addView(image, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            val sound = Ui.soundBadge(parent.context)
            cell.addView(sound, Ui.soundBadgeParams(parent.context))
            return Holder(cell, image, sound)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val s = items[position]
            Thumbs.into(holder.image, s.uri, thumbPx, s.animated && playing)
            holder.image.contentDescription = s.text.ifBlank { s.tags.ifBlank { "Sticker" } } + if (s.hasSound) ", with sound" else ""
            holder.sound.visibility = if (s.hasSound) View.VISIBLE else View.GONE
            holder.cell.setOnClickListener { pick(s) }
        }
    }
}
