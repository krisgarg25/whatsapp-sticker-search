package app.stickerfind.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.bubble.BubbleService
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/** The pieces every screen draws the same way, so the app, the sheet and the dialogs look like one thing. */
object Ui {
    fun dp(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density + 0.5f).toInt()

    /**
     * The texts under [root] run the way the app's language does, even one that begins with a name in
     * Latin letters. What is typed goes by its own letters. Said outright rather than left to Android,
     * which goes by the process's language: the sticker keyboard shares the process, and brings the phone's.
     */
    fun readsLikeTheApp(root: View) {
        val rtl = root.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        root.layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        root.textDirection = if (rtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
    }

    fun color(ctx: Context, attr: Int) = MaterialColors.getColor(ctx, attr, 0)

    fun rounded(color: Int, radiusPx: Int) = GradientDrawable().apply {
        cornerRadius = radiusPx.toFloat()
        setColor(color)
    }

    /** A filter pill. The chosen one is filled with the brand colour so it reads at a glance. */
    fun chip(ctx: Context, label: String, on: Boolean, onClick: () -> Unit) = TextView(ctx).apply {
        text = label
        gravity = Gravity.CENTER
        maxLines = 1
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        typeface = if (on) Typeface.create("sans-serif-medium", Typeface.NORMAL) else Typeface.DEFAULT
        setPadding(dp(ctx, 16), 0, dp(ctx, 16), 0)
        setTextColor(color(ctx, if (on) com.google.android.material.R.attr.colorOnPrimary else com.google.android.material.R.attr.colorOnSurfaceVariant))
        background = rounded(
            color(ctx, if (on) androidx.appcompat.R.attr.colorPrimary else com.google.android.material.R.attr.colorSurfaceContainerHigh),
            dp(ctx, 20),
        )
        isSelected = on
        setOnClickListener { onClick() }
    }

    /** A filter pill with a small [picture] of what it leads to. */
    fun pictureChip(ctx: Context, label: String, on: Boolean, picture: String?, onClick: () -> Unit): View {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(color(ctx, if (on) androidx.appcompat.R.attr.colorPrimary else com.google.android.material.R.attr.colorSurfaceContainerLow), dp(ctx, 20))
            foreground = android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x22808080),
                null,
                rounded(android.graphics.Color.WHITE, dp(ctx, 20)),
            )
            isSelected = on
            contentDescription = label
            setPadding(dp(ctx, if (picture == null) 18 else 6), 0, dp(ctx, 16), 0)
            setOnClickListener { onClick() }
        }
        if (picture != null) {
            row.addView(
                android.widget.ImageView(ctx).apply {
                    scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                    setPadding(dp(ctx, 3), dp(ctx, 3), dp(ctx, 3), dp(ctx, 3))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(ctx.getColor(R.color.tile))
                    }
                    app.stickerfind.Thumbs.into(this, picture, dp(ctx, 28))
                },
                LinearLayout.LayoutParams(dp(ctx, 30), dp(ctx, 30)).apply { marginEnd = dp(ctx, 8) },
            )
        }
        row.addView(
            TextView(ctx).apply {
                text = label
                maxLines = 1
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(color(ctx, if (on) com.google.android.material.R.attr.colorOnPrimary else com.google.android.material.R.attr.colorOnSurface))
            },
        )
        return row
    }

    /**
     * The small speaker in the corner of a sound sticker's tile. Dark and see-through with a white
     * glyph, so it reads on any sticker and in any theme, the keyboard's included.
     */
    fun soundBadge(ctx: Context) = android.widget.ImageView(ctx).apply {
        setImageResource(R.drawable.ic_volume)
        setColorFilter(android.graphics.Color.WHITE)
        val pad = dp(ctx, 3)
        setPadding(pad, pad, pad, pad)
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xB3172220.toInt())
        }
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** The touch ripple for a sticker tile, kept inside its rounded corners. */
    fun tileRipple(ctx: Context) = android.graphics.drawable.RippleDrawable(
        android.content.res.ColorStateList.valueOf(color(ctx, com.google.android.material.R.attr.colorOnSurface) and 0x00FFFFFF or 0x29000000),
        null,
        rounded(android.graphics.Color.WHITE, dp(ctx, 20)),
    )

    fun soundBadgeParams(ctx: Context) = FrameLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20)).apply {
        gravity = Gravity.TOP or Gravity.END
        setMargins(0, dp(ctx, 6), dp(ctx, 6), 0)
    }

    fun chipParams(ctx: Context) = LinearLayout.LayoutParams(WRAP_CONTENT, dp(ctx, 36)).apply { marginEnd = dp(ctx, 6) }

    /** An outlined text box for a dialog. Returns the box to add and the field to read. */
    fun textField(ctx: Context, hint: Int, initial: String, helper: Int = 0): Pair<TextInputLayout, TextInputEditText> {
        val layout = TextInputLayout(ctx, null, com.google.android.material.R.attr.textInputOutlinedStyle).apply {
            setHint(hint)
            if (helper != 0) helperText = ctx.getString(helper)
        }
        val field = TextInputEditText(layout.context).apply {
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            setText(initial)
            setSelection(text?.length ?: 0)
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        layout.addView(field, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return layout to field
    }

    /** Dialog content sits in from the edges by the same amount as the dialog's own title. */
    fun padded(child: View) = FrameLayout(child.context).apply {
        val ctx = child.context
        setPadding(dp(ctx, 24), dp(ctx, 16), dp(ctx, 24), 0)
        addView(child, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }
}

/** What has been switched on so far, and the way to each of Android's own switches. */
object Setup {
    fun hasFolder(ctx: Context): Boolean {
        val tree = Prefs.treeUri(ctx) ?: return false
        return ctx.contentResolver.persistedUriPermissions.any { it.uri == tree && it.isReadPermission }
    }

    fun keyboardOn(ctx: Context) =
        (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).enabledInputMethodList.any { it.packageName == ctx.packageName }

    val helperOn: Boolean get() = BubbleService.running

    fun openKeyboardSettings(ctx: Context) = ctx.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))

    /**
     * The way to the helper's switch. Google Play requires that an app using an accessibility
     * service says plainly what it is for and gets a yes before sending anyone to turn it on, so
     * the first time this explains and asks. Only "Agree" goes on to [open]; closing the dialog
     * any other way does nothing.
     */
    fun openHelperSettings(activity: Activity, open: () -> Unit = { showHelperSettings(activity) }) {
        if (helperOn || Prefs.helperAgreed(activity)) {
            open()
            return
        }
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.disclosure_title)
            .setMessage(R.string.disclosure_body)
            .setNegativeButton(R.string.disclosure_decline, null)
            .setPositiveButton(R.string.disclosure_agree) { _, _ ->
                Prefs.setHelperAgreed(activity, true)
                open()
            }
            .show()
    }

    private fun showHelperSettings(ctx: Context) {
        // Straight to this service's own page where the phone supports it, else the Accessibility list.
        val direct = Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
            .putExtra(Intent.EXTRA_COMPONENT_NAME, ComponentName(ctx, BubbleService::class.java).flattenToString())
        try {
            ctx.startActivity(direct)
        } catch (e: Exception) {
            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    /** Android greys the helper's switch out for apps installed from a file; this walks through allowing it. */
    fun explainRestricted(activity: Activity) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.restricted_title)
            .setMessage(R.string.restricted_body)
            .setNegativeButton(R.string.close, null)
            .setPositiveButton(R.string.restricted_action) { _, _ ->
                activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${activity.packageName}")))
            }
            .show()
    }
}
