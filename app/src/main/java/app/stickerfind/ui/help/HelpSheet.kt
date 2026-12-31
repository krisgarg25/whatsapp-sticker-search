package app.stickerfind.ui.help

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.widget.NestedScrollView
import app.stickerfind.R
import app.stickerfind.ui.GuideActivity
import app.stickerfind.ui.Setup
import app.stickerfind.ui.Ui
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.button.MaterialButton

/** What an "i" button opens: the feature shown at work, then how to do it in a few short steps. */
object HelpSheet {
    fun show(activity: Activity, topic: Topic) {
        if (activity.isFinishing || activity.isDestroyed) return
        fun dp(v: Int) = Ui.dp(activity, v)
        val dialog = BottomSheetDialog(activity)
        val column = LinearLayout(activity).apply {
            Ui.readsLikeTheApp(this)
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), dp(20))
        }
        column.addView(BottomSheetDragHandleView(activity), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        column.addView(DemoView(activity).apply { scene = topic.scene }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        words(activity, column, topic)

        val buttons = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val next = action(activity, topic)
        if (next != null) {
            buttons.addView(
                MaterialButton(activity, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    setText(R.string.help_done)
                    setOnClickListener { dialog.dismiss() }
                },
                LinearLayout.LayoutParams(0, dp(56), 1f).apply { marginEnd = dp(10) },
            )
        }
        buttons.addView(
            MaterialButton(activity).apply {
                setText(next?.first ?: R.string.help_done)
                setOnClickListener {
                    dialog.dismiss()
                    next?.second?.invoke()
                }
            },
            LinearLayout.LayoutParams(0, dp(56), if (next == null) 1f else 1.5f),
        )
        column.addView(buttons, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(18) })

        dialog.setContentView(NestedScrollView(activity).apply { addView(column) })
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        dialog.show()
    }

    /** The title, the one line that sums it up, the steps, and a tip where there is one. */
    fun words(ctx: Context, column: LinearLayout, topic: Topic) {
        fun dp(v: Int) = Ui.dp(ctx, v)
        val dim = Ui.color(ctx, com.google.android.material.R.attr.colorOnSurfaceVariant)
        column.addView(
            TextView(ctx).apply {
                setText(topic.title)
                setTextAppearance(R.style.TextAppearance_App_DialogTitle)
                ViewCompat.setAccessibilityHeading(this, true)
            },
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(18) },
        )
        column.addView(
            TextView(ctx).apply {
                setText(topic.line)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
                setTextColor(dim)
            },
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(2) },
        )
        ctx.resources.getStringArray(topic.steps).forEachIndexed { i, step ->
            column.addView(
                LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(number(ctx, i + 1), LinearLayout.LayoutParams(dp(30), dp(30)))
                    addView(
                        TextView(ctx).apply {
                            text = step
                            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
                        },
                        LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(14) },
                    )
                },
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(if (i == 0) 16 else 12) },
            )
        }
        if (topic.tip != 0) {
            val ink = Ui.color(ctx, com.google.android.material.R.attr.colorOnSecondaryContainer)
            column.addView(
                LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), dp(12), dp(16), dp(12))
                    background = Ui.rounded(Ui.color(ctx, com.google.android.material.R.attr.colorSecondaryContainer), dp(18))
                    addView(
                        ImageView(ctx).apply {
                            setImageResource(R.drawable.ic_bolt)
                            setColorFilter(ink)
                        },
                        LinearLayout.LayoutParams(dp(22), dp(22)),
                    )
                    addView(
                        TextView(ctx).apply {
                            setText(topic.tip)
                            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                            setTextColor(ink)
                        },
                        LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(12) },
                    )
                },
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(16) },
            )
        }
    }

    private fun number(ctx: Context, n: Int) = TextView(ctx).apply {
        text = n.toString()
        gravity = Gravity.CENTER
        includeFontPadding = false
        typeface = ResourcesCompat.getFont(ctx, R.font.bricolage_bold)
        textSize = 16f
        setTextColor(ctx.getColor(R.color.on_sun))
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ctx.getColor(R.color.sun))
        }
    }

    /** The one thing worth doing next, where there is one: switching on what it needs, or trying it. */
    private fun action(activity: Activity, topic: Topic): Pair<Int, () -> Unit>? {
        val sends = topic == Topic.BUTTON || topic == Topic.HOLD || topic == Topic.SELECT
        return when {
            sends && !Setup.keyboardOn(activity) -> R.string.keyboard_title to { Setup.openKeyboardSettings(activity) }
            (topic == Topic.BUTTON || topic == Topic.HOLD) && !Setup.helperOn -> R.string.helper_title to { Setup.openHelperSettings(activity) }
            sends && activity is GuideActivity -> R.string.help_try to { activity.toTryBox() }
            sends -> R.string.help_try to {
                activity.startActivity(Intent(activity, GuideActivity::class.java).putExtra(GuideActivity.EXTRA_TRY, true))
            }
            else -> null
        }
    }

    /** The small "i" beside a feature's name. */
    fun button(activity: Activity, topic: Topic, tint: Int = Ui.color(activity, com.google.android.material.R.attr.colorOnSurfaceVariant)): View =
        ImageView(activity).apply { wire(activity, this, topic, tint) }

    fun wire(activity: Activity, view: ImageView, topic: Topic, tint: Int = Ui.color(activity, com.google.android.material.R.attr.colorOnSurfaceVariant)) {
        view.setImageResource(R.drawable.ic_info)
        view.setColorFilter(tint)
        view.scaleType = ImageView.ScaleType.CENTER
        view.contentDescription = activity.getString(R.string.help_about, activity.getString(topic.title))
        val ripple = android.util.TypedValue()
        activity.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)
        view.setBackgroundResource(ripple.resourceId)
        view.setOnClickListener { show(activity, topic) }
    }
}
