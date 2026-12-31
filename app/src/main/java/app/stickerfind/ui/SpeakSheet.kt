package app.stickerfind.ui

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.speech.tts.TextToSpeech
import android.text.TextUtils
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.NestedScrollView
import androidx.core.widget.doAfterTextChanged
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.sound.Pcm
import app.stickerfind.sound.Playback
import app.stickerfind.sound.Said
import app.stickerfind.sound.Speaker
import app.stickerfind.sound.Trim
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * "Type it": words in, spoken by the phone's own voice, ready to go on a sticker. No microphone
 * needed. Every voice is a button that plays it, saying the words typed so far or a greeting, and
 * the one last heard is the one that is used. Opened again for a sticker that already speaks, it
 * comes up with the same words and voice, so either can be changed on its own.
 */
object SpeakSheet {
    private const val KEY = "speak"

    fun show(activity: Activity, before: Said? = null, onDone: (Pcm, Said) -> Unit) {
        val ctx = activity
        val dp = { v: Int -> Ui.dp(ctx, v) }
        val dim = Ui.color(ctx, com.google.android.material.R.attr.colorOnSurfaceVariant)
        val sheet = BottomSheetDialog(ctx)
        val column = LinearLayout(ctx).apply {
            Ui.readsLikeTheApp(this)
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), 0, dp(24), dp(24))
        }
        column.addView(BottomSheetDragHandleView(ctx), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        column.addView(
            TextView(ctx).apply {
                setText(R.string.speak_title)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleLarge)
            },
        )
        val (box, input) = Ui.textField(ctx, R.string.speak_hint, before?.text.orEmpty(), R.string.speak_private)
        box.placeholderText = ctx.getString(R.string.speak_example)
        box.isCounterEnabled = true
        box.counterMaxLength = Speaker.MOST_LETTERS
        input.filters = arrayOf(android.text.InputFilter.LengthFilter(Speaker.MOST_LETTERS))
        column.addView(box, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(16) })

        val language = MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            setText(R.string.speak_loading)
            setIconResource(R.drawable.ic_language)
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            isEnabled = false
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        column.addView(language, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })

        val pick = TextView(ctx).apply {
            setText(R.string.speak_pick)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(dim)
            visibility = View.GONE
            setPadding(0, dp(8), 0, dp(2))
        }
        column.addView(pick)
        val voices = ChipGroup(ctx).apply {
            isSingleSelection = true
            isSelectionRequired = true
            chipSpacingHorizontal = dp(8)
            chipSpacingVertical = 0
        }
        column.addView(voices, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        val go = MaterialButton(ctx).apply {
            setText(R.string.speak_use)
            setIconResource(R.drawable.ic_check)
            isEnabled = false
        }
        column.addView(go, LinearLayout.LayoutParams(MATCH_PARENT, dp(56)).apply { topMargin = dp(12) })
        val none = TextView(ctx).apply {
            setText(R.string.speak_none)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(dim)
            visibility = View.GONE
            setPadding(0, dp(12), 0, 0)
        }
        column.addView(none)
        // Android's own screen, where voices for more languages are fetched.
        fun getVoices() = try {
            activity.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        } catch (e: Exception) {
            Toast.makeText(ctx, R.string.speak_failed, Toast.LENGTH_LONG).show()
        }
        val more = MaterialButton(ctx, null, androidx.appcompat.R.attr.borderlessButtonStyle).apply {
            setText(R.string.speak_more)
            visibility = View.GONE
            setOnClickListener { getVoices() }
        }
        column.addView(more, LinearLayout.LayoutParams(MATCH_PARENT, dp(48)))

        var chosen = 0
        var speaking = 0
        // The voice being worked on, or -1; what was asked for last is what is played.
        var working = -1
        var asked = 0
        lateinit var speaker: Speaker

        fun current() = speaker.languages.getOrNull(chosen)
        fun words() = input.text?.toString().orEmpty().trim()
        fun showState() {
            val playing = Playback.playing == KEY
            for (i in 0 until voices.childCount) {
                val chip = voices.getChildAt(i) as Chip
                val icon: Drawable? = ctx.getDrawable(
                    when {
                        i == working -> R.drawable.ic_graphic_eq
                        i == speaking && playing -> R.drawable.ic_stop
                        else -> R.drawable.ic_volume
                    },
                )
                chip.chipIcon = icon
            }
            go.isEnabled = current() != null && words().isNotEmpty() && working < 0
            go.setText(if (working >= 0) R.string.speak_working else R.string.speak_use)
        }

        /** Has voice [i] say [text], then hands over the sound unless something else has been asked for since. */
        fun speak(i: Int, text: String, then: (Pcm) -> Unit) {
            val v = current()?.voices?.getOrNull(i) ?: return
            val n = ++asked
            working = i
            showState()
            speaker.say(text, v) { pcm ->
                activity.runOnUiThread {
                    if (!sheet.isShowing || n != asked) return@runOnUiThread
                    working = -1
                    showState()
                    if (pcm == null || pcm.samples.isEmpty()) {
                        Toast.makeText(ctx, R.string.speak_failed, Toast.LENGTH_LONG).show()
                    } else {
                        then(pcm)
                    }
                }
            }
        }
        fun hear(i: Int) {
            val l = current() ?: return
            Playback.stop()
            speak(i, words().ifEmpty { Speaker.greeting(ctx, l.locale) }) { pcm ->
                Playback.playPcm(ctx, KEY, pcm, Trim(0, pcm.durationMs), 1, onPosition = {}, onStop = { activity.runOnUiThread { if (sheet.isShowing) showState() } })
                showState()
            }
        }
        fun showVoices() {
            val l = current() ?: return
            language.text = l.name
            voices.removeAllViews()
            l.voices.forEachIndexed { i, _ ->
                voices.addView(
                    Chip(ctx, null, com.google.android.material.R.attr.chipStyle).apply {
                        id = View.generateViewId()
                        text = ctx.getString(R.string.speak_voice, i + 1)
                        contentDescription = ctx.getString(R.string.speak_hear, i + 1)
                        isCheckable = true
                        isCheckedIconVisible = false
                        chipMinHeight = dp(44).toFloat()
                        setEnsureMinTouchTargetSize(true)
                        chipIconSize = dp(20).toFloat()
                        shapeAppearanceModel = shapeAppearanceModel.withCornerSize(dp(22).toFloat())
                        chipStartPadding = dp(10).toFloat()
                        val on = Ui.color(ctx, com.google.android.material.R.attr.colorOnPrimary)
                        val off = Ui.color(ctx, com.google.android.material.R.attr.colorOnSurface)
                        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
                        chipBackgroundColor = ColorStateList(
                            states,
                            intArrayOf(Ui.color(ctx, androidx.appcompat.R.attr.colorPrimary), Ui.color(ctx, com.google.android.material.R.attr.colorSurfaceContainerHigh)),
                        )
                        chipStrokeWidth = 0f
                        setTextColor(ColorStateList(states, intArrayOf(on, off)))
                        chipIconTint = ColorStateList(states, intArrayOf(on, off))
                        isChecked = i == speaking
                        setOnClickListener {
                            val same = speaking == i
                            speaking = i
                            // A second tap on the one that is talking stops it.
                            if (same && Playback.playing == KEY) {
                                Playback.stop()
                                showState()
                            } else {
                                hear(i)
                            }
                        }
                    },
                )
            }
            pick.visibility = View.VISIBLE
            showState()
        }
        fun ready(looks: Int) {
            if (!sheet.isShowing) return
            if (speaker.languages.isNotEmpty()) {
                // The voice of this sticker, or else the one used last time.
                val name = before?.voice.orEmpty().ifEmpty { Prefs.voice(ctx) }
                speaker.languages.forEachIndexed { l, lang ->
                    val v = lang.voices.indexOfFirst { it.name == name }
                    if (v >= 0) {
                        chosen = l
                        speaking = v
                    }
                }
                language.isEnabled = true
                more.visibility = View.VISIBLE
                showVoices()
                return
            }
            if (looks > 0) {
                language.postDelayed({ ready(looks - 1) }, 400)
                return
            }
            // No voice that works without the internet yet.
            language.isEnabled = true
            language.setText(R.string.speak_get)
            language.setOnClickListener { getVoices() }
            none.visibility = View.VISIBLE
        }
        language.setOnClickListener {
            val all = speaker.languages
            MaterialAlertDialogBuilder(ctx)
                .setTitle(R.string.speak_language)
                .setSingleChoiceItems(all.map { it.name }.toTypedArray(), chosen) { d, i ->
                    Playback.stop()
                    chosen = i
                    speaking = 0
                    showVoices()
                    d.dismiss()
                }
                .show()
        }
        speaker = Speaker(ctx) { activity.runOnUiThread { ready(looks = 8) } }
        input.doAfterTextChanged { showState() }
        go.setOnClickListener {
            val text = words()
            val v = current()?.voices?.getOrNull(speaking)
            if (text.isEmpty() || v == null) {
                input.requestFocus()
                return@setOnClickListener
            }
            Playback.stop()
            // Heard a moment ago with these very words: it is there already.
            speak(speaking, text) { pcm ->
                Prefs.setVoice(ctx, v.name)
                sheet.dismiss()
                onDone(pcm, Said(text, v.name))
            }
        }
        sheet.setOnDismissListener {
            if (Playback.playing == KEY) Playback.stop()
            speaker.close()
        }
        sheet.setContentView(NestedScrollView(ctx).apply { addView(column) })
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        // For a sticker that already speaks the voices are what is wanted, so the keyboard stays down.
        val typing = before == null
        sheet.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                if (typing) WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE else WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN,
        )
        // "Done" on the keyboard makes room for the voices.
        input.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        input.setOnEditorActionListener { v, _, _ ->
            (ctx.getSystemService(Activity.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(v.windowToken, 0)
            v.clearFocus()
            true
        }
        sheet.show()
        if (typing) input.requestFocus()
    }
}
