package app.stickerfind.ui

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import app.stickerfind.R
import app.stickerfind.sound.Pcm
import app.stickerfind.sound.Recorder
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.button.MaterialButton

/**
 * Records a voice or a sound for a sticker: one big button to start and stop, a live meter and a
 * clock, then "Use this recording" or "Record again". The microphone is on only while recording.
 */
object RecordSheet {
    fun show(activity: Activity, maxMs: Int, onDone: (Pcm) -> Unit) {
        val ctx = activity
        val dp = { v: Int -> Ui.dp(ctx, v) }
        val sheet = BottomSheetDialog(ctx)
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), 0, dp(24), dp(24))
        }
        column.addView(BottomSheetDragHandleView(ctx), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        val title = TextView(ctx).apply {
            setText(R.string.record_title)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleLarge)
            gravity = Gravity.CENTER
        }
        column.addView(title)
        val hint = TextView(ctx).apply {
            setText(R.string.record_hint)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(Ui.color(ctx, com.google.android.material.R.attr.colorOnSurfaceVariant))
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(16))
        }
        column.addView(hint)
        val meter = LevelView(ctx).apply {
            background = Ui.rounded(Ui.color(ctx, com.google.android.material.R.attr.colorSurfaceContainerHighest), dp(16))
        }
        column.addView(meter, LinearLayout.LayoutParams(MATCH_PARENT, dp(72)))
        val clock = TextView(ctx).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
            typeface = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(4))
            fontFeatureSettings = "tnum"
        }
        column.addView(clock)
        val limit = TextView(ctx).apply {
            text = ctx.getString(R.string.record_limit, maxMs / 1000)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
            setTextColor(Ui.color(ctx, com.google.android.material.R.attr.colorOnSurfaceVariant))
            gravity = Gravity.CENTER
        }
        column.addView(limit)

        // The big round button: red-ish (the accent) while recording, brand colour when ready.
        val big = ImageView(ctx).apply {
            scaleType = ImageView.ScaleType.CENTER
            setPadding(dp(22), dp(22), dp(22), dp(22))
        }
        column.addView(big, LinearLayout.LayoutParams(dp(88), dp(88)).apply { topMargin = dp(20) })

        val after = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        val again = MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            setText(R.string.record_again)
            setIconResource(R.drawable.ic_replay)
        }
        val use = MaterialButton(ctx).apply {
            setText(R.string.record_use)
            setIconResource(R.drawable.ic_check)
        }
        after.addView(again, LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginEnd = dp(6) })
        after.addView(use, LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginStart = dp(6) })
        column.addView(after, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(20) })

        var take: Pcm? = null
        lateinit var recorder: Recorder
        fun showClock(ms: Int) {
            clock.text = "%d:%02d.%d".format(ms / 60_000, ms / 1000 % 60, ms / 100 % 10)
        }
        fun paint(recording: Boolean) {
            big.setImageResource(if (recording) R.drawable.ic_stop else R.drawable.ic_mic)
            big.setColorFilter(Ui.color(ctx, if (recording) com.google.android.material.R.attr.colorOnTertiary else com.google.android.material.R.attr.colorOnPrimary))
            big.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Ui.color(ctx, if (recording) com.google.android.material.R.attr.colorTertiary else androidx.appcompat.R.attr.colorPrimary))
            }
            big.contentDescription = ctx.getString(if (recording) R.string.record_stop else R.string.record_start)
            hint.setText(if (recording) R.string.record_hint_on else if (take != null) R.string.record_hint_done else R.string.record_hint)
            // Keep the screen on while recording, so it can't lock halfway through a take.
            if (recording) sheet.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else sheet.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        fun stop() {
            val p = recorder.stop()
            take = p
            paint(false)
            after.visibility = if (p.durationMs > 0) View.VISIBLE else View.GONE
            big.announceForAccessibility(ctx.getString(R.string.record_done, WaveView.seconds(p.durationMs)))
        }
        recorder = Recorder(
            maxMs,
            onLevel = { level, elapsed ->
                meter.push(level)
                showClock(elapsed)
            },
            onFull = { if (sheet.isShowing) stop() },
        )
        fun start() {
            take = null
            after.visibility = View.GONE
            meter.clear()
            showClock(0)
            if (!recorder.start()) {
                Toast.makeText(ctx, R.string.record_failed, Toast.LENGTH_LONG).show()
                return
            }
            paint(true)
        }
        big.setOnClickListener { if (recorder.recording) stop() else start() }
        again.setOnClickListener { start() }
        use.setOnClickListener {
            val p = take ?: return@setOnClickListener
            sheet.dismiss()
            onDone(p)
        }
        sheet.setOnDismissListener { if (recorder.recording) recorder.stop() }

        showClock(0)
        paint(false)
        sheet.setContentView(column)
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        sheet.show()
        // Straight to recording: the user already tapped "Record" to get here.
        start()
    }
}
