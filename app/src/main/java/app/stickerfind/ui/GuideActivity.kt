package app.stickerfind.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.stickerfind.Outbox
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.ml.WebpFrames
import com.google.android.material.appbar.MaterialToolbar

/** The ways of opening your stickers from inside a chat, and a box for trying each of them. */
class GuideActivity : AppCompatActivity() {

    private lateinit var tryPreview: ImageView
    private lateinit var tryResult: TextView
    private lateinit var tryDetail: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_guide)
        val scroll = findViewById<ScrollView>(R.id.scroll)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
            // The practice box is the last thing on the page: keep all of it above a keyboard that has just come up.
            if (ime.bottom > 0) scroll.post { scroll.smoothScrollTo(0, scroll.getChildAt(0).bottom) }
            WindowInsetsCompat.CONSUMED
        }
        findViewById<MaterialToolbar>(R.id.toolbar).setNavigationOnClickListener { finish() }

        tryPreview = findViewById(R.id.tryPreview)
        tryResult = findViewById(R.id.tryResult)
        tryDetail = findViewById(R.id.tryDetail)

        way(R.id.waySelect, R.drawable.ic_text, R.string.guide_select_title, R.string.guide_select_body)
        way(R.id.wayKeyboard, R.drawable.ic_keyboard, R.string.guide_keyboard_title, R.string.guide_keyboard_body)
        way(R.id.wayWords, R.drawable.ic_bolt, R.string.guide_words_title, R.string.guide_words_body)

        findViewById<View>(R.id.trySwitch).setOnClickListener {
            val box = findViewById<View>(R.id.tryBox)
            box.requestFocus()
            imm().showSoftInput(box, 0)
            imm().showInputMethodPicker()
        }
        setUpTryBox()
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
        // The round button depends on the helper, which is switched on in Android's own settings.
        val note = way(R.id.wayButton, R.drawable.ic_sticker, R.string.guide_button_title, R.string.guide_button_body)
        when {
            !Setup.helperOn -> {
                note.setText(R.string.guide_button_needs)
                note.setOnClickListener { Setup.openHelperSettings(this) }
                note.visibility = View.VISIBLE
            }
            !Prefs.bubbleOn(this) -> {
                note.setText(R.string.guide_button_hidden)
                note.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
                note.visibility = View.VISIBLE
            }
            else -> note.visibility = View.GONE
        }
    }

    /** Fills in one card and returns its note line, which stays hidden unless the caller has something to add. */
    private fun way(card: Int, icon: Int, title: Int, body: Int): TextView {
        val view = findViewById<View>(card)
        view.findViewById<ImageView>(R.id.wayIcon).setImageResource(icon)
        view.findViewById<TextView>(R.id.wayTitle).setText(title)
        view.findViewById<TextView>(R.id.wayBody).setText(body)
        return view.findViewById(R.id.wayNote)
    }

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
        /** True while this page is on screen: the one place in the app where the round button shows, to be tried. */
        @Volatile
        var showing = false
            private set
    }
}
