package app.stickerfind.ui

import android.app.Activity
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import app.stickerfind.R
import app.stickerfind.pack.PackLock
import app.stickerfind.pack.Packs
import app.stickerfind.sound.Playback
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.button.MaterialButton

/** The sounds that ship with the app, to put on a picture of one's own: tap to hear, "Use" to take it. */
object ReadySoundSheet {
    /** [onDone] gets the sound's place among the app's assets, and its name. */
    fun show(activity: Activity, onDone: (String, String) -> Unit) {
        val ctx = activity
        val dp = { v: Int -> Ui.dp(ctx, v) }
        val sheet = BottomSheetDialog(ctx)
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), dp(24))
        }
        column.addView(BottomSheetDragHandleView(ctx), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        column.addView(
            TextView(ctx).apply {
                setText(R.string.ready_sound_title)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleLarge)
                setPadding(dp(8), 0, dp(8), dp(8))
            },
        )
        for (id in listOf(Packs.EVERYDAY, Packs.DESI, Packs.OFFICE, Packs.YAARI, Packs.NEW_YEAR).filter { PackLock.isOpen(ctx, it) }) {
            for (s in Packs.ready(ctx, id)?.stickers.orEmpty()) {
                val path = Packs.assetPath(id, s.sound ?: continue)
                val play = ImageView(ctx).apply {
                    setImageResource(R.drawable.ic_play)
                    setColorFilter(Ui.color(ctx, androidx.appcompat.R.attr.colorPrimary))
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = dp(56)
                    setPadding(dp(8), 0, 0, 0)
                    foreground = Ui.tileRipple(ctx)
                    contentDescription = ctx.getString(R.string.sounds_play_named, s.name)
                    setOnClickListener {
                        if (Playback.playing == path) {
                            Playback.stop()
                        } else if (Playback.playAsset(ctx, path, times = 1) { play.setImageResource(R.drawable.ic_play) }) {
                            play.setImageResource(R.drawable.ic_stop)
                        }
                    }
                }
                row.addView(play, LinearLayout.LayoutParams(dp(24), dp(24)))
                row.addView(
                    TextView(ctx).apply {
                        text = s.name
                        setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
                    },
                    LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(16) },
                )
                row.addView(
                    MaterialButton(ctx, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
                        setText(R.string.ready_sound_use)
                        contentDescription = ctx.getString(R.string.ready_sound_use_named, s.name)
                        setOnClickListener {
                            Playback.stop()
                            sheet.dismiss()
                            onDone(path, s.name)
                        }
                    },
                )
                column.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            }
        }
        sheet.setContentView(NestedScrollView(ctx).apply { addView(column) })
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        sheet.setOnDismissListener { Playback.stop() }
        sheet.show()
    }
}
