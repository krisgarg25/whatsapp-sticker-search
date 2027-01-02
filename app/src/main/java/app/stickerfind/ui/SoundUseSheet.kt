package app.stickerfind.ui

import android.app.Activity
import android.content.Context
import android.content.DialogInterface
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.data.Made
import app.stickerfind.data.MadeRepo
import app.stickerfind.pack.Packs
import app.stickerfind.pack.WhatsApp
import app.stickerfind.sound.Listener
import app.stickerfind.sound.Mp4
import app.stickerfind.sound.Playback
import app.stickerfind.sound.SoundExport
import app.stickerfind.sound.StickerArt
import app.stickerfind.sound.VideoMaker
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors

/**
 * What can be done with a sound sticker made here. First and foremost, putting it into WhatsApp
 * with its sound: one tap hands the "My sounds" pack to WhatsApp's sticker tray. Then taking it through WhatsApp's own sticker
 * maker instead, sharing it as a video or as a sound, renaming it, or deleting it.
 */
object SoundUseSheet {
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun show(activity: Activity, made: Made, playNow: Boolean, toWhatsApp: AddToWhatsApp, onEdit: (Made) -> Unit) {
        val ctx = activity
        val dp = { v: Int -> Ui.dp(ctx, v) }
        val dim = Ui.color(ctx, com.google.android.material.R.attr.colorOnSurfaceVariant)
        val sheet = BottomSheetDialog(ctx)
        val column = LinearLayout(ctx).apply {
            Ui.readsLikeTheApp(this)
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), dp(20))
        }
        column.addView(BottomSheetDragHandleView(ctx), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // ---- the sticker itself, and its sound ----
        val head = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val tile = SquareFrameLayout(ctx).apply { setBackgroundResource(R.drawable.bg_tile) }
        val image = ImageView(ctx).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        tile.addView(image, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        Thumbs.into(image, made.pictureUri, dp(128), made.animated)
        head.addView(tile, LinearLayout.LayoutParams(dp(120), dp(120)))
        val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val title = TextView(ctx).apply {
            text = made.title(ctx)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleLarge)
            maxLines = 2
        }
        info.addView(title)
        info.addView(
            TextView(ctx).apply {
                text = ctx.getString(
                    R.string.use_meta,
                    WaveView.seconds(made.durationMs),
                    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(made.created)),
                )
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                setTextColor(dim)
                setPadding(0, dp(2), 0, dp(8))
            },
        )
        val play = MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)
        fun showPlaying() {
            val on = Playback.playing == made.sound
            play.setText(if (on) R.string.maker_stop else R.string.use_play)
            play.setIconResource(if (on) R.drawable.ic_stop else R.drawable.ic_volume)
        }
        fun playIt() {
            Playback.playFile(ctx, File(made.sound)) { main.post { showPlaying() } }
            (image.drawable as? android.graphics.drawable.AnimatedImageDrawable)?.let {
                it.stop()
                it.start()
            }
            showPlaying()
        }
        play.setOnClickListener { if (Playback.playing == made.sound) Playback.stop() else playIt() }
        info.addView(play, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
        head.addView(info, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(16) })
        column.addView(head)
        showPlaying()

        // ---- into WhatsApp ----
        val card = MaterialCardView(ctx, null, 0).apply {
            setCardBackgroundColor(Ui.color(ctx, com.google.android.material.R.attr.colorPrimaryContainer))
            radius = dp(24).toFloat()
            cardElevation = 0f
            strokeWidth = 0
        }
        val inCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
        }
        val ink = Ui.color(ctx, com.google.android.material.R.attr.colorOnPrimaryContainer)
        val cardTitle = TextView(ctx).apply {
            setText(R.string.use_whatsapp_title)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleMedium)
            setTextColor(ink)
        }
        inCard.addView(cardTitle)
        val body = TextView(ctx).apply {
            setText(R.string.use_whatsapp_body)
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(ink)
            setPadding(0, dp(4), 0, dp(12))
        }
        inCard.addView(body)
        val go = MaterialButton(ctx).apply {
            setText(R.string.pack_add)
            setIconResource(R.drawable.ic_add)
        }
        inCard.addView(go, LinearLayout.LayoutParams(MATCH_PARENT, dp(56)))
        card.addView(inCard)
        column.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(20) })

        var added = false
        fun showAdded() {
            added = true
            cardTitle.setText(R.string.use_added_title)
            body.setText(R.string.use_added_body)
            go.isEnabled = true
            go.setText(R.string.use_open_whatsapp)
            go.setIconResource(R.drawable.ic_open_in_new)
        }
        fun showWithout() {
            go.isEnabled = true
            go.setText(R.string.pack_add)
            body.text = ctx.getString(R.string.pack_mine_without_body, made.title(ctx))
        }
        toWhatsApp.check(Packs.MINE) {
            when (it) {
                AddToWhatsApp.State.IN -> if (Packs.holds(made)) showAdded() else showWithout()
                AddToWhatsApp.State.BEHIND -> body.setText(R.string.use_whatsapp_body_again)
                AddToWhatsApp.State.OUT -> Unit
            }
        }
        go.setOnClickListener {
            if (added) {
                MadeRepo.markUsed(made.id)
                Playback.stop()
                WhatsApp.open(ctx)?.let(activity::startActivity)
                return@setOnClickListener
            }
            go.isEnabled = false
            go.setText(R.string.pack_adding)
            toWhatsApp.add(Packs.MINE) { ok ->
                if (ok && !Packs.holds(made)) {
                    showWithout()
                } else if (ok) {
                    showAdded()
                    card.announceForAccessibility(ctx.getString(R.string.use_added_title))
                } else {
                    go.isEnabled = true
                    go.setText(R.string.pack_add)
                }
            }
        }

        // ---- everything else ----
        fun row(icon: Int, label: Int, detail: Int?, onClick: () -> Unit) {
            val r = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(if (detail == null) 52 else 64)
                setPadding(dp(4), dp(6), dp(4), dp(6))
                background = ctx.obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackground)).let {
                    val d = it.getDrawable(0)
                    it.recycle()
                    d
                }
                isClickable = true
                setOnClickListener { onClick() }
            }
            r.addView(
                ImageView(ctx).apply {
                    setImageResource(icon)
                    setColorFilter(dim)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                },
                LinearLayout.LayoutParams(dp(24), dp(24)),
            )
            val texts = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            texts.addView(
                TextView(ctx).apply {
                    setText(label)
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
                },
            )
            if (detail != null) {
                texts.addView(
                    TextView(ctx).apply {
                        setText(detail)
                        setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                        setTextColor(dim)
                    },
                )
            }
            r.addView(texts, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(20) })
            column.addView(r, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        column.addView(View(ctx), LinearLayout.LayoutParams(MATCH_PARENT, dp(12)))
        row(R.drawable.ic_edit, R.string.use_edit, R.string.use_edit_detail) {
            sheet.dismiss()
            onEdit(made)
        }
        row(R.drawable.ic_search, R.string.use_words, R.string.use_words_detail) { askWords(activity, made.id) }
        row(R.drawable.ic_save_alt, R.string.use_maker, R.string.use_maker_detail) { saveForMaker(activity, made) }
        row(R.drawable.ic_movie, R.string.use_share_video, R.string.use_share_video_detail) {
            share(activity, made, video = true)
        }
        row(R.drawable.ic_music_note, R.string.use_share_sound, R.string.use_share_sound_detail) {
            share(activity, made, video = false)
        }
        row(R.drawable.ic_text, R.string.use_rename, null) {
            val (box, input) = Ui.textField(ctx, R.string.maker_name_hint, made.name)
            MaterialAlertDialogBuilder(ctx)
                .setTitle(R.string.use_rename)
                .setView(Ui.padded(box))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save) { _, _ ->
                    val n = input.text.toString().trim().take(40)
                    MadeRepo.rename(ctx, made.id, n)
                    title.text = n.ifBlank { ctx.getString(R.string.sounds_untitled) }
                }
                .show()
            input.requestFocus()
        }
        row(R.drawable.ic_delete, R.string.use_delete, null) {
            MaterialAlertDialogBuilder(ctx)
                .setTitle(ctx.getString(R.string.use_delete_title, made.title(ctx)))
                .setMessage(R.string.use_delete_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.use_delete) { _, _ ->
                    Playback.stop()
                    MadeRepo.delete(ctx, made)
                    sheet.dismiss()
                }
                .show()
        }

        sheet.setContentView(ScrollView(ctx).apply { addView(column) })
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        sheet.setOnDismissListener { if (Playback.playing == made.sound) Playback.stop() }
        sheet.show()
        if (playNow) playIt()
        // What it says, written down once so that it can be searched for.
        if (!made.listened && Listener.allowed(ctx)) listen(ctx, made) { }
    }

    private fun listen(ctx: Context, made: Made, done: (String?) -> Unit) =
        Listener.hear(ctx, File(made.sound), Finder.tongues(ctx)) { words ->
            if (words != null) MadeRepo.heard(made.id, made.sound, words)
            done(words)
        }

    /** The user's own words for a sound, with the ones the phone hears in it as a start. */
    private fun askWords(activity: Activity, id: Long) {
        val made = MadeRepo.all.firstOrNull { it.id == id } ?: return
        val heard = made.heard.takeIf { it != Made.NOTHING }.orEmpty()
        val (box, input) = Ui.textField(activity, R.string.use_words, made.tags.ifBlank { heard }, R.string.use_words_detail)
        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.use_words)
            .setView(Ui.padded(box))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ -> MadeRepo.tag(id, input.text.toString().take(MOST_WORDS)) }
        // A spoken one is known by what was typed for it already.
        if (Listener.exists(activity) && made.said.isEmpty()) dialog.setNeutralButton(R.string.use_words_listen, null)
        val shown = dialog.show()
        // Set here so that the button doesn't close the dialog.
        shown.getButton(DialogInterface.BUTTON_NEUTRAL)?.setOnClickListener { button ->
            if (!Listener.allowed(activity)) {
                // Android's own question; afterwards the button does its work.
                activity.requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 0)
                return@setOnClickListener
            }
            button.isEnabled = false
            box.helperText = activity.getString(R.string.use_words_listening)
            listen(activity, made) { words ->
                button.isEnabled = true
                box.helperText = activity.getString(if (words.isNullOrBlank()) R.string.use_words_none else R.string.use_words_detail)
                if (!words.isNullOrBlank()) input.setText(listOf(input.text.toString().trim(), words).filter { it.isNotEmpty() }.distinct().joinToString(" "))
            }
        }
    }

    private const val MOST_WORDS = 300

    /**
     * The other way into WhatsApp: through its own sticker maker, which wants the picture and the
     * sound as files on the phone. Saves them, then spells out the taps.
     */
    private fun saveForMaker(activity: Activity, made: Made) {
        val ctx = activity.applicationContext
        val base = SoundExport.baseName(made.name, made.id)
        Toast.makeText(activity, R.string.use_saving, Toast.LENGTH_SHORT).show()
        io.execute {
            val ok = try {
                val bytes = File(made.picture).readBytes()
                if (made.animated) {
                    // An animated sticker gets into WhatsApp's maker as a video, with its sound inside.
                    val video = File(SoundExport.shareDir(ctx), "$base.mp4")
                    VideoMaker.make(bytes, File(made.sound), made.durationMs, video)
                    SoundExport.saveVideo(ctx, base, video)
                } else {
                    val bmp = StickerArt.firstFrame(bytes) ?: BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    SoundExport.savePicture(ctx, base, StickerArt.png(bmp))
                }
                SoundExport.saveSound(ctx, base, File(made.sound))
                true
            } catch (e: Throwable) {
                android.util.Log.w("StickerSound", "couldn't save to the phone", e)
                false
            }
            main.post {
                if (activity.isFinishing || activity.isDestroyed) return@post
                if (!ok) {
                    Toast.makeText(activity, R.string.use_save_failed, Toast.LENGTH_LONG).show()
                    return@post
                }
                val steps = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
                fillSteps(activity, steps, made, base, Ui.color(activity, com.google.android.material.R.attr.colorOnSurface))
                val dialog = MaterialAlertDialogBuilder(activity)
                    .setTitle(R.string.use_whatsapp_saved)
                    .setView(ScrollView(activity).apply { addView(Ui.padded(steps)) })
                    .setNegativeButton(R.string.close, null)
                WhatsApp.open(activity)?.let { open ->
                    dialog.setPositiveButton(R.string.use_open_whatsapp) { _, _ ->
                        MadeRepo.markUsed(made.id)
                        Playback.stop()
                        activity.startActivity(open)
                    }
                }
                dialog.show()
            }
        }
    }

    /** The taps in WhatsApp, with the exact names of its buttons and of the files just saved. */
    private fun fillSteps(activity: Activity, steps: LinearLayout, made: Made, base: String, ink: Int) {
        val ctx = activity
        val dp = { v: Int -> Ui.dp(ctx, v) }
        steps.removeAllViews()
        val lines = if (made.animated) {
            listOf(
                ctx.getString(R.string.use_step_open),
                ctx.getString(R.string.use_step_video, "$base.mp4"),
                ctx.getString(R.string.use_step_original),
                ctx.getString(R.string.use_step_send),
            )
        } else {
            listOf(
                ctx.getString(R.string.use_step_open),
                ctx.getString(R.string.use_step_picture, "$base.png"),
                ctx.getString(R.string.use_step_sound, "$base.m4a"),
                ctx.getString(R.string.use_step_send),
            )
        }
        for ((i, line) in lines.withIndex()) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(4), 0, dp(4))
            }
            row.addView(
                TextView(ctx).apply {
                    text = (i + 1).toString()
                    gravity = Gravity.CENTER
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelMedium)
                    setTextColor(Ui.color(ctx, com.google.android.material.R.attr.colorOnPrimary))
                    background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL
                        setColor(Ui.color(ctx, androidx.appcompat.R.attr.colorPrimary))
                    }
                },
                LinearLayout.LayoutParams(dp(22), dp(22)).apply { topMargin = dp(1) },
            )
            row.addView(
                TextView(ctx).apply {
                    text = bolded(line)
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                    setTextColor(ink)
                },
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(12) },
            )
            steps.addView(row)
        }
        steps.addView(View(ctx), LinearLayout.LayoutParams(MATCH_PARENT, dp(12)))
    }

    /** Text between “curly quotes” in bold: the names of WhatsApp's buttons and of the saved files. */
    private fun bolded(s: String): CharSequence {
        val out = SpannableStringBuilder(s)
        var from = 0
        while (true) {
            val a = s.indexOf('“', from)
            if (a < 0) break
            val b = s.indexOf('”', a + 1)
            if (b < 0) break
            out.setSpan(StyleSpan(android.graphics.Typeface.BOLD), a + 1, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            from = b + 1
        }
        return out
    }

    private fun share(activity: Activity, made: Made, video: Boolean) {
        val ctx = activity.applicationContext
        val base = SoundExport.baseName(made.name, made.id)
        Toast.makeText(activity, if (video) R.string.use_making_video else R.string.use_preparing, Toast.LENGTH_SHORT).show()
        io.execute {
            val file = try {
                if (video) {
                    File(SoundExport.shareDir(ctx), "$base.mp4").also {
                        VideoMaker.make(File(made.picture).readBytes(), File(made.sound), made.durationMs, it)
                    }
                } else {
                    File(SoundExport.shareDir(ctx), "$base.m4a").also { it.writeBytes(Mp4.withoutEditList(File(made.sound).readBytes())) }
                }
            } catch (e: Throwable) {
                android.util.Log.w("StickerSound", "couldn't prepare to share", e)
                null
            }
            main.post {
                if (file == null) {
                    Toast.makeText(activity, R.string.use_share_failed, Toast.LENGTH_LONG).show()
                    return@post
                }
                MadeRepo.markUsed(made.id)
                activity.startActivity(SoundExport.shareIntent(activity, file, if (video) "video/mp4" else "audio/mp4", made.title(activity), if (video && Prefs.videoCredit(ctx)) activity.getString(R.string.use_video_credit, Links.address("video")) else null))
            }
        }
    }
}
