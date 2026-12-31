package app.stickerfind.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.stickerfind.Outbox
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.bubble.BubbleService
import app.stickerfind.ml.WebpFrames
import app.stickerfind.ui.help.DemoView
import app.stickerfind.ui.help.HelpSheet
import app.stickerfind.ui.help.Topic
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView

/**
 * How to use the app, shown rather than told: the ways of opening your stickers from a chat as
 * moving demos, a box for trying them, and a card for everything else the app does.
 */
class GuideActivity : AppCompatActivity() {

    private lateinit var tryPreview: ImageView
    private lateinit var tryResult: TextView
    private lateinit var tryDetail: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_guide)
        Ui.readsLikeTheApp(window.decorView)
        val scroll = findViewById<ScrollView>(R.id.scroll)

        // The teal band runs up behind the clock, so the clock is written in white.
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false
        val head = findViewById<View>(R.id.head)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            head.setPadding(0, bars.top, 0, head.paddingBottom)
            v.setPadding(bars.left, 0, bars.right, maxOf(bars.bottom, ime.bottom))
            // Keep all of the practice box above a keyboard that has just come up.
            if (ime.bottom > 0) scroll.post { toTryBox() }
            WindowInsetsCompat.CONSUMED
        }
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }

        tryPreview = findViewById(R.id.tryPreview)
        tryResult = findViewById(R.id.tryResult)
        tryDetail = findViewById(R.id.tryDetail)

        findViewById<View>(R.id.trySwitch).setOnClickListener {
            val box = findViewById<View>(R.id.tryBox)
            box.requestFocus()
            imm().showSoftInput(box, 0)
            imm().showInputMethodPicker()
        }
        setUpTryBox()
        sections()
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_TRY, false)) scroll.post { toTryBox() }
    }

    /** Brings the practice box to the top of the page, with the keyboard room it needs under it. */
    fun toTryBox() {
        val title = findViewById<View>(R.id.tryTitle)
        findViewById<ScrollView>(R.id.scroll).smoothScrollTo(0, title.top)
    }

    override fun onStart() {
        super.onStart()
        showing = true
    }

    override fun onStop() {
        showing = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        // What each way needs is switched on in Android's own settings: show how it stands now.
        pick(picked)
    }

    // ---- the ways in ----

    private var picked = Topic.BUTTON

    private fun pick(topic: Topic) {
        picked = topic
        val row = findViewById<LinearLayout>(R.id.guidePicks)
        row.removeAllViews()
        for ((t, label) in listOf(Topic.BUTTON to R.string.guide_pick_button, Topic.HOLD to R.string.guide_pick_hold, Topic.SELECT to R.string.guide_pick_select)) {
            row.addView(Ui.chip(this, getString(label), t == topic) { pick(t) }, Ui.chipParams(this))
        }
        findViewById<DemoView>(R.id.guideDemo).scene = topic.scene
        val words = findViewById<LinearLayout>(R.id.guideWords)
        words.removeAllViews()
        HelpSheet.words(this, words, topic)

        val needs = findViewById<Button>(R.id.guideNeeds)
        val byButton = topic != Topic.SELECT
        val fix: Pair<Int, () -> Unit>? = when {
            !Setup.keyboardOn(this) -> R.string.keyboard_title to { Setup.openKeyboardSettings(this) }
            byButton && !Setup.helperOn -> R.string.helper_title to { Setup.openHelperSettings(this) }
            byButton && !Prefs.bubbleOn(this) -> R.string.guide_button_show to {
                Prefs.setBubbleOn(this, true)
                BubbleService.refresh()
                pick(picked)
            }
            else -> null
        }
        needs.visibility = if (fix == null) View.GONE else View.VISIBLE
        if (fix != null) {
            needs.setText(fix.first)
            needs.setOnClickListener { fix.second() }
        }
    }

    // ---- everything else ----

    private fun sections() {
        val column = findViewById<LinearLayout>(R.id.guideSections)
        section(column, R.string.guide_find, listOf(Topic.SEARCH, Topic.PEOPLE, Topic.GROUPS, Topic.TAG))
        section(column, R.string.guide_more, listOf(Topic.SOUND, Topic.PACK, Topic.MANY, Topic.TILE))
        heading(column, R.string.guide_trouble)
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun row(title: Int, body: Int, onTap: () -> Unit) = rows.addView(trouble(title, body, onTap))
        row(R.string.trouble_button, R.string.trouble_button_body) {
            if (Setup.helperOn) HelpSheet.show(this, Topic.BUTTON) else Setup.openHelperSettings(this)
        }
        row(R.string.trouble_grey, R.string.trouble_grey_body) { Setup.explainRestricted(this) }
        row(R.string.trouble_frozen, R.string.trouble_frozen_body) { HelpSheet.show(this, Topic.FIT) }
        row(R.string.trouble_missing, R.string.trouble_missing_body) { startActivity(Intent(this, SettingsActivity::class.java)) }
        column.addView(card(rows))
    }

    private fun heading(column: LinearLayout, title: Int) = column.addView(
        TextView(this).apply {
            setText(title)
            setTextAppearance(R.style.TextAppearance_App_Section)
            setPadding(dp(6), dp(28), dp(6), dp(12))
            ViewCompat.setAccessibilityHeading(this, true)
        },
    )

    /** Cards two by two: a still of the demo, and what it is called. Tapping one plays it. */
    private fun section(column: LinearLayout, title: Int, topics: List<Topic>) {
        heading(column, title)
        for (pair in topics.chunked(2)) {
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                isBaselineAligned = false
            }
            pair.forEachIndexed { i, topic ->
                line.addView(topicCard(topic), LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply { if (i == 0) marginEnd = dp(12) })
            }
            column.addView(line, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { bottomMargin = dp(12) })
        }
    }

    private fun topicCard(topic: Topic): View {
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(14))
        }
        inner.addView(
            DemoView(this).apply {
                still = true
                scene = topic.scene
            },
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT),
        )
        inner.addView(
            TextView(this).apply {
                setText(topic.title)
                setTextAppearance(R.style.TextAppearance_App_CardTitle)
                textSize = 16f
                setLineSpacing(0f, 0.95f)
                setPadding(dp(6), dp(10), dp(6), 0)
            },
        )
        return card(inner).apply {
            isClickable = true
            isFocusable = true
            setOnClickListener { HelpSheet.show(this@GuideActivity, topic) }
        }
    }

    private fun card(inside: View) = MaterialCardView(this).apply {
        radius = dp(24).toFloat()
        cardElevation = 0f
        strokeWidth = 0
        setCardBackgroundColor(Ui.color(context, com.google.android.material.R.attr.colorSurfaceContainerLow))
        addView(inside)
    }

    private fun trouble(title: Int, body: Int, onTap: () -> Unit): View {
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(
            TextView(this).apply {
                setText(title)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleMedium)
            },
        )
        texts.addView(
            TextView(this).apply {
                setText(body)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                setTextColor(Ui.color(context, com.google.android.material.R.attr.colorOnSurfaceVariant))
            },
        )
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(72)
            setPadding(dp(20), dp(14), dp(14), dp(14))
            val ripple = android.util.TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
            setBackgroundResource(ripple.resourceId)
            addView(texts, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(
                ImageView(context).apply {
                    setImageResource(R.drawable.ic_chevron_right)
                    setColorFilter(Ui.color(context, com.google.android.material.R.attr.colorOnSurfaceVariant))
                },
                LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginStart = dp(8) },
            )
            setOnClickListener { onTap() }
        }
    }

    private fun dp(v: Int) = Ui.dp(this, v)

    private fun imm() = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

    private fun setUpTryBox() {
        val box = findViewById<EditText>(R.id.tryBox)
        // Declares the same sticker type WhatsApp's message box does, so the keyboard behaves here
        // exactly as it will there.
        ViewCompat.setOnReceiveContentListener(box, arrayOf(Outbox.WA_STICKER, "image/*")) { _, payload ->
            val split = payload.partition { it.uri != null }
            val content = split.first
            if (content != null && content.clip.itemCount > 0) {
                val uri = content.clip.getItemAt(0).uri
                val mime = content.clip.description.getMimeType(0)
                // Decode now: the read permission only lasts as long as this callback's payload.
                val bmp = Thumbs.decode(this, uri, 256)
                tryPreview.setImageBitmap(bmp)
                tryPreview.visibility = if (bmp != null) View.VISIBLE else View.GONE
                val bytes = try {
                    contentResolver.openInputStream(uri)?.use { it.readBytes() }
                } catch (e: Exception) {
                    null
                }
                // Kept so that a puzzling arrival can be looked at afterwards.
                val kept = java.io.File(cacheDir, "received")
                if (bytes != null) kept.writeBytes(bytes)
                val offered = (0 until content.clip.description.mimeTypeCount).joinToString(", ") { content.clip.description.getMimeType(it) }
                val what = bytes?.let(WebpFrames::describe).orEmpty()
                android.util.Log.i("TryBox", "received as [$offered] from $uri: $what")
                tryResult.setText(if (mime == Outbox.WA_STICKER) R.string.try_worked else R.string.try_picture)
                tryResult.visibility = View.VISIBLE
                // The technical line, for when something arrives looking wrong.
                tryDetail.text = "$offered. $what".trim()
                tryDetail.visibility = View.VISIBLE
            }
            split.second
        }
    }

    companion object {
        /** Opens the page at the practice box. */
        const val EXTRA_TRY = "try"

        /** True while this page is on screen: the one place in the app where the round button shows, to be tried. */
        @Volatile
        var showing = false
            private set
    }
}
