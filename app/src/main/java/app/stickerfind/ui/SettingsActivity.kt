package app.stickerfind.ui

import android.app.StatusBarManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.util.TypedValue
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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.stickerfind.Outbox
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.StickerTile
import app.stickerfind.ads.Ads
import app.stickerfind.ads.DayOff
import app.stickerfind.ads.VideoAd
import app.stickerfind.bubble.BubbleService
import app.stickerfind.data.Repo
import app.stickerfind.data.Sticker
import app.stickerfind.index.Folders
import app.stickerfind.index.Indexer
import app.stickerfind.pack.OwnPacks
import app.stickerfind.pack.WhatsApp
import app.stickerfind.ui.help.HelpSheet
import app.stickerfind.ui.help.Topic
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.radiobutton.MaterialRadioButton
import java.util.concurrent.Executors

/** Everything the user can choose: how stickers are sent, how the sheet and button look, and the library. */
class SettingsActivity : AppCompatActivity() {

    private val io = Executors.newSingleThreadExecutor()
    private lateinit var scroll: ScrollView
    private lateinit var column: LinearLayout
    private var preparing = false
    private var prepareNote: String? = null
    private var prepareSummary: TextView? = null

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            Prefs.setTreeUri(this, uri)
            Indexer.kick(this, force = true)
            build()
        }
    }

    private val pickPacks = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            Prefs.setPacksUri(this, uri)
            Indexer.kick(this, force = true)
            build()
        }
    }

    private val pickMore = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@registerForActivityResult
        val place = Folders.place(uri)
        val have = listOfNotNull(Prefs.treeUri(this), Prefs.packsUri(this)) + Prefs.moreFolders(this)
        if (have.any { Folders.overlap(Folders.place(it), place) }) {
            Toast.makeText(this, R.string.folder_already, Toast.LENGTH_LONG).show()
            return@registerForActivityResult
        }
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        Prefs.setMoreFolders(this, Prefs.moreFolders(this) + uri)
        Indexer.kick(this, force = true)
        build()
    }

    private val pickSaved = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@registerForActivityResult
        // Only that one folder tells us anything; any other would just match nothing.
        if (!isSavedFolder(uri)) {
            Toast.makeText(this, R.string.more_saved_wrong, Toast.LENGTH_LONG).show()
            return@registerForActivityResult
        }
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        Prefs.setSavedUri(this, uri)
        Indexer.kick(this, force = true)
        build()
    }

    private val repoListener: () -> Unit = { if (!isDestroyed) build() }

    private val toWhatsApp = AddToWhatsApp(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        Repo.init(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.color(context, com.google.android.material.R.attr.colorSurface))
        }
        val head = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.bg_header)
            addView(
                MaterialToolbar(context).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    setTitle(R.string.settings)
                    setTitleTextColor(getColor(R.color.on_header))
                    setNavigationIcon(R.drawable.ic_back)
                    setNavigationIconTint(getColor(R.color.on_header))
                    setNavigationContentDescription(R.string.back)
                    setNavigationOnClickListener { finish() }
                },
                FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT),
            )
        }
        root.addView(head, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), dp(32))
        }
        scroll = ScrollView(this).apply {
            clipToPadding = false
            addView(column, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        root.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        setContentView(root)
        WindowInsetsControllerCompat(window, root).isAppearanceLightStatusBars = false
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            head.setPadding(0, bars.top, 0, dp(8))
            v.setPadding(bars.left, 0, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }

        if (intent.getBooleanExtra(EXTRA_PREPARE, false)) prepareAll()
    }

    override fun onStart() {
        super.onStart()
        // Counts on this screen change as folders are read.
        Repo.addListener(repoListener)
    }

    override fun onStop() {
        Repo.removeListener(repoListener)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        // The keyboard and the helper are switched on in Android's own settings; show what's true now.
        build()
        // The helper reports in a moment after this screen comes back.
        scroll.postDelayed({ if (!isDestroyed) build() }, 700)
    }

    override fun onDestroy() {
        io.shutdown()
        super.onDestroy()
    }

    // ---- the screen ----

    private fun build() {
        val keep = scroll.scrollY
        column.removeAllViews()
        prepareSummary = null

        val keyboard = Setup.keyboardOn(this)
        val helper = Setup.helperOn
        column.addView(sendingCard(keyboard, helper), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(16) })

        section(
            R.drawable.ic_send, Topic.BUTTON, "Sending",
            row(
                "Sticker keyboard",
                if (keyboard) "You never type on it. It is how Android lets a sticker into a chat." else "Needed to put a sticker straight into a chat. You never type on it.",
                good = keyboard,
            ) { Setup.openKeyboardSettings(this) },
            row(
                "Helper",
                if (helper) "Delivers the sticker you pick, and can show the round button." else "Needed to send for you. Open Accessibility, then “Installed apps”, then “Sticker Search button”.",
                good = helper,
            ) { Setup.openHelperSettings(this) },
            if (helper) null else row("Helper switch greyed out?", "Android blocks it for some installs. Tap the greyed-out switch once first, then see how to allow it.") { Setup.explainRestricted(this) },
            switchRow(
                "Keep stickers open after sending",
                "Send as many as you like, then tap the message box to type again. Turn off to go back to your keyboard after each one.",
                Prefs.stayOpen(this),
            ) { Prefs.setStayOpen(this, it) },
        )

        val sizes = listOf(Prefs.SMALL, Prefs.MEDIUM, Prefs.LARGE)
        val sizeLabels = listOf("Small", "Medium", "Large")
        val bubble = Prefs.bubbleOn(this)
        section(
            R.drawable.ic_sticker, Topic.HOLD, "Ways to open your stickers",
            switchRow(
                "Round button above the keyboard",
                when {
                    !helper -> "Needs the helper to be on."
                    bubble -> "Shows in WhatsApp whenever the keyboard is up. Tap it for your stickers."
                    else -> "Hidden. The helper still sends what you pick; open your stickers one of the other ways."
                },
                bubble,
                enabled = helper,
                rebuild = true,
            ) {
                Prefs.setBubbleOn(this, it)
                BubbleService.refresh()
            },
            choiceRow(
                "A tap on it opens",
                listOf(Prefs.BUBBLE_SEARCH, Prefs.BUBBLE_STICKERS),
                listOf("Search", "All stickers"),
                listOf(
                    "The search sheet, typed with your own keyboard.",
                    "Your stickers in the keyboard's place, with the chat in full view.",
                ),
                Prefs.bubbleOpens(this),
                enabled = helper && bubble,
            ) { Prefs.setBubbleOpens(this, it) },
            choiceRow("Button size", sizes, sizeLabels, null, Prefs.bubbleSize(this), enabled = helper && bubble) {
                Prefs.setBubbleSize(this, it)
                BubbleService.refresh()
            },
            row("Move the button back", "You can drag it anywhere. This returns it to where it started.", enabled = helper && bubble) {
                Prefs.setBubblePosition(this, -1, -1)
                BubbleService.refresh()
                Toast.makeText(this, "Button moved back", Toast.LENGTH_SHORT).show()
            },
            switchRow(
                "“Find sticker” when you select text",
                "Type a word in any chat, select it, and choose Find sticker (it may be under ⋮). Works with any keyboard.",
                entryOn(FROM_SELECTION),
            ) { setEntry(FROM_SELECTION, it) },
            switchRow(
                "Sticker Search in the Share menu",
                "For apps whose text-selection menu doesn't offer Find sticker.",
                entryOn(FROM_SHARE),
            ) { setEntry(FROM_SHARE, it) },
            row(
                "Button in Quick Settings",
                "Swipe down from the top of the screen and tap “Stickers”, in any app. Needs no permission.",
            ) { addTile() },
            row("How to use the app", "Every feature as a short demo, and a box to try it in.") { startActivity(Intent(this, GuideActivity::class.java)) },
        )

        section(
            R.drawable.ic_search, Topic.SEARCH, "Sticker sheet",
            choiceRow(
                "Opens",
                listOf(Prefs.OPEN_TYPING, Prefs.OPEN_BROWSING),
                listOf("Ready to type", "Ready to browse"),
                listOf(
                    "Your keyboard stays up while you search, and is still up in the chat after you send.",
                    "Taller, with the keyboard down until you tap the search box. It stays down after you send.",
                ),
                Prefs.sheetOpens(this),
            ) { Prefs.setSheetOpens(this, it) },
            choiceRow("Sticker size", sizes, sizeLabels, listOf("More on screen at once.", "", "Easier to see and tap."), Prefs.sheetSize(this)) {
                Prefs.setSheetSize(this, it)
            },
            switchRow(
                "Show people's faces",
                "A row of the people found in your stickers. Tap a face to see only theirs.",
                Prefs.facesInSheet(this),
            ) { Prefs.setFacesInSheet(this, it) },
            switchRow(
                "Play animations while browsing",
                "Turn off to save battery; stickers still move once sent.",
                Prefs.playInLists(this),
            ) { Prefs.setPlayInLists(this, it) },
        )

        val forms = listOf(Prefs.AS_STICKER, Prefs.AS_GIF, Prefs.AS_WEBP)
        val formLabels = listOf("WhatsApp sticker", "GIF", "Plain animated image")
        val formNotes = listOf(
            "Goes in directly, with a see-through background.",
            "WhatsApp shows a preview first, and the background turns solid.",
            "For chat apps that take neither of the others.",
        )
        val fit = Prefs.fit(this)
        val asSticker = Prefs.animatedAs(this) == Prefs.AS_STICKER
        val prepared = Outbox.fittedBytes(this)
        section(
            R.drawable.ic_play, Topic.FIT, "Animated stickers",
            choiceRow("Send as", forms, formLabels, formNotes, Prefs.animatedAs(this)) { Prefs.setAnimatedAs(this, it) },
            switchRow(
                "Fit stickers to WhatsApp's rules",
                "WhatsApp only plays a sticker from another app if it is exactly 512 × 512 and under 500 KB. " +
                    "Many of yours aren't, and arrive frozen or get refused. This fixes them before sending; your originals aren't touched.",
                fit,
                rebuild = true,
            ) { Prefs.setFit(this, it) },
            choiceRow(
                "Small stickers",
                listOf("enlarge", "exact"),
                listOf("Enlarge to full size", "Keep exact pixels"),
                listOf("Looks the same size in the chat as it always did.", "No quality lost, but it shows up smaller in the chat."),
                if (Prefs.enlargeSmall(this)) "enlarge" else "exact",
                enabled = fit && asSticker,
            ) { Prefs.setEnlargeSmall(this, it == "enlarge") },
            switchRow(
                "Get stickers ready in the background",
                "So the first send of each one isn't slow.",
                Prefs.prepareAhead(this),
                enabled = fit,
            ) { Prefs.setPrepareAhead(this, it) },
            row(
                if (preparing) "Getting stickers ready…" else "Get all stickers ready now",
                prepareNote ?: "Fits every sticker that needs it, so none is slow the first time.",
                enabled = fit && !preparing,
                summaryInto = { prepareSummary = it },
            ) { prepareAll() },
            if (prepared == 0L || preparing) {
                null
            } else {
                row("Clear prepared stickers", "Using ${megabytes(prepared)}. They are made again when needed.") {
                    Outbox.clearFitted(this)
                    prepareNote = null
                    Toast.makeText(this, "Prepared stickers cleared", Toast.LENGTH_SHORT).show()
                    build()
                }
            },
        )

        val folder = Setup.hasFolder(this)
        val running = Indexer.state.value.running
        val everything = Repo.everything
        val chats = everything.count { it.source == Sticker.CHATS }
        val packs = everything.count { it.source == Sticker.PACKS }
        val saved = everything.count { it.saved }
        val kept = everything.count { it.source == Sticker.KEPT }
        val packsOn = Prefs.packsUri(this) != null
        val savedOn = Prefs.savedUri(this) != null
        section(
            R.drawable.ic_folder, Topic.GROUPS, "Your stickers",
            row(
                "Stickers from your chats",
                if (folder) "$chats stickers you've sent or received. Tap to choose a different folder." else "Not chosen yet. Tap to choose the “WhatsApp Stickers” folder.",
                good = folder,
                offLabel = "Choose",
            ) { pickFolder.launch(whatsAppFolder(this, "Media/WhatsApp Stickers")) },
            row(
                "WhatsApp's own packs",
                when {
                    !packsOn -> "Stickers from packs you added in WhatsApp's sticker shop. Tap, then choose “WhatsApp Backup Excluded Stickers”."
                    packs == 0 && running -> "Reading them now…"
                    else -> "$packs stickers. Tap to stop showing them."
                },
                enabled = folder,
                good = packsOn,
                offLabel = "Add",
            ) {
                if (!packsOn) {
                    pickPacks.launch(whatsAppFolder(this, "Media/WhatsApp Backup Excluded Stickers"))
                } else {
                    release(Prefs.packsUri(this))
                    Prefs.setPacksUri(this, null)
                    Indexer.kick(this, force = true)
                    build()
                }
            },
            row(
                "Know which ones WhatsApp has saved",
                when {
                    !savedOn -> "Your favourites, recent ones and ones you made. WhatsApp keeps that list to itself, but its backup folder names them. Tap, then choose “Backups”, then “Stickers”."
                    saved == 0 && running -> "Checking now…"
                    else -> "$saved of your stickers are saved in WhatsApp. They get a “Saved” group, and stay here even if their chat is deleted" +
                        (if (kept > 0) " ($kept so far)" else "") + ". Tap to stop checking."
                },
                enabled = folder,
                good = savedOn,
                offLabel = "Add",
            ) {
                if (!savedOn) {
                    pickSaved.launch(whatsAppFolder(this, "Backups/Stickers"))
                } else {
                    release(Prefs.savedUri(this))
                    Prefs.setSavedUri(this, null)
                    Prefs.setOnlySaved(this, false)
                    Indexer.kick(this, force = true)
                    build()
                }
            },
            // Two WhatsApps, two sticker folders: the first row has the one, this offers the other.
            if (folder && WhatsApp.installed(this).size > 1 && Prefs.moreFolders(this).none { Folders.place(it).contains(WhatsApp.BUSINESS) }) {
                row(
                    "WhatsApp Business stickers",
                    "The ones from your business chats. Tap, then choose “WhatsApp Business Stickers”.",
                    good = false,
                    offLabel = "Add",
                ) { pickMore.launch(whatsAppFolder(this, "Media/WhatsApp Stickers", business = true)) }
            } else {
                null
            },
            *Prefs.moreFolders(this).map { uri ->
                val prefix = uri.toString()
                val n = everything.count { it.source == Sticker.ADDED && it.uri.startsWith(prefix) }
                row(Folders.name(uri), if (n == 0 && running) "Reading it now…" else "$n stickers. Tap to stop showing them.", good = true) { dropFolder(uri) }
            }.toTypedArray(),
            row(
                "Add another folder",
                "Stickers from other apps, downloads or ones you made: WebP, PNG, JPEG or GIF.",
                enabled = folder,
                good = false,
                offLabel = "Add",
            ) {
                // Otherwise Android starts where the last folder was picked, which is WhatsApp's.
                pickMore.launch(DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Pictures"))
            },
            if (savedOn) {
                row(
                    "A favourite isn't showing?",
                    "WhatsApp doesn't let other apps read a favourite that has never been in a chat. Send it once, to yourself for instance, and it stays here from then on.",
                )
            } else {
                null
            },
            choiceRow(
                "Show",
                listOf("all", "saved"),
                listOf("All of them", "Only the ones saved in WhatsApp"),
                listOf("Everything from the folders above.", "Just your favourites, recent ones and ones you made."),
                if (Prefs.onlySaved(this)) "saved" else "all",
                enabled = savedOn && saved > 0,
            ) {
                Prefs.setOnlySaved(this, it == "saved")
                Repo.rechoose()
            },
            switchRow(
                "Show copies once",
                if (Repo.copiesHidden > 0) {
                    "WhatsApp often saves the same sticker more than once. ${Repo.copiesHidden} copies are tucked away."
                } else {
                    "WhatsApp often saves the same sticker more than once."
                },
                Prefs.showOnce(this),
            ) {
                Prefs.setShowOnce(this, it)
                Repo.rechoose()
            },
            row("Look for new stickers now", if (running) "Reading now…" else "They are picked up by themselves; this checks your folders right away.", enabled = folder && !running) {
                Indexer.kick(this, force = true)
                Toast.makeText(this, "Checking your folders", Toast.LENGTH_SHORT).show()
                build()
            },
        )

        val own = OwnPacks.all(this)
        if (own.isNotEmpty()) {
            section(
            R.drawable.ic_library_add, Topic.PACK, "WhatsApp packs you made",
                *own.map { p ->
                    row(p.name, "${p.stickers.size} stickers, ${megabytes(OwnPacks.bytes(this, p.id))}. Tap to add it to WhatsApp again or delete it.") { packTapped(p) }
                }.toTypedArray(),
            )
        }

        val last = Prefs.lastSend(this)
        if (last.isNotBlank()) {
            section(
            R.drawable.ic_help, null, "If a sticker arrived looking wrong",
                row("What was sent last", "$last\n\nTap to copy.") {
                    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Last send", last))
                    Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
                },
            )
        }
        section(
            R.drawable.ic_bolt, null, "Ads",
            switchRow(
                "Show ads",
                "Optional. Now and then among your stickers, under one you open and in the Sounds tab. Never in chats, the sticker keyboard, the search sheet or search results. A video ad only ever plays if you say yes to that one.",
                Prefs.adsOn(this),
                rebuild = true,
            ) { Ads.turn(this, it) },
            when {
                !Prefs.adsOn(this) || !VideoAd.exists(this, VideoAd.For.DAY_OFF) -> null
                DayOff.now(this) -> row(
                    getString(R.string.day_off_title),
                    getString(R.string.day_off_left, android.text.format.DateUtils.formatDateTime(this, Prefs.adsRestUntil(this), android.text.format.DateUtils.FORMAT_SHOW_TIME or android.text.format.DateUtils.FORMAT_SHOW_WEEKDAY)),
                )
                else -> row(getString(R.string.day_off_title), getString(R.string.day_off_summary)) { AskDayOff.ask(this) { build() } }
            },
            if (Prefs.adsOn(this) && Ads.hasPrivacyForm(this)) {
                row("Ad privacy choices", "See or change what you agreed to in Google's form.") { Ads.showPrivacyForm(this) }
            } else {
                null
            },
        )
        val support = layoutInflater.inflate(R.layout.view_support, column, false)
        SupportCard(this, support, onUse = { Prefs.setStarAsked(this, true) })
        column.addView(support, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(28) })
        section(
            R.drawable.ic_heart, null, "Tell others, or tell me",
            row("Share the app", "Send a friend the link.") { Links.share(this) },
            row("Report a problem", "Or ask for something you miss, on GitHub.") { Links.report(this) },
        )
        section(
            R.drawable.ic_lock, null, "Privacy",
            row(
                "Your stickers stay on this phone",
                "Your stickers, the words and faces found in them, your tags and what you search for are all kept here and nowhere else.",
            ),
            row(
                "Ads are optional",
                if (Prefs.adsOn(this)) {
                    "They're on, and the only thing here that uses the internet. Google gets your phone's advertising ID and IP address, never your stickers, searches, tags or chats."
                } else {
                    "They're off, so the app stays offline."
                },
            ),
            row(
                "Your folders are only read",
                "The app can look at the sticker folders you chose and nothing else on the phone. It never changes or deletes what is in them.",
            ),
            row("Privacy policy", "In full, on the website.") { Links.privacy(this) },
        )
        column.addView(about())
        scroll.post { scroll.scrollTo(0, keep) }
    }

    /**
     * The one thing people come here to find out: will a sticker go straight in, or only be copied?
     * When it's the second, the card carries the button for the next switch that is still off.
     */
    private fun sendingCard(keyboard: Boolean, helper: Boolean): View {
        val direct = keyboard && helper
        val fill = color(if (direct) com.google.android.material.R.attr.colorPrimaryContainer else com.google.android.material.R.attr.colorTertiaryContainer)
        val ink = color(if (direct) com.google.android.material.R.attr.colorOnPrimaryContainer else com.google.android.material.R.attr.colorOnTertiaryContainer)
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(
            TextView(this).apply {
                text = if (direct) "Stickers go straight into the chat" else "Stickers are copied for you to paste"
                setTextAppearance(R.style.TextAppearance_App_CardTitle)
                setTextColor(ink)
            },
        )
        texts.addView(
            TextView(this).apply {
                text = when {
                    direct -> "Tap a sticker and it is sent. The helper does this quietly, whether or not its round button is showing."
                    keyboard -> "One switch left: turn on the helper and a sticker you pick goes straight in."
                    else -> "Turn on the sticker keyboard, then the helper, and a sticker you pick goes straight in."
                }
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                setTextColor(ink)
                setPadding(0, dp(4), 0, 0)
            },
        )
        if (!direct) {
            texts.addView(
                MaterialButton(this).apply {
                    setText(if (!keyboard) R.string.keyboard_title else R.string.helper_title)
                    setOnClickListener { if (!keyboard) Setup.openKeyboardSettings(context) else Setup.openHelperSettings(this@SettingsActivity) }
                },
                LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(12) },
            )
        }
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(20), dp(20), dp(20), dp(if (direct) 20 else 14))
            addView(
                ImageView(context).apply {
                    setImageResource(if (direct) R.drawable.ic_bolt else R.drawable.ic_copy)
                    setColorFilter(ink)
                },
                LinearLayout.LayoutParams(dp(24), dp(24)).apply { topMargin = dp(2) },
            )
            addView(texts, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(16) })
        }
        return MaterialCardView(this).apply {
            radius = dp(24).toFloat()
            cardElevation = 0f
            strokeWidth = 0
            setCardBackgroundColor(fill)
            addView(line)
        }
    }

    /** Which build this is. What the app promises is the Privacy section just above. */
    private fun about(): View = TextView(this).apply {
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
        text = getString(R.string.app_name) + if (version != null) " · Version $version" else ""
        setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
        setTextColor(color(com.google.android.material.R.attr.colorOnSurfaceVariant))
        setPadding(dp(8), dp(28), dp(8), dp(8))
    }

    private fun megabytes(bytes: Long): String {
        val mb = bytes / (1024 * 1024)
        return if (mb < 1) "less than 1 MB" else "$mb MB"
    }

    private fun prepareAll() {
        if (preparing) return
        preparing = true
        prepareNote = "Starting…"
        if (::column.isInitialized) build()
        val app = applicationContext
        io.execute {
            val result = Outbox.prepareAll(app, gentle = false) { done, total ->
                runOnUiThread {
                    prepareNote = "$done of $total"
                    prepareSummary?.text = prepareNote
                }
            }
            runOnUiThread {
                preparing = false
                prepareNote = when {
                    result == null -> "Already under way in the background. Try again in a minute."
                    result.failed > 0 -> "${result.fine} already fine, ${result.fitted} fitted, ${result.failed} couldn't be fitted and will go as they are."
                    else -> "${result.fine} already fine, ${result.fitted} fitted. All ${result.total} are ready."
                }
                if (!isDestroyed) build()
            }
        }
    }

    // ---- rows ----

    /** A group of rows under its name, with an "i" where there is a demo of what they are about. */
    private fun section(icon: Int, help: Topic?, title: String, vararg rows: View?) {
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(44)
        }
        heading.addView(
            ImageView(this).apply {
                setImageResource(icon)
                setColorFilter(color(com.google.android.material.R.attr.colorOnPrimaryContainer))
                setBackgroundResource(R.drawable.bg_icon_circle)
                setPadding(dp(7), dp(7), dp(7), dp(7))
            },
            LinearLayout.LayoutParams(dp(34), dp(34)),
        )
        heading.addView(
            TextView(this).apply {
                text = title
                setTextAppearance(R.style.TextAppearance_App_Section)
                ViewCompat.setAccessibilityHeading(this, true)
            },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(12) },
        )
        if (help != null) heading.addView(HelpSheet.button(this, help), LinearLayout.LayoutParams(dp(44), dp(44)))
        column.addView(
            heading,
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
                topMargin = dp(24)
                bottomMargin = dp(8)
                marginStart = dp(4)
            },
        )
        val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        rows.filterNotNull().forEachIndexed { i, r ->
            if (i > 0) {
                inner.addView(
                    View(this).apply { setBackgroundColor(color(com.google.android.material.R.attr.colorOutlineVariant)) },
                    LinearLayout.LayoutParams(MATCH_PARENT, dp(1)).apply {
                        marginStart = dp(20)
                        marginEnd = dp(20)
                    },
                )
            }
            inner.addView(r)
        }
        column.addView(
            MaterialCardView(this).apply {
                radius = dp(24).toFloat()
                cardElevation = 0f
                strokeWidth = 0
                setCardBackgroundColor(color(com.google.android.material.R.attr.colorSurfaceContainerLow))
                addView(inner)
            },
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT),
        )
    }

    /**
     * [good] puts a mark at the end of the row: "On" for done, and for still to do a filled pill
     * reading [offLabel], which says what a tap will do.
     */
    private fun row(
        title: String,
        summary: String,
        enabled: Boolean = true,
        good: Boolean? = null,
        offLabel: String = "Turn on",
        trailing: View? = null,
        summaryInto: ((TextView) -> Unit)? = null,
        onClick: (() -> Unit)? = null,
    ): View {
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(68)
            setPadding(dp(20), dp(14), dp(16), dp(14))
            alpha = if (enabled) 1f else 0.4f
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(
            TextView(this).apply {
                text = title
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
                setTextColor(color(com.google.android.material.R.attr.colorOnSurface))
            },
        )
        if (summary.isNotEmpty()) {
            texts.addView(
                TextView(this).apply {
                    text = summary
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                    setTextColor(color(com.google.android.material.R.attr.colorOnSurfaceVariant))
                    setPadding(0, dp(2), 0, 0)
                    summaryInto?.invoke(this)
                },
            )
        }
        line.addView(texts, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val end = trailing ?: good?.let { on ->
            TextView(this).apply {
                text = if (on) "On" else offLabel
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelLarge)
                setPadding(dp(14), dp(6), dp(14), dp(6))
                setTextColor(color(if (on) com.google.android.material.R.attr.colorOnPrimaryContainer else com.google.android.material.R.attr.colorOnPrimary))
                background = Ui.rounded(color(if (on) com.google.android.material.R.attr.colorPrimaryContainer else androidx.appcompat.R.attr.colorPrimary), dp(16))
            }
        }
        if (end != null) line.addView(end, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(12) })
        if (enabled && onClick != null) {
            val ripple = TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
            line.setBackgroundResource(ripple.resourceId)
            line.setOnClickListener { onClick() }
        }
        return line
    }

    /** [rebuild] when other rows depend on this switch and need drawing again. */
    private fun switchRow(
        title: String,
        summary: String,
        checked: Boolean,
        enabled: Boolean = true,
        rebuild: Boolean = false,
        onChange: (Boolean) -> Unit,
    ): View {
        val toggle = MaterialSwitch(this).apply {
            isChecked = checked
            isEnabled = enabled
            // The whole row is the control; the switch only shows the state.
            isClickable = false
            isFocusable = false
        }
        return row(title, summary, enabled, trailing = toggle) {
            toggle.isChecked = !toggle.isChecked
            onChange(toggle.isChecked)
            if (rebuild) toggle.postDelayed({ if (!isDestroyed) build() }, 220)
        }
    }

    private fun choiceRow(
        title: String,
        values: List<String>,
        labels: List<String>,
        notes: List<String>?,
        current: String,
        enabled: Boolean = true,
        onPick: (String) -> Unit,
    ): View {
        val at = values.indexOf(current).coerceAtLeast(0)
        return row(title, labels[at], enabled) {
            val list = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(8), 0, 0)
            }
            val dialog = MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setView(list)
                .setNegativeButton(R.string.cancel, null)
                .create()
            labels.forEachIndexed { i, label ->
                list.addView(
                    option(label, notes?.get(i).orEmpty(), i == at) {
                        onPick(values[i])
                        dialog.dismiss()
                        build()
                    },
                )
            }
            dialog.show()
        }
    }

    /** One choice in a dialog: its name, and under it what choosing it means. */
    private fun option(label: String, note: String, chosen: Boolean, onPick: () -> Unit): View {
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(
            TextView(this).apply {
                text = label
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
                setTextColor(color(com.google.android.material.R.attr.colorOnSurface))
            },
        )
        if (note.isNotEmpty()) {
            texts.addView(
                TextView(this).apply {
                    text = note
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                    setTextColor(color(com.google.android.material.R.attr.colorOnSurfaceVariant))
                },
            )
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(56)
            setPadding(dp(16), dp(8), dp(24), dp(8))
            val ripple = TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
            setBackgroundResource(ripple.resourceId)
            contentDescription = if (note.isEmpty()) label else "$label. $note"
            isSelected = chosen
            addView(
                MaterialRadioButton(context).apply {
                    isChecked = chosen
                    // The whole line is the control; the dot only shows which one is chosen.
                    isClickable = false
                    isFocusable = false
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                },
            )
            addView(texts, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(8) })
            setOnClickListener { onPick() }
        }
    }

    // ---- the system's side ----

    /** Android 13 and up offers to add the button itself; before that it can only be explained. */
    private fun addTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            MaterialAlertDialogBuilder(this).setTitle(R.string.tile_how_title).setMessage(R.string.tile_how_body).setPositiveButton(R.string.close, null).show()
            return
        }
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, StickerTile::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_sticker),
            mainExecutor,
        ) { result ->
            if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) Toast.makeText(this, R.string.tile_there, Toast.LENGTH_LONG).show()
        }
    }

    private fun entryOn(alias: String) =
        packageManager.getComponentEnabledSetting(ComponentName(this, "$packageName.ui.$alias")) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED

    private fun setEntry(alias: String, on: Boolean) = packageManager.setComponentEnabledSetting(
        ComponentName(this, "$packageName.ui.$alias"),
        if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        PackageManager.DONT_KILL_APP,
    )

    private fun packTapped(p: app.stickerfind.pack.Pack) {
        MaterialAlertDialogBuilder(this)
            .setTitle(p.name)
            .setMessage(R.string.own_pack_manage)
            .setNegativeButton(R.string.own_pack_delete) { _, _ ->
                OwnPacks.delete(this, p.id)
                build()
            }
            .setNeutralButton(R.string.cancel, null)
            .setPositiveButton(R.string.pack_add) { _, _ -> toWhatsApp.add(p.id) { build() } }
            .show()
    }

    private fun dropFolder(uri: Uri) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.folder_drop_title, Folders.name(uri)))
            .setMessage(R.string.folder_drop_body)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.folder_drop) { _, _ ->
                release(uri)
                Prefs.setMoreFolders(this, Prefs.moreFolders(this) - uri)
                Indexer.kick(this, force = true)
                build()
            }
            .show()
    }

    /** Gives back the lasting permission to read a folder the user no longer wants read. */
    private fun release(uri: Uri?) {
        if (uri == null) return
        try {
            contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {
            // Already gone.
        }
    }

    private fun color(attr: Int) = MaterialColors.getColor(column, attr)

    private fun dp(v: Int) = Ui.dp(this, v)

    companion object {
        /** Start getting every sticker ready as soon as the screen opens. */
        const val EXTRA_PREPARE = "prepare"

        private const val FROM_SELECTION = "FindFromSelection"
        private const val FROM_SHARE = "FindFromShare"

        /** Opens the folder picker already sitting on WhatsApp's sticker folder, when it exists. */
        fun likelyStickerFolder(ctx: Context): Uri = whatsAppFolder(ctx, "Media/WhatsApp Stickers")

        /** Whether [uri] is WhatsApp's backup of its own sticker collection, the only folder that names the saved ones. */
        fun isSavedFolder(uri: Uri) = Uri.decode(uri.toString()).endsWith("Backups/Stickers")

        /** Where the folder picker should open for [sub], a folder inside WhatsApp's own. */
        fun whatsAppFolder(ctx: Context, sub: String, business: Boolean = onlyBusiness(ctx)): Uri {
            val path = if (business) {
                // WhatsApp Business names everything after itself.
                "Android/media/com.whatsapp.w4b/WhatsApp Business/" + sub.replace("WhatsApp ", "WhatsApp Business ")
            } else {
                "Android/media/com.whatsapp/WhatsApp/$sub"
            }
            return DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:$path")
        }

        private fun onlyBusiness(ctx: Context) = WhatsApp.installed(ctx) == listOf(WhatsApp.BUSINESS)
    }
}
