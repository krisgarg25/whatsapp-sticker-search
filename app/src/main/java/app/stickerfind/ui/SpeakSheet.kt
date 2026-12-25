package app.stickerfind.ui

import android.app.Activity
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import app.stickerfind.R
import app.stickerfind.sound.Pcm
import app.stickerfind.sound.Speaker
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** "Type it": words in, spoken by the phone's own voice, ready to go on a sticker. No microphone needed. */
object SpeakSheet {
    fun show(activity: Activity, onDone: (Pcm, String) -> Unit) {
        val ctx = activity
        val dp = { v: Int -> Ui.dp(ctx, v) }
        val dim = Ui.color(ctx, com.google.android.material.R.attr.colorOnSurfaceVariant)
        val sheet = BottomSheetDialog(ctx)
        val column = LinearLayout(ctx).apply {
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
        val (box, input) = Ui.textField(ctx, R.string.speak_hint, "", R.string.speak_private)
        box.placeholderText = ctx.getString(R.string.speak_example)
        box.isCounterEnabled = true
        box.counterMaxLength = Speaker.MOST_LETTERS
        input.filters = arrayOf(android.text.InputFilter.LengthFilter(Speaker.MOST_LETTERS))
        column.addView(box, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(16) })

        val voiceRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val language = MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            setText(R.string.speak_loading)
            isEnabled = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val voice = MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply { visibility = View.GONE }
        voiceRow.addView(language, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        voiceRow.addView(voice, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(8) })
        column.addView(voiceRow, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })

        val go = MaterialButton(ctx).apply {
            setText(R.string.speak_go)
            setIconResource(R.drawable.ic_volume)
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

        var chosen = 0
        var speaking = 0
        lateinit var speaker: Speaker

        fun showChoice() {
            val l = speaker.languages.getOrNull(chosen) ?: return
            language.text = l.name
            voice.visibility = if (l.voices.size > 1) View.VISIBLE else View.GONE
            voice.text = ctx.getString(R.string.speak_voice, speaking + 1)
        }
        fun ready(looks: Int) {
            if (!sheet.isShowing) return
            if (speaker.languages.isNotEmpty()) {
                language.isEnabled = true
                go.isEnabled = true
                showChoice()
                return
            }
            if (looks > 0) {
                language.postDelayed({ ready(looks - 1) }, 400)
                return
            }
            // No voice that works without the internet: Android's own screen is where one is fetched.
            language.isEnabled = true
            language.setText(R.string.speak_get)
            language.setOnClickListener {
                try {
                    activity.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
                } catch (e: Exception) {
                    Toast.makeText(ctx, R.string.speak_failed, Toast.LENGTH_LONG).show()
                }
            }
            none.visibility = View.VISIBLE
        }
        speaker = Speaker(ctx) { activity.runOnUiThread { ready(looks = 8) } }
        language.setOnClickListener {
            val all = speaker.languages
            MaterialAlertDialogBuilder(ctx)
                .setTitle(R.string.speak_language)
                .setSingleChoiceItems(all.map { it.name }.toTypedArray(), chosen) { d, i ->
                    chosen = i
                    speaking = 0
                    showChoice()
                    d.dismiss()
                }
                .show()
        }
        voice.setOnClickListener {
            val n = speaker.languages.getOrNull(chosen)?.voices?.size ?: return@setOnClickListener
            speaking = (speaking + 1) % n
            showChoice()
        }
        go.setOnClickListener {
            val text = input.text.toString().trim()
            val v = speaker.languages.getOrNull(chosen)?.voices?.getOrNull(speaking)
            if (text.isEmpty() || v == null) {
                input.requestFocus()
                return@setOnClickListener
            }
            go.isEnabled = false
            go.setText(R.string.speak_working)
            speaker.say(text, v) { pcm ->
                activity.runOnUiThread {
                    if (!sheet.isShowing) return@runOnUiThread
                    if (pcm == null || pcm.samples.isEmpty()) {
                        go.isEnabled = true
                        go.setText(R.string.speak_go)
                        Toast.makeText(ctx, R.string.speak_failed, Toast.LENGTH_LONG).show()
                        return@runOnUiThread
                    }
                    sheet.dismiss()
                    onDone(pcm, text)
                }
            }
        }
        sheet.setOnDismissListener { speaker.close() }
        sheet.setContentView(column)
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        sheet.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        sheet.show()
        input.requestFocus()
    }
}
