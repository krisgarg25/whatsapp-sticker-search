package app.stickerfind.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.data.Made
import app.stickerfind.data.MadeRepo
import app.stickerfind.data.Repo
import app.stickerfind.data.Sticker
import app.stickerfind.ml.WebpFrames
import app.stickerfind.sound.AudioCodec
import app.stickerfind.sound.Effect
import app.stickerfind.sound.Pcm
import app.stickerfind.sound.Playback
import app.stickerfind.sound.Said
import app.stickerfind.sound.StickerArt
import app.stickerfind.sound.Trim
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import java.io.File
import java.util.concurrent.Executors

/**
 * Makes a sound sticker: a picture (a photo framed into a sticker shape, or a sticker from the
 * library), a sound (recorded, from an audio file, or from a video's sound track) trimmed to
 * WhatsApp's length, and a name. Saved into the app; the Sound tab then offers ways to use it.
 */
class SoundMakerActivity : AppCompatActivity() {

    private val io = Executors.newSingleThreadExecutor()

    private lateinit var stage: FrameLayout
    private lateinit var preview: ImageView
    private lateinit var pickPrompt: View
    private lateinit var hear: FloatingActionButton
    private lateinit var photoControls: View
    private lateinit var shapes: MaterialButtonToggleGroup
    private lateinit var outlineSwitch: MaterialSwitch
    private lateinit var soundEditor: View
    private lateinit var soundPrompt: TextView
    private lateinit var playSound: MaterialButton
    private lateinit var soundLength: TextView
    private lateinit var soundRange: TextView
    private lateinit var trimHint: TextView
    private lateinit var louder: MaterialSwitch
    private lateinit var name: TextInputEditText
    private lateinit var save: MaterialButton
    private lateinit var missing: TextView
    private lateinit var crop: CropView
    private lateinit var wave: WaveView

    // What has been chosen so far.
    private var photo: Bitmap? = null
    private var sticker: ByteArray? = null
    private var stickerUri: String? = null
    private var animated = false
    /** The sound as it came in; [pcm] is the same with [effect] on it, which is what is drawn, trimmed and saved. */
    private var source: Pcm? = null
    private var effect = Effect.NONE

    /** The effect [pcm] has on it; behind [effect] for the moment a new one takes to work out. */
    private var shown = Effect.NONE
    private var pcm: Pcm? = null
    private var loud: Pcm? = null
    private var trim = Trim(0, 0)
    private var soundFrom = ""

    /** The words and the voice, while the sound is one that was typed. */
    private var said: Said? = null

    /** The finished sticker being changed, or null while making a new one; and how it was when opened. */
    private var editing: Made? = null
    private var asItWas: Any? = null
    private var busy = false
    private var nameTouched = false

    /** The name last filled in from the sound: a new sound may replace it, a name the user or the picture gave stays. */
    private var suggested: String? = null

    /** Set while a switch is changed by the code rather than the user. */
    private var quiet = false

    /** WhatsApp lets a still sticker have up to 10 s of sound, and an animated one 5 s. */
    private val maxMs get() = if (animated) MAX_ANIMATED_MS else MAX_STILL_MS

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(::loadPhoto) }
    private val pickVideo = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { loadSound(it, getString(R.string.maker_from_video), suggestName = false) }
    }
    // Opens on the phone's Audio section rather than wherever the picker was last left (often a sticker folder).
    private val pickAudio = registerForActivityResult(
        object : ActivityResultContracts.OpenDocument() {
            override fun createIntent(context: android.content.Context, input: Array<String>) =
                super.createIntent(context, input).putExtra(
                    android.provider.DocumentsContract.EXTRA_INITIAL_URI,
                    android.provider.DocumentsContract.buildRootUri("com.android.providers.media.documents", "audio_root"),
                )
        },
    ) { uri ->
        uri?.let { loadSound(it, displayName(it) ?: getString(R.string.maker_from_file), suggestName = true) }
    }
    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            record()
        } else if (!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            // Turned down for good: only Android's settings can change it now.
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.mic_denied_title)
                .setMessage(R.string.mic_denied_body)
                .setNegativeButton(R.string.close, null)
                .setPositiveButton(R.string.restricted_action) { _, _ ->
                    startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                }
                .show()
        }
    }

    /** Everything that makes the sticker what it is. The same as before means there is nothing to save, or to lose. */
    private fun asItIs(): Any = listOf(photo, sticker, source, effect, trim, louder.isChecked, name.text?.toString()?.trim())

    private val discard = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            val changing = editing != null
            if (changing && asItIs() == asItWas) {
                isEnabled = false
                finish()
                return
            }
            MaterialAlertDialogBuilder(this@SoundMakerActivity)
                .setTitle(if (changing) R.string.maker_leave_title else R.string.maker_discard_title)
                .setMessage(if (changing) R.string.maker_leave_body else R.string.maker_discard_body)
                .setNegativeButton(R.string.maker_keep_editing, null)
                .setPositiveButton(if (changing) R.string.maker_leave else R.string.maker_discard) { _, _ ->
                    isEnabled = false
                    finish()
                }
                .show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(this)
        MadeRepo.init(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_sound_maker)
        Ui.readsLikeTheApp(window.decorView)
        val head = findViewById<View>(R.id.head)
        androidx.core.view.WindowInsetsControllerCompat(window, head).isAppearanceLightStatusBars = false
        app.stickerfind.ui.help.HelpSheet.wire(this, findViewById(R.id.makerInfo), app.stickerfind.ui.help.Topic.SOUND, getColor(R.color.on_header))
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            head.setPadding(head.paddingLeft, bars.top, head.paddingRight, head.paddingBottom)
            v.setPadding(bars.left, 0, bars.right, maxOf(bars.bottom, ime.bottom))
            WindowInsetsCompat.CONSUMED
        }

        stage = findViewById(R.id.stage)
        preview = findViewById(R.id.preview)
        pickPrompt = findViewById(R.id.pickPrompt)
        hear = findViewById(R.id.hear)
        photoControls = findViewById(R.id.photoControls)
        shapes = findViewById(R.id.shapes)
        outlineSwitch = findViewById(R.id.outline)
        soundEditor = findViewById(R.id.soundEditor)
        soundPrompt = findViewById(R.id.soundPrompt)
        playSound = findViewById(R.id.playSound)
        soundLength = findViewById(R.id.soundLength)
        soundRange = findViewById(R.id.soundRange)
        trimHint = findViewById(R.id.trimHint)
        louder = findViewById(R.id.louder)
        name = findViewById(R.id.name)
        save = findViewById(R.id.save)
        missing = findViewById(R.id.missing)

        crop = CropView(this).apply { visibility = View.GONE }
        stage.addView(crop, 0, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        wave = WaveView(this)
        findViewById<FrameLayout>(R.id.waveHolder).addView(wave, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        wave.onTrim = { t, done ->
            trim = t
            renderSound()
            // Hearing the new choice straight away is what makes dragging the window useful.
            if (done) playPreview()
        }

        findViewById<View>(R.id.back).setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        onBackPressedDispatcher.addCallback(this, discard)
        pickPrompt.setOnClickListener { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        findViewById<View>(R.id.pickPhoto).setOnClickListener { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        findViewById<View>(R.id.pickSticker).setOnClickListener { StickerPickSheet.show(this) { s -> loadSticker(s) } }
        findViewById<View>(R.id.record).setOnClickListener { askToRecord() }
        findViewById<View>(R.id.pickAudio).setOnClickListener { pickAudio.launch(arrayOf("audio/*")) }
        findViewById<View>(R.id.pickVideo).setOnClickListener { pickVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
        findViewById<View>(R.id.speak).setOnClickListener {
            Playback.stop()
            SpeakSheet.show(this) { p, words ->
                suggest(words.text)
                useSound(p, getString(R.string.speak_from, words.text), words)
            }
        }
        findViewById<View>(R.id.changeVoice).setOnClickListener {
            Playback.stop()
            SpeakSheet.show(this, said) { p, words -> speakAnew(p, words) }
        }
        findViewById<View>(R.id.readySound).setOnClickListener {
            Playback.stop()
            ReadySoundSheet.show(this) { path, label -> loadSound(label, suggestName = true) { AudioCodec.decodeAsset(this, path) } }
        }
        findViewById<View>(R.id.soundRemove).setOnClickListener {
            Playback.stop()
            pcm = null
            source = null
            loud = null
            said = null
            render()
        }
        playSound.setOnClickListener { if (Playback.playing == KEY) Playback.stop() else playPreview() }
        hear.setOnClickListener { if (Playback.playing == KEY) Playback.stop() else playPreview(times = Playback.TIMES) }
        louder.setOnCheckedChangeListener { _, _ ->
            if (quiet) return@setOnCheckedChangeListener
            renderSound()
            playPreview()
        }
        shapes.check(R.id.shapeRounded)
        shapes.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            crop.shape = when (id) {
                R.id.shapeCircle -> StickerArt.Shape.CIRCLE
                R.id.shapeWhole -> StickerArt.Shape.WHOLE
                else -> StickerArt.Shape.ROUNDED
            }
            findViewById<View>(R.id.cropHint).visibility = if (crop.shape == StickerArt.Shape.WHOLE) View.INVISIBLE else View.VISIBLE
        }
        outlineSwitch.setOnCheckedChangeListener { _, on -> crop.outline = on }
        name.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (name.hasFocus()) nameTouched = true
            }
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })
        save.setOnClickListener { save() }

        // Opened from a sticker's details with "Add a sound": that sticker is the picture.
        intent.getLongExtra(EXTRA_STICKER_ID, -1).takeIf { it >= 0 }?.let { id ->
            Repo.everything.firstOrNull { it.id == id }?.let(::loadSticker)
        }
        // Opened with "Edit" from a finished one: everything about it, ready to be changed.
        intent.getLongExtra(EXTRA_EDIT_ID, -1).takeIf { it >= 0 }?.let { id ->
            MadeRepo.all.firstOrNull { it.id == id }?.let(::loadMade)
        }
        render()
    }

    override fun onStop() {
        Playback.stop()
        super.onStop()
    }

    override fun onDestroy() {
        io.shutdown()
        super.onDestroy()
    }

    // ---- choosing the picture ----

    private fun loadPhoto(uri: Uri) {
        working(true)
        io.execute {
            val bmp = try {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val longest = maxOf(info.size.width, info.size.height)
                    // Enough for any zoom a 512 sticker can use, without filling memory with a 50 MP photo.
                    if (longest > PHOTO_PX) decoder.setTargetSize(maxOf(1, info.size.width * PHOTO_PX / longest), maxOf(1, info.size.height * PHOTO_PX / longest))
                }
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                working(false)
                if (bmp == null) {
                    toast(R.string.maker_photo_failed)
                    return@runOnUiThread
                }
                photo = bmp
                sticker = null
                stickerUri = null
                setAnimated(false)
                crop.bitmap = bmp
                render()
            }
        }
    }

    private fun loadSticker(s: Sticker) {
        working(true)
        io.execute {
            val bytes = try {
                contentResolver.openInputStream(Uri.parse(s.uri))?.use { it.readBytes() }
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                working(false)
                if (bytes == null) {
                    toast(R.string.maker_sticker_failed)
                    return@runOnUiThread
                }
                photo = null
                crop.bitmap = null
                sticker = bytes
                stickerUri = s.uri
                setAnimated(WebpFrames.isAnimated(bytes))
                Thumbs.into(preview, s.uri, dp(320), animated)
                if (!nameTouched && name.text.isNullOrBlank()) {
                    s.tags.ifBlank { s.about.ifBlank { s.text } }.lineSequence().firstOrNull()?.trim()?.take(40)?.let { name.setText(it) }
                }
                render()
            }
        }
    }

    private fun loadMade(m: Made) {
        editing = m
        findViewById<TextView>(R.id.title).setText(R.string.maker_edit_title)
        nameTouched = true
        name.setText(m.name)
        working(true)
        io.execute {
            val read = try {
                File(m.picture).readBytes() to AudioCodec.decode(this, Uri.fromFile(File(m.sound)))
            } catch (e: Throwable) {
                android.util.Log.w("StickerSound", "couldn't open it for changing", e)
                null
            }
            runOnUiThread {
                working(false)
                if (read == null) {
                    toast(R.string.maker_sticker_failed)
                    finish()
                    return@runOnUiThread
                }
                val (bytes, sound) = read
                sticker = bytes
                stickerUri = m.pictureUri
                setAnimated(m.animated)
                Thumbs.into(preview, m.pictureUri, dp(320), animated)
                val words = if (m.said.isEmpty()) null else Said(m.said, m.voice)
                useSound(sound, if (words == null) getString(R.string.maker_from_saved) else getString(R.string.speak_from, words.text), words, play = false)
                // It was trimmed when it was made: all of it is what plays.
                trim = Trim.fitted(Trim(0, sound.durationMs), sound.durationMs, maxMs)
                wave.trim = trim
                render()
                asItWas = asItIs()
                // One that speaks is most likely opened to have it say something else, or in another voice.
                if (words != null) showSound()
            }
        }
    }

    private fun setAnimated(on: Boolean) {
        if (animated == on) return
        animated = on
        val p = pcm ?: return
        // An animated picture allows less sound; shorten the chosen part if it is now too long.
        val fitted = Trim.fitted(trim, p.durationMs, maxMs)
        if (fitted != trim) {
            trim = fitted
            toast(R.string.maker_trimmed_for_animated)
        }
    }

    // ---- choosing the sound ----

    private fun askToRecord() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            record()
            return
        }
        // Said once, before Android's own prompt: why the microphone, and that it is only on while recording.
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.mic_why_title)
            .setMessage(R.string.mic_why_body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.mic_why_continue) { _, _ -> askMic.launch(Manifest.permission.RECORD_AUDIO) }
            .show()
    }

    private fun record() {
        Playback.stop()
        RecordSheet.show(this, RECORD_MAX_MS) { recorded ->
            if (recorded.durationMs < Trim.MIN_MS) {
                toast(R.string.record_too_short)
                return@show
            }
            useSound(recorded, getString(R.string.maker_from_recording))
        }
    }

    private fun suggest(from: String) {
        val now = name.text?.toString().orEmpty()
        if (nameTouched || now.isNotBlank() && now != suggested) return
        suggested = from.trim().take(40)
        name.setText(suggested)
    }

    private fun loadSound(uri: Uri, from: String, suggestName: Boolean) = loadSound(from, suggestName) { AudioCodec.decode(this, uri) }

    private fun loadSound(from: String, suggestName: Boolean, read: () -> Pcm) {
        Playback.stop()
        working(true)
        io.execute {
            val result = try {
                Result.success(read())
            } catch (e: Throwable) {
                Result.failure(e)
            }
            runOnUiThread {
                working(false)
                result.onSuccess { p ->
                    if (suggestName) suggest(from.substringBeforeLast('.'))
                    useSound(p, from)
                }.onFailure { e ->
                    toast(if (e is AudioCodec.NoSound) R.string.maker_no_sound else R.string.maker_sound_failed)
                }
            }
        }
    }

    /** The same sticker with another voice or other words: its effect and loudness carry over, and its name if that was the user's. */
    private fun speakAnew(p: Pcm, words: Said) {
        val same = effect
        val up = louder.isChecked
        suggest(words.text)
        useSound(p, getString(R.string.speak_from, words.text), words, play = same == Effect.NONE && !up)
        if (up) {
            quiet = true
            louder.isChecked = true
            quiet = false
        }
        if (same != Effect.NONE) applyEffect(same) else if (up) playPreview()
    }

    private fun useSound(p: Pcm, from: String, words: Said? = null, play: Boolean = true) {
        said = words
        findViewById<View>(R.id.changeVoice).visibility = if (words == null) View.GONE else View.VISIBLE
        source = p
        effect = Effect.NONE
        shown = Effect.NONE
        renderEffects()
        pcm = p
        loud = null
        soundFrom = from
        quiet = true
        louder.isChecked = false
        quiet = false
        trim = Trim.initial(p.durationMs, maxMs, p.firstSoundMs())
        wave.maxMs = maxMs
        wave.trim = trim
        wave.source = p
        render()
        if (!play && editing != null && asItWas == null) return
        if (play) playPreview()
        showSound()
    }

    /** The editor has just appeared further down; bring it into view. */
    private fun showSound() {
        soundEditor.post { findViewById<android.widget.ScrollView>(R.id.scroll).smoothScrollTo(0, (soundEditor.parent.parent as View).top) }
    }

    private fun renderEffects() {
        val row = findViewById<android.widget.LinearLayout>(R.id.effects)
        row.removeAllViews()
        for (e in Effect.entries) row.addView(Ui.chip(this, getString(EFFECT_NAMES.getValue(e)), e == effect) { applyEffect(e) }, Ui.chipParams(this))
    }

    /** Changes the voice and plays it at once. The part chosen stays the same part of what is being said. */
    private fun applyEffect(e: Effect) {
        val from = source ?: return
        val was = pcm ?: return
        val before = shown
        Playback.stop()
        effect = e
        renderEffects()
        // A whole song takes a moment to work through.
        io.execute {
            val changed = e.on(from)
            runOnUiThread {
                // Unless another effect or sound has been chosen since.
                if (source === from && effect == e && !isDestroyed) changedVoice(changed, was, before, e)
            }
        }
    }

    private fun changedVoice(changed: Pcm, was: Pcm, before: Effect, e: Effect) {
        val back = before == Effect.BACKWARDS
        // Seen from the original: undo the old effect's stretch, then lay the new one's on.
        fun at(ms: Int) = (ms / before.stretch * e.stretch).toInt()
        val whole = trim.startMs <= 0 && trim.endMs >= was.durationMs
        trim = when {
            whole || back != (e == Effect.BACKWARDS) -> Trim.initial(changed.durationMs, maxMs, changed.firstSoundMs())
            else -> Trim.fitted(Trim(at(trim.startMs), at(trim.endMs)), changed.durationMs, maxMs)
        }
        shown = e
        pcm = changed
        loud = null
        wave.trim = trim
        wave.source = changed
        renderSound()
        playPreview()
    }

    /** The sound as it will be saved: turned up if asked. */
    private fun current(): Pcm? {
        val p = pcm ?: return null
        if (!louder.isChecked) return p
        return loud ?: p.louder().also { loud = it }
    }

    private fun playPreview(times: Int = 1) {
        val p = current() ?: return
        val ok = Playback.playPcm(
            this,
            KEY,
            p,
            trim,
            times,
            onPosition = { wave.playheadMs = it },
            onStop = {
                wave.playheadMs = -1
                renderPlaying()
            },
        )
        if (ok) {
            // A moving sticker starts over with its sound, the way it does in the chat.
            (preview.drawable as? android.graphics.drawable.AnimatedImageDrawable)?.let {
                it.stop()
                it.start()
            }
        }
        renderPlaying()
    }

    // ---- saving ----

    private fun save() {
        val p = current() ?: return
        if (photo == null && sticker == null) return
        Playback.stop()
        working(true)
        val label = name.text?.toString()?.trim().orEmpty()
        val clip = p.slice(trim.startMs, trim.endMs).faded()
        val shape = crop.shape
        val outline = crop.outline
        val frame = crop.crop()
        val photo = photo
        val sticker = sticker
        val old = editing
        val words = said
        // A sound nobody touched is kept as it is, rather than squeezed a second time.
        val before = asItWas as? List<*>
        val soundSame = old != null && before != null && before.subList(2, 6) == (asItIs() as List<*>).subList(2, 6)
        io.execute {
            val made = try {
                val exif = StickerArt.exif(label)
                val picture = if (photo != null) {
                    val art = StickerArt.render(photo, frame, shape, outline)
                    StickerArt.encodeStill(art, exif).also { art.recycle() }
                } else {
                    StickerArt.fromSticker(sticker!!, exif)
                }
                MadeRepo.add(
                    this,
                    label,
                    clip.durationMs,
                    WebpFrames.isAnimated(picture),
                    said = words?.text.orEmpty(),
                    voice = words?.voice.orEmpty(),
                    replacing = old,
                    writePicture = { it.writeBytes(picture) },
                    writeSound = { if (soundSame) File(old!!.sound).copyTo(it, overwrite = true) else AudioCodec.encodeAac(clip, it) },
                )
            } catch (e: Throwable) {
                android.util.Log.w("StickerSound", "couldn't save", e)
                null
            }
            runOnUiThread {
                working(false)
                if (made == null) {
                    toast(R.string.maker_save_failed)
                    return@runOnUiThread
                }
                discard.isEnabled = false
                setResult(RESULT_OK, Intent().putExtra(EXTRA_MADE_ID, made.id))
                finish()
            }
        }
    }

    // ---- showing where things stand ----

    private fun render() {
        val hasPicture = photo != null || sticker != null
        val hasSound = pcm != null
        pickPrompt.visibility = if (hasPicture) View.GONE else View.VISIBLE
        crop.visibility = if (photo != null) View.VISIBLE else View.GONE
        preview.visibility = if (sticker != null) View.VISIBLE else View.GONE
        photoControls.visibility = if (photo != null) View.VISIBLE else View.GONE
        hear.visibility = if (hasPicture && hasSound) View.VISIBLE else View.GONE
        soundEditor.visibility = if (hasSound) View.VISIBLE else View.GONE
        soundPrompt.visibility = if (hasSound) View.GONE else View.VISIBLE
        findViewById<MaterialButton>(R.id.record).text = getString(if (hasSound) R.string.maker_record_again else R.string.maker_record)
        renderSound()
        save.isEnabled = hasPicture && hasSound && !busy
        missing.text = when {
            !hasPicture && !hasSound -> getString(R.string.maker_missing_both)
            !hasPicture -> getString(R.string.maker_missing_picture)
            !hasSound -> getString(R.string.maker_missing_sound)
            else -> getString(R.string.maker_ready, WaveView.seconds(trim.lengthMs))
        }
        discard.isEnabled = hasPicture || hasSound
    }

    private fun renderSound() {
        val p = pcm ?: return
        wave.maxMs = maxMs
        if (wave.trim != trim) wave.trim = trim
        soundLength.text = getString(R.string.maker_length, WaveView.seconds(trim.lengthMs), maxMs / 1000)
        soundRange.text = getString(R.string.maker_range, WaveView.seconds(trim.startMs), WaveView.seconds(trim.endMs), soundFrom)
        trimHint.text = getString(
            if (p.durationMs > maxMs) R.string.maker_trim_hint_long else R.string.maker_trim_hint_short,
            maxMs / 1000,
            if (animated) getString(R.string.maker_limit_animated) else getString(R.string.maker_limit_still),
        )
        missing.text = if (photo != null || sticker != null) getString(R.string.maker_ready, WaveView.seconds(trim.lengthMs)) else missing.text
        renderPlaying()
    }

    private fun renderPlaying() {
        val on = Playback.playing == KEY
        playSound.setIconResource(if (on) R.drawable.ic_stop else R.drawable.ic_play)
        playSound.contentDescription = getString(if (on) R.string.maker_stop else R.string.maker_play)
        hear.setImageResource(if (on) R.drawable.ic_stop else R.drawable.ic_volume)
    }

    private fun working(on: Boolean) {
        busy = on
        save.isEnabled = !on && (photo != null || sticker != null) && pcm != null
        save.text = getString(if (on) R.string.maker_working else if (editing != null) R.string.maker_save_changes else R.string.maker_save)
    }

    private fun displayName(uri: Uri): String? = try {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (e: Exception) {
        null
    }

    private fun toast(res: Int) = Toast.makeText(this, res, Toast.LENGTH_LONG).show()

    private fun dp(v: Int) = Ui.dp(this, v)

    companion object {
        const val EXTRA_MADE_ID = "made_id"
        const val EXTRA_STICKER_ID = "sticker_id"

        /** The finished sound sticker to change. */
        const val EXTRA_EDIT_ID = "edit_id"
        const val MAX_STILL_MS = 10_000
        const val MAX_ANIMATED_MS = 5_000
        private const val RECORD_MAX_MS = 30_000
        private const val PHOTO_PX = 2048
        private const val KEY = "maker"
        private val EFFECT_NAMES = mapOf(
            Effect.NONE to R.string.effect_none,
            Effect.HIGH to R.string.effect_high,
            Effect.DEEP to R.string.effect_deep,
            Effect.FAST to R.string.effect_fast,
            Effect.ECHO to R.string.effect_echo,
            Effect.ROBOT to R.string.effect_robot,
            Effect.BACKWARDS to R.string.effect_backwards,
        )
    }
}
