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
import app.stickerfind.update.Notices
import app.stickerfind.update.Updates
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

    private val updateFlow = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { Updates.answered(it.resultCode) }

    private val askNotices = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Notices.answered(this, granted)
        build()
    }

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
        Ui.readsLikeTheApp(window.decorView)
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
        Updates.addListener(repoListener)
    }

    override fun onStop() {
        Repo.removeListener(repoListener)
        Updates.removeListener(repoListener)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        // The keyboard and the helper are switched on in Android's own settings; show what's true now.
        build()
        Updates.check(this)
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
            R.drawable.ic_language, null, R.string.set_app,
            row(getString(R.string.set_language), languageNow()) { Languages.ask(this) },
            updateRow(),
            notifyRow(),
        )

        section(
            R.drawable.ic_send, Topic.BUTTON, R.string.set_sending,
            row(
                getString(R.string.set_keyboard),
                getString(if (keyboard) R.string.set_keyboard_on else R.string.set_keyboard_off),
                good = keyboard,
            ) { Setup.openKeyboardSettings(this) },
            row(
                getString(R.string.set_helper),
                getString(if (helper) R.string.set_helper_on else R.string.set_helper_off),
                good = helper,
            ) { Setup.openHelperSettings(this) },
            if (helper) null else row(getString(R.string.set_grey), getString(R.string.set_grey_body)) { Setup.explainRestricted(this) },
            switchRow(R.string.set_stay, getString(R.string.set_stay_body), Prefs.stayOpen(this)) { Prefs.setStayOpen(this, it) },
        )

        val sizes = listOf(Prefs.SMALL, Prefs.MEDIUM, Prefs.LARGE)
        val sizeLabels = listOf(getString(R.string.size_small), getString(R.string.size_medium), getString(R.string.size_large))
        val bubble = Prefs.bubbleOn(this)
        section(
            R.drawable.ic_sticker, Topic.HOLD, R.string.set_ways,
            switchRow(
                R.string.set_button,
                getString(
                    when {
                        !helper -> R.string.set_button_needs
                        bubble -> R.string.set_button_on
                        else -> R.string.set_button_off
                    },
                ),
                bubble,
                enabled = helper,
                rebuild = true,
            ) {
                Prefs.setBubbleOn(this, it)
                BubbleService.refresh()
            },
            choiceRow(
                R.string.set_tap,
                listOf(Prefs.BUBBLE_SEARCH, Prefs.BUBBLE_STICKERS),
                listOf(getString(R.string.set_tap_search), getString(R.string.set_tap_all)),
                listOf(getString(R.string.set_tap_search_note), getString(R.string.set_tap_all_note)),
                Prefs.bubbleOpens(this),
                enabled = helper && bubble,
            ) { Prefs.setBubbleOpens(this, it) },
            choiceRow(R.string.set_button_size, sizes, sizeLabels, null, Prefs.bubbleSize(this), enabled = helper && bubble) {
                Prefs.setBubbleSize(this, it)
                BubbleService.refresh()
            },
            row(getString(R.string.set_button_back), getString(R.string.set_button_back_body), enabled = helper && bubble) {
                Prefs.setBubblePosition(this, -1, -1)
                BubbleService.refresh()
                Toast.makeText(this, R.string.set_button_moved, Toast.LENGTH_SHORT).show()
            },
            switchRow(R.string.set_select, getString(R.string.set_select_body), entryOn(FROM_SELECTION)) { setEntry(FROM_SELECTION, it) },
            switchRow(R.string.set_share_menu, getString(R.string.set_share_menu_body), entryOn(FROM_SHARE)) { setEntry(FROM_SHARE, it) },
            row(getString(R.string.set_tile), getString(R.string.set_tile_body)) { addTile() },
            row(getString(R.string.set_guide), getString(R.string.set_guide_body)) { startActivity(Intent(this, GuideActivity::class.java)) },
        )

        section(
            R.drawable.ic_search, Topic.SEARCH, R.string.set_sheet,
            choiceRow(
                R.string.set_opens,
                listOf(Prefs.OPEN_TYPING, Prefs.OPEN_BROWSING),
                listOf(getString(R.string.set_opens_type), getString(R.string.set_opens_browse)),
                listOf(getString(R.string.set_opens_type_note), getString(R.string.set_opens_browse_note)),
                Prefs.sheetOpens(this),
            ) { Prefs.setSheetOpens(this, it) },
            choiceRow(
                R.string.set_size,
                sizes,
                sizeLabels,
                listOf(getString(R.string.set_size_small_note), "", getString(R.string.set_size_large_note)),
                Prefs.sheetSize(this),
            ) { Prefs.setSheetSize(this, it) },
            switchRow(R.string.set_faces, getString(R.string.set_faces_body), Prefs.facesInSheet(this)) { Prefs.setFacesInSheet(this, it) },
            switchRow(R.string.set_play, getString(R.string.set_play_body), Prefs.playInLists(this)) { Prefs.setPlayInLists(this, it) },
        )

        val fit = Prefs.fit(this)
        val asSticker = Prefs.animatedAs(this) == Prefs.AS_STICKER
        val prepared = Outbox.fittedBytes(this)
        section(
            R.drawable.ic_play, Topic.FIT, R.string.set_moving,
            choiceRow(
                R.string.set_send_as,
                listOf(Prefs.AS_STICKER, Prefs.AS_GIF, Prefs.AS_WEBP),
                listOf(getString(R.string.set_as_sticker), getString(R.string.set_as_gif), getString(R.string.set_as_image)),
                listOf(getString(R.string.set_as_sticker_note), getString(R.string.set_as_gif_note), getString(R.string.set_as_image_note)),
                Prefs.animatedAs(this),
            ) { Prefs.setAnimatedAs(this, it) },
            switchRow(R.string.set_fit, getString(R.string.set_fit_body), fit, rebuild = true) { Prefs.setFit(this, it) },
            choiceRow(
                R.string.set_little,
                listOf("enlarge", "exact"),
                listOf(getString(R.string.set_little_enlarge), getString(R.string.set_little_exact)),
                listOf(getString(R.string.set_little_enlarge_note), getString(R.string.set_little_exact_note)),
                if (Prefs.enlargeSmall(this)) "enlarge" else "exact",
                enabled = fit && asSticker,
            ) { Prefs.setEnlargeSmall(this, it == "enlarge") },
            switchRow(R.string.set_ahead, getString(R.string.set_ahead_body), Prefs.prepareAhead(this), enabled = fit) { Prefs.setPrepareAhead(this, it) },
            row(
                getString(if (preparing) R.string.set_ready_working else R.string.set_ready_now),
                prepareNote ?: getString(R.string.set_ready_now_body),
                enabled = fit && !preparing,
                summaryInto = { prepareSummary = it },
            ) { prepareAll() },
            if (prepared == 0L || preparing) {
                null
            } else {
                row(getString(R.string.set_clear), getString(R.string.set_clear_body, megabytes(prepared))) {
                    Outbox.clearFitted(this)
                    prepareNote = null
                    Toast.makeText(this, R.string.set_cleared, Toast.LENGTH_SHORT).show()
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
        val add = getString(R.string.more_add)
        section(
            R.drawable.ic_folder, Topic.GROUPS, R.string.set_library,
            row(
                getString(R.string.set_chats),
                if (folder) count(R.plurals.set_chats_on, chats) else getString(R.string.set_chats_off),
                good = folder,
                offLabel = getString(R.string.set_choose),
            ) { pickFolder.launch(whatsAppFolder(this, "Media/WhatsApp Stickers")) },
            row(
                getString(R.string.set_packs),
                when {
                    !packsOn -> getString(R.string.set_packs_off)
                    packs == 0 && running -> getString(R.string.set_reading_them)
                    else -> count(R.plurals.set_folder_on, packs)
                },
                enabled = folder,
                good = packsOn,
                offLabel = add,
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
                getString(R.string.set_saved),
                when {
                    !savedOn -> getString(R.string.set_saved_off)
                    saved == 0 && running -> getString(R.string.set_checking)
                    kept > 0 -> getString(R.string.set_saved_kept, saved, kept)
                    else -> getString(R.string.set_saved_on, saved)
                },
                enabled = folder,
                good = savedOn,
                offLabel = add,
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
                    getString(R.string.set_business),
                    getString(R.string.set_business_body),
                    good = false,
                    offLabel = add,
                ) { pickMore.launch(whatsAppFolder(this, "Media/WhatsApp Stickers", business = true)) }
            } else {
                null
            },
            *Prefs.moreFolders(this).map { uri ->
                val prefix = uri.toString()
                val n = everything.count { it.source == Sticker.ADDED && it.uri.startsWith(prefix) }
                row(Folders.name(uri), if (n == 0 && running) getString(R.string.set_reading_them) else count(R.plurals.set_folder_on, n), good = true) { dropFolder(uri) }
            }.toTypedArray(),
            row(
                getString(R.string.set_folder_add),
                getString(R.string.set_folder_add_body),
                enabled = folder,
                good = false,
                offLabel = add,
            ) {
                // Otherwise Android starts where the last folder was picked, which is WhatsApp's.
                pickMore.launch(DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Pictures"))
            },
            if (savedOn) row(getString(R.string.set_missing), getString(R.string.set_missing_body)) else null,
            choiceRow(
                R.string.set_show,
                listOf("all", "saved"),
                listOf(getString(R.string.set_show_all), getString(R.string.set_show_saved)),
                listOf(getString(R.string.set_show_all_note), getString(R.string.set_show_saved_note)),
                if (Prefs.onlySaved(this)) "saved" else "all",
                enabled = savedOn && saved > 0,
            ) {
                Prefs.setOnlySaved(this, it == "saved")
                Repo.rechoose()
            },
            switchRow(
                R.string.set_once,
                if (Repo.copiesHidden > 0) count(R.plurals.set_once_hidden, Repo.copiesHidden) else getString(R.string.set_once_body),
                Prefs.showOnce(this),
            ) {
                Prefs.setShowOnce(this, it)
                Repo.rechoose()
            },
            row(getString(R.string.set_look), getString(if (running) R.string.set_reading_them else R.string.set_look_body), enabled = folder && !running) {
                Indexer.kick(this, force = true)
                Toast.makeText(this, R.string.set_look_toast, Toast.LENGTH_SHORT).show()
                build()
            },
        )

        val own = OwnPacks.all(this)
        if (own.isNotEmpty()) {
            section(
                R.drawable.ic_library_add, Topic.PACK, R.string.set_own_packs,
                *own.map { p ->
                    row(p.name, resources.getQuantityString(R.plurals.set_own_pack, p.stickers.size, p.stickers.size, megabytes(OwnPacks.bytes(this, p.id)))) { packTapped(p) }
                }.toTypedArray(),
            )
        }

        val last = Prefs.lastSend(this)
        val lastPack = Prefs.lastPack(this)
        if (last.isNotBlank() || lastPack.isNotBlank()) {
            section(
                R.drawable.ic_help, null, R.string.set_wrong,
                // The details stay in English: they are for reporting a problem.
                if (last.isBlank()) null else row(getString(R.string.set_last), "$last\n\n${getString(R.string.set_last_copy)}") { copy(last) },
                if (lastPack.isBlank()) null else row(getString(R.string.set_last_pack), "${lastPack.lines().take(4).joinToString("\n")}\n\n${getString(R.string.set_last_copy)}") { copy(lastPack) },
            )
        }
        section(
            R.drawable.ic_bolt, null, R.string.set_ads,
            switchRow(R.string.set_ads_show, getString(R.string.set_ads_body), Prefs.adsOn(this), rebuild = true) { Ads.turn(this, it) },
            when {
                !Prefs.adsOn(this) || !VideoAd.exists(this, VideoAd.For.DAY_OFF) -> null
                DayOff.now(this) -> row(
                    getString(R.string.day_off_title),
                    getString(R.string.day_off_left, android.text.format.DateUtils.formatDateTime(this, Prefs.adsRestUntil(this), android.text.format.DateUtils.FORMAT_SHOW_TIME or android.text.format.DateUtils.FORMAT_SHOW_WEEKDAY)),
                )
                else -> row(getString(R.string.day_off_title), getString(R.string.day_off_summary)) { AskDayOff.ask(this) { build() } }
            },
            if (Prefs.adsOn(this) && Ads.hasPrivacyForm(this)) {
                row(getString(R.string.set_ads_privacy), getString(R.string.set_ads_privacy_body)) { Ads.showPrivacyForm(this) }
            } else {
                null
            },
        )
        val support = layoutInflater.inflate(R.layout.view_support, column, false)
        SupportCard(this, support, onUse = { Prefs.setStarDone(this) })
        column.addView(support, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(28) })
        section(
            R.drawable.ic_heart, null, R.string.set_tell,
            row(getString(R.string.set_invite), getString(R.string.set_invite_body)) { Links.share(this) },
            switchRow(R.string.set_credit, getString(R.string.set_credit_body), Prefs.videoCredit(this)) { Prefs.setVideoCredit(this, it) },
            row(getString(R.string.set_report), getString(R.string.set_report_body)) { Links.report(this) },
        )
        section(
            R.drawable.ic_lock, null, R.string.set_privacy,
            row(getString(R.string.set_private), getString(R.string.set_private_body)),
            row(getString(R.string.set_ads_optional), getString(if (Prefs.adsOn(this)) R.string.set_ads_are_on else R.string.set_ads_are_off)),
            row(getString(R.string.set_read_only), getString(R.string.set_read_only_body)),
            row(getString(R.string.ads_policy), getString(R.string.set_policy_body)) { Links.privacy(this) },
        )
        column.addView(View(this), LinearLayout.LayoutParams(MATCH_PARENT, dp(16)))
        scroll.post { scroll.scrollTo(0, keep) }
    }

    private fun copy(details: String) {
        (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Sticker Search", details))
        Toast.makeText(this, R.string.set_copied, Toast.LENGTH_SHORT).show()
    }

    private fun count(plural: Int, n: Int) = resources.getQuantityString(plural, n, n)

    // ---- the app itself: its language and its version ----

    private fun languageNow() = Languages.current()?.let(Languages::nameOf) ?: getString(R.string.set_language_phone)

    /** Which version this is, and whether Google Play has a newer one. Looked up when tapped, and as the screen opens. */
    private fun updateRow(): View {
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        } catch (e: PackageManager.NameNotFoundException) {
            ""
        }
        val state = Updates.state
        val says = when (state) {
            Updates.State.CHECKING -> R.string.set_version_checking
            Updates.State.LATEST -> R.string.set_version_latest
            Updates.State.NEW -> R.string.set_version_new
            Updates.State.LOADING -> R.string.update_loading
            Updates.State.READY -> R.string.update_done_body
            Updates.State.NO_ANSWER -> R.string.set_version_unknown
            Updates.State.UNKNOWN -> R.string.set_version_body
        }
        return row(getString(R.string.set_version, version), getString(says)) {
            when (state) {
                Updates.State.NEW -> Updates.start(this, updateFlow)
                Updates.State.READY -> Updates.restart(this)
                Updates.State.NO_ANSWER -> Links.store(this)
                Updates.State.LOADING, Updates.State.CHECKING -> Unit
                else -> Updates.check(this, asked = true)
            }
        }
    }

    private fun notifyRow(): View {
        val blocked = Prefs.tellUpdates(this) && !Notices.allowed(this)
        return switchRow(
            R.string.set_notify,
            getString(if (blocked) R.string.set_notify_blocked else R.string.set_notify_body),
            Prefs.tellUpdates(this) && !blocked,
            rebuild = true,
        ) { on ->
            if (!on) Notices.turnOff(this) else if (blocked) Notices.openSettings(this) else Notices.turnOn(this, askNotices)
        }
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
                setText(if (direct) R.string.set_direct_title else R.string.set_paste_title)
                setTextAppearance(R.style.TextAppearance_App_CardTitle)
                setTextColor(ink)
            },
        )
        texts.addView(
            TextView(this).apply {
                setText(
                    when {
                        direct -> R.string.set_direct_body
                        keyboard -> R.string.set_paste_one
                        else -> R.string.set_paste_two
                    },
                )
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

    private fun megabytes(bytes: Long): String {
        val mb = bytes / (1024 * 1024)
        return if (mb < 1) getString(R.string.size_under_mb) else getString(R.string.size_mb, mb.toInt())
    }

    private fun prepareAll() {
        if (preparing) return
        preparing = true
        prepareNote = getString(R.string.set_ready_starting)
        if (::column.isInitialized) build()
        val app = applicationContext
        io.execute {
            val result = Outbox.prepareAll(app, gentle = false) { done, total ->
                runOnUiThread {
                    prepareNote = getString(R.string.set_ready_progress, done, total)
                    prepareSummary?.text = prepareNote
                }
            }
            runOnUiThread {
                preparing = false
                prepareNote = when {
                    result == null -> getString(R.string.set_ready_busy)
                    result.failed > 0 -> getString(R.string.set_ready_some, result.fine, result.fitted, result.failed)
                    else -> getString(R.string.set_ready_done, result.fine, result.fitted)
                }
                if (!isDestroyed) build()
            }
        }
    }

    // ---- rows ----

    /** A group of rows under its name, with an "i" where there is a demo of what they are about. */
    private fun section(icon: Int, help: Topic?, title: Int, vararg rows: View?) {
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
                setText(title)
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
     * reading [offLabel], which says what a tap will do ("Turn on" unless told otherwise).
     */
    private fun row(
        title: String,
        summary: String,
        enabled: Boolean = true,
        good: Boolean? = null,
        offLabel: String = getString(R.string.turn_on),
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
                text = if (on) getString(R.string.set_on) else offLabel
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
        title: Int,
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
        return row(getString(title), summary, enabled, trailing = toggle) {
            toggle.isChecked = !toggle.isChecked
            onChange(toggle.isChecked)
            if (rebuild) toggle.postDelayed({ if (!isDestroyed) build() }, 220)
        }
    }

    private fun choiceRow(
        title: Int,
        values: List<String>,
        labels: List<String>,
        notes: List<String>?,
        current: String,
        enabled: Boolean = true,
        onPick: (String) -> Unit,
    ): View {
        val at = values.indexOf(current).coerceAtLeast(0)
        return row(getString(title), labels[at], enabled) {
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
