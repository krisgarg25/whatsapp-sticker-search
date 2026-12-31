package app.stickerfind.ui

import android.app.Activity
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.NestedScrollView
import androidx.core.widget.doAfterTextChanged
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.ads.AdCard
import app.stickerfind.ads.Ads
import app.stickerfind.data.Repo
import app.stickerfind.data.Sticker
import app.stickerfind.ui.help.HelpSheet
import app.stickerfind.ui.help.Topic
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

/** One sticker, large and moving, with what can be done with it and everything the app knows about it. */
object StickerSheet {
    /** How many have been opened since the app started: each takes the next of the ads that are here. */
    private var opened = 0

    fun show(activity: Activity, s: Sticker, onSound: () -> Unit) {
        fun dp(v: Int) = Ui.dp(activity, v)
        val dim = Ui.color(activity, com.google.android.material.R.attr.colorOnSurfaceVariant)
        val dialog = BottomSheetDialog(activity)
        val column = LinearLayout(activity).apply {
            Ui.readsLikeTheApp(this)
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), dp(24))
        }
        column.addView(BottomSheetDragHandleView(activity), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // The sticker, on a stage of its own.
        val image = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = s.text.ifBlank { activity.getString(R.string.app_name) }
        }
        Thumbs.into(image, s.uri, dp(200), s.animated)
        column.addView(
            FrameLayout(activity).apply {
                background = Ui.rounded(activity.getColor(R.color.tile), dp(28))
                addView(image, FrameLayout.LayoutParams(dp(196), dp(196)).apply { gravity = Gravity.CENTER })
            },
            LinearLayout.LayoutParams(MATCH_PARENT, dp(228)),
        )

        column.addView(
            MaterialButton(activity).apply {
                setText(R.string.send)
                setIconResource(R.drawable.ic_send)
                iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
                setOnClickListener {
                    dialog.dismiss()
                    SendTo.chats(activity, listOf(s))
                }
            },
            LinearLayout.LayoutParams(MATCH_PARENT, dp(56)).apply { topMargin = dp(14) },
        )
        val more = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        fun second(label: Int, icon: Int, last: Boolean = false, onTap: () -> Unit) = more.addView(
            MaterialButton(activity, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                val ink = Ui.color(activity, com.google.android.material.R.attr.colorOnSecondaryContainer)
                strokeWidth = 0
                backgroundTintList = android.content.res.ColorStateList.valueOf(Ui.color(activity, com.google.android.material.R.attr.colorSecondaryContainer))
                iconTint = android.content.res.ColorStateList.valueOf(ink)
                setTextColor(ink)
                setText(label)
                setIconResource(icon)
                iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
                maxLines = 1
                setOnClickListener {
                    dialog.dismiss()
                    onTap()
                }
            },
            LinearLayout.LayoutParams(0, dp(52), 1f).apply { if (!last) marginEnd = dp(10) },
        )
        second(R.string.details_share, R.drawable.ic_share) { SendTo.otherApps(activity, listOf(s)) }
        second(R.string.details_add_sound, R.drawable.ic_mic, last = true, onSound)
        column.addView(more, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })

        // The words on it, as something to read rather than a field in a form.
        val said = s.text.trim().replace('\n', ' ')
        if (said.isNotEmpty()) {
            column.addView(
                TextView(activity).apply {
                    text = "“$said”"
                    setTextAppearance(R.style.TextAppearance_App_DialogTitle)
                    setTextIsSelectable(true)
                    maxLines = 4
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(20) },
            )
        }
        fun note(value: String) {
            if (value.isBlank()) return
            column.addView(
                TextView(activity).apply {
                    text = value.trim().replace('\n', ' ')
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                    setTextColor(dim)
                },
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(6) },
            )
        }
        if (s.alt.isNotBlank()) note(activity.getString(R.string.details_also, s.alt.trim()))
        note(s.about)

        // Where it is filed: its group, who is in it, whether it moves or talks.
        val labels = listOf(if (s.group.isEmpty()) "" else Groups.name(activity, app.stickerfind.data.Chips.GROUP + s.group), if (s.animated) activity.getString(R.string.animated) else "", if (s.hasSound) activity.getString(R.string.sound_group) else "") +
            s.people.split(',')
        val filed = ChipGroup(activity).apply {
            chipSpacingVertical = 0
            isClickable = false
        }
        for (l in labels.map { it.trim() }.filter { it.isNotEmpty() }.distinct()) {
            filed.addView(
                Chip(activity).apply {
                    text = l
                    isClickable = false
                    isCheckable = false
                    chipStrokeWidth = 0f
                    chipBackgroundColor = android.content.res.ColorStateList.valueOf(Ui.color(activity, com.google.android.material.R.attr.colorSecondaryContainer))
                    setTextColor(Ui.color(activity, com.google.android.material.R.attr.colorOnSecondaryContainer))
                },
            )
        }
        if (filed.childCount > 0) column.addView(filed, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) })
        if (s.hasSound) {
            note(
                activity.getString(
                    when {
                        s.saved -> R.string.sound_detail_saved
                        Prefs.savedUri(activity) == null -> R.string.sound_detail_unknown
                        else -> R.string.sound_detail_unsaved
                    },
                ),
            )
        }

        val heading = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                TextView(activity).apply {
                    setText(R.string.details_tags)
                    setTextAppearance(R.style.TextAppearance_App_Section)
                },
            )
            addView(HelpSheet.button(activity, Topic.TAG), LinearLayout.LayoutParams(dp(44), dp(44)))
        }
        column.addView(heading, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(10) })
        val (box, input) = Ui.textField(activity, R.string.tags_hint, s.tags, R.string.tags_helper)
        column.addView(box, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        // Comes up only once there is something to save.
        val save = MaterialButton(activity).apply {
            setText(R.string.save)
            setIconResource(R.drawable.ic_check)
            iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            visibility = View.GONE
            setOnClickListener {
                Repo.setTags(listOf(s.id), input.text.toString())
                dialog.dismiss()
            }
        }
        input.doAfterTextChanged { save.visibility = if (it.toString().trim() != s.tags.trim()) View.VISIBLE else View.GONE }
        column.addView(save, LinearLayout.LayoutParams(MATCH_PARENT, dp(52)).apply { topMargin = dp(10) })

        // Last of all and well clear of anything to tap, an ad for those who have them on. It is there from
        // the start or not at all: one that came in later would push the sheet up under a finger. So the
        // first sheet only sends for one, and the next ones have it.
        val at = opened % maxOf(1, minOf(Ads.filled(activity, Ads.Place.STICKER), Ads.Place.STICKER.most))
        Ads.at(activity, Ads.Place.STICKER, at)?.let { ad ->
            val card = AdCard(activity, column)
            column.addView(card.view, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })
            card.show(ad)
        }
        opened++
        Ads.want(activity, Ads.Place.STICKER, opened)

        dialog.setContentView(NestedScrollView(activity).apply { addView(column) })
        // Room for the tag box above the keyboard.
        dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        dialog.show()
    }
}
