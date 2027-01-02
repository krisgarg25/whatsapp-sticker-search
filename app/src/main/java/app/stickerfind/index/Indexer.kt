package app.stickerfind.index

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.icu.text.Transliterator
import android.net.Uri
import android.os.BatteryManager
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.util.Log
import app.stickerfind.Outbox
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.data.Centre
import app.stickerfind.data.Copies
import app.stickerfind.data.FaceCluster
import app.stickerfind.data.FileEntry
import app.stickerfind.data.Pending
import app.stickerfind.data.Repo
import app.stickerfind.data.Sticker
import app.stickerfind.data.StickerMeta
import app.stickerfind.ml.Clip
import app.stickerfind.ml.Faces
import app.stickerfind.ml.WebpFrames
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

data class IndexState(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    /** What went wrong, as a string resource, so it is said in whichever language the screen speaks. */
    val error: Int? = null,
    /** Holding off for a while to let the phone cool. */
    val resting: Boolean = false,
)

/**
 * Keeps the index in step with the sticker folder: lists it, drops rows for files that are gone,
 * and for anything new reads its text, works out what the picture shows, and finds the faces in it.
 * Everything runs on this device.
 */
object Indexer {
    private const val TAG = "Indexer"
    /** Opening the keyboard or the sheet over and over doesn't re-read the folder each time. */
    private const val MIN_GAP_MS = 2 * 60_000L
    private const val MAX_DEPTH = 3
    private const val MAX_FILE_BYTES = 4 * 1024 * 1024
    private val IMAGE_EXT = setOf("webp", "png", "jpg", "jpeg", "gif")
    private val PROJECTION = arrayOf(
        Document.COLUMN_DOCUMENT_ID,
        Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE,
        Document.COLUMN_LAST_MODIFIED,
        Document.COLUMN_SIZE,
    )

    val state = MutableStateFlow(IndexState())

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val busy = AtomicBoolean(false)

    /** A scan is under way, from listing the folders to reading the last sticker. */
    val working: Boolean get() = busy.get()

    /** Starts a gap in the past, so the first scan isn't skipped when the app opens within minutes of the phone starting. */
    @Volatile
    private var lastScan = -MIN_GAP_MS

    /** Cheap to call often: it does nothing if a scan is running or one finished moments ago. */
    fun kick(ctx: Context, force: Boolean = false) {
        val app = ctx.applicationContext
        if (!force && SystemClock.elapsedRealtime() - lastScan < MIN_GAP_MS) return
        scope.launch { runOnce(app) }
    }

    /**
     * Android freezes an app soon after it leaves the screen, and reading a big folder takes minutes.
     * A job of ours keeps it running: this stays in the job until the reading under way is done, or
     * does the reading if there is none.
     */
    fun carryOn(app: Context, shouldStop: () -> Boolean) {
        if (busy.get()) {
            while (busy.get() && !shouldStop()) Thread.sleep(500)
        } else {
            runOnce(app, shouldStop)
        }
    }

    /** How many stickers are still to be read. */
    fun left(app: Context): Int = try {
        Repo.init(app)
        Repo.db.pending().size
    } catch (e: Exception) {
        0
    }

    /** Blocking. Call from a background thread. [shouldStop] is asked between stickers. */
    fun runOnce(app: Context, shouldStop: () -> Boolean = { false }) {
        if (!busy.compareAndSet(false, true)) return
        // Background priority keeps this on the phone's efficiency cores: slower, but cool and out of the way.
        val tid = Process.myTid()
        val before = Process.getThreadPriority(tid)
        Process.setThreadPriority(tid, Process.THREAD_PRIORITY_BACKGROUND)
        try {
            lastScan = SystemClock.elapsedRealtime()
            scan(app, shouldStop)
        } catch (e: Throwable) {
            Log.w(TAG, "scan failed", e)
            state.value = IndexState(error = R.string.problem_reading)
        } finally {
            Process.setThreadPriority(tid, before)
            busy.set(false)
        }
    }

    private fun scan(app: Context, shouldStop: () -> Boolean) {
        Repo.init(app)
        val tree = Prefs.treeUri(app) ?: return
        val files = listTree(app, tree, Sticker.CHATS)
        if (files == null) {
            state.value = IndexState(error = R.string.problem_folder)
            return
        }
        val found = ArrayList(files)
        val sources = HashSet<Int>()
        // An empty listing is more likely a hiccup than a wiped folder; don't throw away tags over it.
        if (files.isNotEmpty()) sources.add(Sticker.CHATS)
        var changed = false

        val packs = Prefs.packsUri(app)
        if (packs == null) {
            changed = Repo.db.deleteSource(Sticker.PACKS)
        } else {
            // That folder also holds pack icons as PNGs; only the stickers themselves are WebP.
            val pack = listTree(app, packs, Sticker.PACKS)?.filter { it.name.endsWith(".webp", ignoreCase = true) }
            if (!pack.isNullOrEmpty()) {
                found.addAll(pack)
                sources.add(Sticker.PACKS)
            }
        }
        val more = Prefs.moreFolders(app)
        if (more.isEmpty()) {
            if (Repo.db.deleteSource(Sticker.ADDED)) changed = true
        } else {
            val lists = more.map { listTree(app, it, Sticker.ADDED) }
            for (list in lists) {
                // A folder of photos would take hours and find no stickers; the newest few thousand will do.
                list.orEmpty().filter { it.size in 1..MAX_FILE_BYTES }.sortedByDescending { it.modified }.take(Folders.MOST).let(found::addAll)
            }
            // Stickers are only dropped for being gone when every one of these folders could be looked at.
            if (lists.none { it == null }) sources.add(Sticker.ADDED)
        }
        if (sources.isNotEmpty() && Repo.db.syncFiles(found, sources)) changed = true

        // WhatsApp names each sticker in its own collection by a fingerprint of the file. Matching
        // those names against our files' fingerprints says which of ours it has kept.
        val savedTree = Prefs.savedUri(app)
        if (savedTree != null) {
            val names = listNames(app, savedTree)
            if (names != null && Repo.db.setSaved(names)) changed = true
            for (p in Repo.db.missingHashes()) {
                val bytes = readHead(app, Uri.parse(p.uri)) ?: continue
                Repo.db.setHash(p.id, fingerprint(bytes))
                changed = true
            }
            // An empty listing is more likely a hiccup than an emptied collection; don't drop copies over it.
            if (keepSaved(app, dropUnsaved = !names.isNullOrEmpty())) changed = true
        } else if (Repo.db.setSaved(emptySet())) {
            changed = true
        }
        if (readMeta(app, shouldStop)) changed = true
        if (Outbox.noteFitted(app)) changed = true
        if (changed) Repo.reload()

        val pending = Repo.db.pending()
        if (pending.isEmpty()) {
            state.value = IndexState()
            return
        }
        state.value = IndexState(running = true, done = 0, total = pending.size)
        val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val hindi = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        val centres = Repo.db.centres()
        var modelProblem: Int? = null
        val strikes = Strikes(File(app.noBackupFilesDir, "reading"))
        val began = SystemClock.elapsedRealtime()
        val cpuBefore = Process.getElapsedCpuTime()
        var read = 0
        var copied = 0
        timings.clear()
        try {
            for ((i, p) in pending.withIndex()) {
                if (shouldStop() || !waitUntilComfortable(app, i, pending.size)) break
                val started = SystemClock.elapsedRealtime()
                if (!strikes.begin(p.id)) {
                    // The app died in the middle of this one every time it was tried: leave it be.
                    Log.w(TAG, "giving up on ${p.uri}: it stopped the app ${Strikes.MOST} times")
                    Repo.db.setUnusable(p.id)
                    continue
                }
                try {
                    if (Repo.db.copyReading(p.id)) {
                        // The very same picture as one that has been read: nothing new to find in it.
                        copied++
                        strikes.done()
                        state.value = IndexState(running = true, done = i + 1, total = pending.size)
                        continue
                    }
                    indexOne(app, p, latin, hindi, centres)?.let { modelProblem = it }
                    read++
                } catch (e: Throwable) {
                    // Not a picture we can show (WhatsApp's packs include animations in another format),
                    // or one that needs more memory than there is.
                    Log.w(TAG, "skipping ${p.uri}: $e")
                    Repo.db.setUnusable(p.id)
                }
                strikes.done()
                state.value = IndexState(running = true, done = i + 1, total = pending.size)
                if ((i + 1) % 20 == 0) Repo.reload()
                if ((i + 1) % 40 == 0) Log.i(TAG, "$read so far, ${Process.getElapsedCpuTime() - cpuBefore} ms of processor time; $timings")
                // Rest after each sticker, so the processor is never flat out for minutes: on battery half as
                // long as the sticker took, on the charger an eighth. If the phone warms all the same, waitUntilComfortable stops.
                val took = SystemClock.elapsedRealtime() - started
                Thread.sleep(if (charging(app)) (took / 8).coerceIn(10, 200) else (took / 2).coerceIn(30, 600))
            }
        } finally {
            Log.i(
                TAG,
                "read $read and copied $copied of ${pending.size} in ${SystemClock.elapsedRealtime() - began} ms, " +
                    "${Process.getElapsedCpuTime() - cpuBefore} ms of processor time; $timings",
            )
            latin.close()
            hindi.close()
            Clip.releaseVision()
            Faces.release()
            // The ones just read have their fingerprints now, so the saved ones among them can be copied.
            if (savedTree != null) {
                try {
                    keepSaved(app, dropUnsaved = false)
                } catch (e: Exception) {
                    Log.w(TAG, "couldn't keep saved stickers", e)
                }
            }
            Repo.db.dropEmptyPeople()
            Repo.reload()
            state.value = IndexState(error = modelProblem)
        }
    }

    /**
     * WhatsApp deletes a sticker's file along with the chat it was in, even when the sticker is one
     * of the user's favourites. So every sticker WhatsApp has saved gets a copy in this app's own
     * storage while its file is still there, and [app.stickerfind.data.StickerDb.syncFiles] carries
     * on from that copy once the file has gone. Returns true if the list of stickers changed.
     */
    private fun keepSaved(app: Context, dropUnsaved: Boolean): Boolean {
        val dir = File(app.filesDir, KEPT_DIR)
        dir.mkdirs()
        for (p in Repo.db.toKeep()) {
            val bytes = readHead(app, Uri.parse(p.uri)) ?: continue
            val copy = File(dir, "${p.id}.webp")
            try {
                copy.writeBytes(bytes)
            } catch (e: IOException) {
                Log.w(TAG, "couldn't keep ${p.uri}: ${e.message}")
                continue
            }
            Repo.db.setKept(p.id, Uri.fromFile(copy).toString())
        }
        // Back in a chat: the folder's file takes over again. No longer saved in WhatsApp: nothing to keep it for.
        var changed = Repo.db.foldKeptIntoLive()
        if (dropUnsaved && Repo.db.dropKeptNotSaved()) changed = true
        val wanted = Repo.db.keptUris()
        dir.listFiles()?.forEach { if (Uri.fromFile(it).toString() !in wanted) it.delete() }
        return changed
    }

    /**
     * Reads what WhatsApp wrote into each new sticker file: whether it is a sound sticker, and
     * what its maker called it. Only the file's metadata is looked at, so this is quick, and it
     * runs before the slow text and picture work so sound stickers show up straight away.
     * Returns true if any sticker was read.
     */
    private fun readMeta(app: Context, shouldStop: () -> Boolean): Boolean {
        val todo = Repo.db.missingMeta()
        for (p in todo) {
            if (shouldStop()) return true
            val bytes = readHead(app, Uri.parse(p.uri))
            val meta = try {
                bytes?.let { StickerMeta.read(it) }
            } catch (e: Throwable) {
                // One file that makes no sense mustn't keep all the others from being read.
                Log.w(TAG, "can't make out the details of ${p.uri}: $e")
                null
            }
            Repo.db.setMeta(p.id, meta?.soundSha.orEmpty(), meta?.searchText.orEmpty(), bytes?.let(::fingerprint), bytes?.let(Copies::look), bytes?.let(WebpFrames::moves))
        }
        if (todo.isNotEmpty()) Log.i(TAG, "read the metadata of ${todo.size} stickers")
        return todo.isNotEmpty()
    }

    private fun charging(app: Context) = (app.getSystemService(Context.BATTERY_SERVICE) as BatteryManager).isCharging

    /**
     * Holds off as soon as the phone starts to warm, and stops for now if the battery is low and
     * it isn't charging (the rest is picked up next time). Returns false to stop.
     */
    private fun waitUntilComfortable(app: Context, done: Int, total: Int): Boolean {
        val power = app.getSystemService(Context.POWER_SERVICE) as PowerManager
        val battery = app.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        if (!battery.isCharging) {
            val level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (level in 1 until LOW_BATTERY_PERCENT) {
                Log.i(TAG, "battery at $level%, leaving ${total - done} stickers for later")
                return false
            }
        }
        var waited = 0L
        while (power.currentThermalStatus >= WARM && waited < MAX_COOL_MS) {
            state.value = IndexState(running = true, done = done, total = total, resting = true)
            Thread.sleep(COOL_STEP_MS)
            waited += COOL_STEP_MS
        }
        // Still warm after a long wait: stop rather than push on. The next scan carries on.
        return power.currentThermalStatus < WARM
    }

    /** The first sign of heat ("light" throttling), not the point where the phone is already struggling. */
    private const val WARM = PowerManager.THERMAL_STATUS_LIGHT

    /** Returns what to say if the picture or face model couldn't run; the sticker's text is indexed regardless. */
    private fun indexOne(
        app: Context,
        p: Pending,
        latin: TextRecognizer,
        hindi: TextRecognizer,
        centres: MutableList<Centre>,
    ): Int? {
        val uri = Uri.parse(p.uri)
        var mark = SystemClock.elapsedRealtime()
        fun lap(what: String) {
            val now = SystemClock.elapsedRealtime()
            timings[what] = (timings[what] ?: 0) + now - mark
            mark = now
        }
        val bytes = readHead(app, uri)
        if (bytes != null) Repo.db.setHash(p.id, fingerprint(bytes))
        val animated = bytes != null && WebpFrames.isAnimated(bytes)
        // For an animation, look at the start, middle and end: the caption often arrives late.
        val frames = (if (animated) WebpFrames.sample(bytes!!) else null)
            ?: listOf(Thumbs.decode(app, uri, 640) ?: throw IOException("can't decode"))
        lap("opening")

        val english = LinkedHashSet<String>()
        val hindiLines = LinkedHashSet<String>()
        val read = ArrayList<IntArray>()
        for (frame in frames) {
            // Most animations keep their caption still while the picture wiggles; reading it once is enough.
            val look = glance(frame)
            if (read.any { sameAtAGlance(it, look) }) continue
            read.add(look)
            val found = readText(frame, latin, hindi)
            english.addAll(found.english)
            hindiLines.addAll(found.hindi)
        }
        val hindiText = hindiLines.joinToString("\n")
        val text = (english + hindiLines).joinToString("\n")

        lap("words")

        // The middle frame stands for the whole sticker when judging what, and who, is in it.
        val picture = flatten(frames[frames.size / 2], Color.WHITE)
        var problem: Int? = null
        var embed: FloatArray? = null
        var group = ""
        try {
            embed = Clip.imageEmbedding(app, picture)
            group = Clip.groupOf(app, embed)
        } catch (e: Throwable) {
            Log.w(TAG, "picture model failed", e)
            problem = R.string.problem_pictures
        }
        lap("picture")
        try {
            Repo.db.clearFaces(p.id)
            val faces = Faces.find(app, picture)
            // A detected face is firmer evidence of a person than the picture model's guess.
            if (faces.isNotEmpty() && group in VAGUE_GROUPS) group = "People"
            for (face in faces) {
                val at = FaceCluster.match(face.embed, centres.map { it.vector })
                val person = if (at >= 0) {
                    centres[at].also {
                        it.vector = FaceCluster.absorb(it.vector, it.count, face.embed)
                        it.count++
                        Repo.db.updateCentre(it)
                    }
                } else {
                    Centre(Repo.db.addPerson(face.embed), face.embed, 1).also { centres.add(it) }
                }
                Repo.db.addFace(p.id, person.id, face.box)
            }
        } catch (e: Throwable) {
            Log.w(TAG, "face model failed", e)
            problem = problem ?: R.string.problem_faces
        }

        lap("faces")
        Repo.db.setIndexed(p.id, text, romanise(hindiText), group, animated && WebpFrames.moves(bytes!!), embed)
        return problem
    }

    /** Where the time went, in milliseconds, for the log line at the end of a run. */
    private val timings = LinkedHashMap<String, Long>()

    private val VAGUE_GROUPS = setOf("", "Emoji", "Words", "Things")
    private const val DARK = 0xFF202020.toInt()
    private const val GREY = 0xFF808080.toInt()
    private const val MIN_CONFIDENCE = 0.35f
    // Measured on test stickers: right readings scored 0.72-0.84, wrong ones 0.33-0.63.
    private const val SURE_CONFIDENCE = 0.7f
    private const val GLANCE = 12
    private const val LOW_BATTERY_PERCENT = 20
    private const val COOL_STEP_MS = 10_000L
    private const val MAX_COOL_MS = 120_000L
    private const val KEPT_DIR = "kept"

    /** [sure] means every line found was read with high confidence and none had to be thrown away. */
    private class Reading(val lines: List<String>, val score: Float, val sure: Boolean)

    private class TextFound(val english: List<String>, val hindi: List<String>)

    private fun readText(src: Bitmap, latin: TextRecognizer, hindi: TextRecognizer): TextFound {
        // Stickers are mostly transparent, and which backdrop makes the lettering legible depends
        // on the sticker (white text needs dark, black text needs light, outlined text varies).
        // Read it on white first; only if that isn't convincing, read it on dark and keep
        // whichever the recogniser is surer about.
        val onLight = read(latin, flatten(src, Color.WHITE))
        var english = onLight
        // With nothing see-through the backdrop never shows: the same picture would be read again.
        val solid = isSolid(src)
        if (!onLight.sure && !solid) {
            val onDark = read(latin, flatten(src, DARK))
            if (onDark.score > onLight.score) english = onDark
        }
        // A confident, clean English reading leaves nothing for the Hindi model to add. Anything
        // else (no text, or lines the English model stumbled on) may be Hindi, so it gets one
        // look, on mid-grey, where light and dark lettering both stand out.
        if (english.sure) return TextFound(english.lines, emptyList())
        // The Hindi model also returns Latin and the odd stray glyph; keep only real Hindi lines.
        return TextFound(english.lines, read(hindi, flatten(src, GREY)).lines.filter(::isHindi))
    }

    /** [Reading.score] counts confidently-read characters, so longer and surer both win. */
    private fun read(recognizer: TextRecognizer, bmp: Bitmap): Reading {
        val result = Tasks.await(recognizer.process(InputImage.fromBitmap(bmp, 0)))
        val all = result.textBlocks.flatMap { it.lines }
        val kept = all.filter { it.confidence >= MIN_CONFIDENCE }
        if (Log.isLoggable(TAG, Log.DEBUG)) {
            all.forEach { Log.d(TAG, "line %.2f %s".format(it.confidence, it.text)) }
        }
        return Reading(
            lines = kept.map { it.text.trim() },
            score = kept.sumOf { (it.text.length * it.confidence).toDouble() }.toFloat(),
            sure = all.isNotEmpty() && all.all { it.confidence >= SURE_CONFIDENCE },
        )
    }

    /** A 12x12 thumbnail of brightness and opacity: enough to tell "same picture" from "different". */
    private fun glance(bmp: Bitmap): IntArray {
        val small = Bitmap.createScaledBitmap(bmp, GLANCE, GLANCE, true)
        val px = IntArray(GLANCE * GLANCE)
        small.getPixels(px, 0, GLANCE, 0, 0, GLANCE, GLANCE)
        return IntArray(px.size) { i ->
            val p = px[i]
            val alpha = Color.alpha(p)
            (Color.red(p) * 3 + Color.green(p) * 6 + Color.blue(p)) / 10 * alpha / 255
        }
    }

    private fun sameAtAGlance(a: IntArray, b: IntArray): Boolean {
        var diff = 0
        for (i in a.indices) diff += kotlin.math.abs(a[i] - b[i])
        return diff / a.size < 4
    }

    /** Not a single see-through dot in it. */
    private fun isSolid(bmp: Bitmap): Boolean {
        if (!bmp.hasAlpha()) return true
        val row = IntArray(bmp.width)
        for (y in 0 until bmp.height) {
            bmp.getPixels(row, 0, bmp.width, 0, y, bmp.width, 1)
            if (row.any { it ushr 24 != 255 }) return false
        }
        return true
    }

    private fun isHindi(line: String) = line.count { it in 'ऄ'..'ह' } >= 2

    private fun flatten(src: Bitmap, background: Int): Bitmap {
        // Small text reads better enlarged.
        val scale = if (maxOf(src.width, src.height) < 384) 2 else 1
        val out = Bitmap.createBitmap(src.width * scale, src.height * scale, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(background)
        c.scale(scale.toFloat(), scale.toFloat())
        c.drawBitmap(src, 0f, 0f, null)
        return out
    }

    /**
     * Hindi to the Latin spelling people actually type: "क्या कर रहा है" -> "kya kar raha hai".
     * ICU gives a scholarly transliteration; this bends it toward chat spelling. It's approximate.
     */
    private fun romanise(s: String): String {
        if (s.isBlank()) return ""
        val iso = try {
            Transliterator.getInstance("Devanagari-Latin").transliterate(s)
        } catch (e: Exception) {
            return ""
        }
        return java.text.Normalizer.normalize(iso.lowercase(), java.text.Normalizer.Form.NFC)
            .replace("m̐", "n")
            .replace('ṁ', 'n') // anusvara
            .replace('ṃ', 'n')
            .replace("ś", "sh")
            .replace("ṣ", "sh")
            .replace("ch", "\u0001")
            .replace("c", "ch")
            .replace("\u0001", "chh")
            .split(Regex("\\s+"))
            // Hindi drops the trailing short "a" that the script implies: "kara" is said "kar".
            .joinToString(" ") { w -> if (w.length > 2 && w.endsWith("a")) w.dropLast(1) else w }
    }

    /** The whole file if it's a sane size for a sticker, else null (and it's treated as a still image). */
    private fun readHead(app: Context, uri: Uri): ByteArray? = try {
        app.contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(1 shl 16)
            while (out.size() <= MAX_FILE_BYTES) {
                val n = input.read(chunk)
                if (n < 0) break
                out.write(chunk, 0, n)
            }
            if (out.size() > MAX_FILE_BYTES) null else out.toByteArray()
        }
    } catch (e: Exception) {
        null
    }

    /** Null means the folder couldn't be read at all, as opposed to being empty. */
    /** The way WhatsApp names a sticker in its own collection: SHA-256 of the file, in base 64 with "-" for "/". */
    internal fun fingerprint(bytes: ByteArray): String =
        java.util.Base64.getEncoder().encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(bytes)).replace('/', '-')

    /** The fingerprints in WhatsApp's sticker backup, read off the file names. Null if the folder can't be listed. */
    private fun listNames(app: Context, tree: Uri): Set<String>? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        return try {
            app.contentResolver.query(children, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                val out = HashSet<String>()
                while (c.moveToNext()) {
                    val name = c.getString(0) ?: continue
                    // "<fingerprint>.webp.crypt14": the fingerprint ends at its "=" padding.
                    val end = name.indexOf('=')
                    if (end > 0) out.add(name.substring(0, end + 1))
                }
                out
            }
        } catch (e: Exception) {
            Log.w(TAG, "can't list WhatsApp's saved stickers", e)
            null
        }
    }

    private fun listTree(app: Context, tree: Uri, source: Int): List<FileEntry>? {
        val out = ArrayList<FileEntry>()
        val queue = ArrayDeque<Pair<String, Int>>()
        queue.add(DocumentsContract.getTreeDocumentId(tree) to 0)
        while (queue.isNotEmpty()) {
            val (docId, depth) = queue.removeFirst()
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
            val cursor = try {
                app.contentResolver.query(children, PROJECTION, null, null, null)
            } catch (e: Exception) {
                Log.w(TAG, "can't list $docId", e)
                null
            }
            if (cursor == null) {
                if (depth == 0) return null
                continue
            }
            cursor.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2) ?: ""
                    if (mime == Document.MIME_TYPE_DIR) {
                        if (depth < MAX_DEPTH) queue.add(id to depth + 1)
                        continue
                    }
                    if (name.substringAfterLast('.', "").lowercase() !in IMAGE_EXT) continue
                    out.add(
                        FileEntry(
                            uri = DocumentsContract.buildDocumentUriUsingTree(tree, id).toString(),
                            name = name,
                            modified = c.getLong(3),
                            size = c.getLong(4),
                            source = source,
                        ),
                    )
                }
            }
        }
        return out
    }
}
