package app.stickerfind.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.stickerfind.Outbox
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.ads.AdCard
import app.stickerfind.ads.AdSpot
import app.stickerfind.ads.Ads
import app.stickerfind.data.Chips
import app.stickerfind.data.MadeRepo
import app.stickerfind.data.Repo
import app.stickerfind.data.Sticker
import app.stickerfind.index.IndexState
import app.stickerfind.index.Indexer
import app.stickerfind.ui.help.DemoView
import app.stickerfind.ui.help.HelpSheet
import app.stickerfind.ui.help.Topic
import app.stickerfind.update.Notices
import app.stickerfind.update.Updates
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import kotlinx.coroutines.launch
import java.text.NumberFormat

/** Welcome and setup, then the library: a browser for searching, grouping and tagging what was indexed. */
class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var progress: LinearProgressIndicator
    private lateinit var help: View
    private lateinit var welcome: View
    private lateinit var welcomeError: TextView
    private lateinit var library: View
    private lateinit var appBar: AppBarLayout
    private lateinit var setupCard: View
    private lateinit var setupCount: TextView
    private lateinit var setupSteps: LinearLayout
    private lateinit var moreCard: View
    private lateinit var moreSteps: LinearLayout
    private lateinit var guideCard: View
    private lateinit var search: EditText
    private lateinit var searchBar: View
    private lateinit var searchInfo: ImageView
    private lateinit var searchClear: View
    private lateinit var peopleSection: View
    private lateinit var peopleList: RecyclerView
    private lateinit var filters: LinearLayout
    private lateinit var personBar: View
    private lateinit var personTitle: TextView
    private lateinit var personName: Button
    private lateinit var grid: RecyclerView
    private lateinit var emptyState: View
    private lateinit var emptyIcon: ImageView
    private lateinit var emptyTitle: TextView
    private lateinit var emptyBody: TextView
    private lateinit var emptyAction: Button
    private lateinit var selectionBar: View
    private lateinit var selectionCount: TextView
    private lateinit var tabs: com.google.android.material.bottomnavigation.BottomNavigationView
    private lateinit var sounds: View
    private lateinit var soundTab: SoundTab
    private var onSounds = false
    private var imeUp = false

    private val adapter = GridAdapter()
    private val peopleAdapter = FaceStrip(prompt = { getString(R.string.person_ask) }, onHold = ::namePerson) { card ->
        personKey = if (personKey == card.key) null else card.key
        render()
    }
    private val selected = LinkedHashSet<Long>()
    private var indexState = IndexState()
    private var chipId = Chips.ALL
    private var chipsShown: String? = null
    private var setupShown: String? = null
    private var moreShown: String? = null
    private var personKey: String? = null
    private var cards: List<PersonCard> = emptyList()
    private var searching = false
    private var justBegun = false
    private var questionUp = false
    private var columns = 3

    private lateinit var pictures: PictureLookup
    private val repoListener: () -> Unit = {
        render()
        // On opening, the stickers may only just have been read in.
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            askForStar()
            wantAds()
        }
    }
    private val adsListener: () -> Unit = {
        adapter.placeAds()
        if (::soundTab.isInitialized) soundTab.renderAd()
    }
    private val madeListener: () -> Unit = { if (::soundTab.isInitialized) soundTab.render() }

    private val toWhatsApp = AddToWhatsApp(this)

    private lateinit var updateBar: View
    private lateinit var newsCard: View
    private var newsShown = ""
    private val updateListener: () -> Unit = { renderUpdate() }
    private val updateFlow = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { Updates.answered(it.resultCode) }
    private val askNotices = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Notices.answered(this, granted)
        newsDone()
    }

    private val makeSound = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = result.data?.getLongExtra(SoundMakerActivity.EXTRA_MADE_ID, -1) ?: -1
        if (result.resultCode == RESULT_OK && id >= 0) {
            showTab(sounds = true)
            soundTab.render()
            // Straight on to using it: that is what it was made for.
            sounds.post { soundTab.open(id) }
        }
    }

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            Prefs.setTreeUri(this, uri)
            // They have only just begun: the question about ads can wait for another day.
            justBegun = true
            render()
            Indexer.kick(this, force = true)
        }
    }

    private val pickPacks = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            Prefs.setPacksUri(this, uri)
            Toast.makeText(this, R.string.more_packs_toast, Toast.LENGTH_SHORT).show()
            render()
            Indexer.kick(this, force = true)
        }
    }

    private val pickSaved = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@registerForActivityResult
        if (!SettingsActivity.isSavedFolder(uri)) {
            Toast.makeText(this, R.string.more_saved_wrong, Toast.LENGTH_LONG).show()
            return@registerForActivityResult
        }
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        Prefs.setSavedUri(this, uri)
        Toast.makeText(this, R.string.more_saved_toast, Toast.LENGTH_SHORT).show()
        render()
        Indexer.kick(this, force = true)
    }

    private val leaveSelection = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = clearSelection()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Repo.init(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)
        Ui.readsLikeTheApp(window.decorView)
        pictures = PictureLookup(this) { render() }

        val root = findViewById<View>(R.id.root)
        val head = findViewById<View>(R.id.head)
        androidx.core.view.WindowInsetsControllerCompat(window, root).isAppearanceLightStatusBars = false
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            // The teal band runs up behind the clock.
            head.setPadding(0, bars.top, 0, 0)
            v.setPadding(bars.left, 0, bars.right, maxOf(bars.bottom, ime.bottom))
            // The tabs step aside while typing, so the keyboard does not push them up into the results.
            val up = ime.bottom > bars.bottom
            if (up != imeUp) {
                imeUp = up
                v.post { renderTabs() }
            }
            WindowInsetsCompat.CONSUMED
        }

        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)
        help = findViewById(R.id.help)
        welcome = findViewById(R.id.welcome)
        welcomeError = findViewById(R.id.welcomeError)
        findViewById<View>(R.id.welcomeSounds).setOnClickListener { showTab(sounds = true) }
        library = findViewById(R.id.library)
        appBar = findViewById(R.id.appBar)
        setupCard = findViewById(R.id.setupCard)
        setupCount = findViewById(R.id.setupCount)
        setupSteps = findViewById(R.id.setupSteps)
        moreCard = findViewById(R.id.moreCard)
        moreSteps = findViewById(R.id.moreSteps)
        guideCard = findViewById(R.id.guideCard)
        search = findViewById(R.id.search)
        searchBar = findViewById(R.id.searchBar)
        searchInfo = findViewById(R.id.searchInfo)
        searchClear = findViewById(R.id.searchClear)
        peopleSection = findViewById(R.id.peopleSection)
        peopleList = findViewById(R.id.people)
        filters = findViewById(R.id.filters)
        personBar = findViewById(R.id.personBar)
        personTitle = findViewById(R.id.personTitle)
        personName = findViewById(R.id.personName)
        grid = findViewById(R.id.grid)
        emptyState = findViewById(R.id.emptyState)
        emptyIcon = findViewById(R.id.emptyIcon)
        emptyTitle = findViewById(R.id.emptyTitle)
        emptyBody = findViewById(R.id.emptyBody)
        emptyAction = findViewById(R.id.emptyAction)
        selectionBar = findViewById(R.id.selectionBar)
        selectionCount = findViewById(R.id.selectionCount)
        tabs = findViewById(R.id.tabs)
        sounds = findViewById(R.id.sounds)
        MadeRepo.init(this)
        soundTab = SoundTab(
            this,
            sounds,
            onMake = { makeSound.launch(Intent(this, SoundMakerActivity::class.java)) },
            onEdit = { makeSound.launch(Intent(this, SoundMakerActivity::class.java).putExtra(SoundMakerActivity.EXTRA_EDIT_ID, it.id)) },
            onShowChatSounds = {
                chipId = Chips.SOUND
                personKey = null
                search.setText("")
                showTab(sounds = false)
            },
            toWhatsApp = toWhatsApp,
        )
        onSounds = savedInstanceState?.getBoolean(STATE_SOUNDS) ?: false
        tabs.selectedItemId = if (onSounds) R.id.tab_sounds else R.id.tab_stickers
        tabs.setOnItemSelectedListener { item ->
            applyTab(sounds = item.itemId == R.id.tab_sounds)
            true
        }
        tabs.setOnItemReselectedListener { item ->
            // Tapping the tab already open goes back to the top, as in most apps.
            if (item.itemId == R.id.tab_sounds) {
                (sounds as androidx.core.widget.NestedScrollView).smoothScrollTo(0, 0)
            } else {
                grid.smoothScrollToPosition(0)
            }
        }

        findViewById<View>(R.id.folderBtn).setOnClickListener { chooseFolder() }
        findViewById<Button>(R.id.welcomeLanguage).apply {
            // The one the screen is in, whether chosen here or taken from the phone.
            text = Languages.spokenBy(this@MainActivity)
            contentDescription = "$text. ${getString(R.string.welcome_language)}"
            setOnClickListener { Languages.ask(this@MainActivity) }
        }
        updateBar = findViewById(R.id.updateBar)
        findViewById<View>(R.id.updateGo).setOnClickListener { if (Updates.state == Updates.State.READY) Updates.restart(this) else Updates.start(this, updateFlow) }
        findViewById<View>(R.id.updateLater).setOnClickListener {
            Prefs.setUpdateLater(this, Updates.version, System.currentTimeMillis())
            renderUpdate()
        }
        newsCard = findViewById(R.id.newsCard)
        findViewById<View>(R.id.newsDone).setOnClickListener { newsDone() }
        findViewById<View>(R.id.newsNotify).setOnClickListener { Notices.turnOn(this, askNotices).also { if (Prefs.tellUpdates(this)) newsDone() } }
        findViewById<View>(R.id.settings).setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        help.setOnClickListener { openGuide() }
        guideCard.setOnClickListener { openGuide() }
        findViewById<View>(R.id.guideDismiss).setOnClickListener {
            Prefs.setGuideSeen(this, true)
            render()
        }
        findViewById<DemoView>(R.id.guideCardDemo).scene = Topic.BUTTON.scene
        HelpSheet.wire(this, searchInfo, Topic.SEARCH)
        HelpSheet.wire(this, findViewById(R.id.peopleInfo), Topic.PEOPLE)
        HelpSheet.wire(this, findViewById(R.id.setupInfo), Topic.BUTTON)
        findViewById<View>(R.id.setupSkip).setOnClickListener {
            Prefs.setSetupSkipped(this, true)
            render()
        }
        findViewById<View>(R.id.moreSkip).setOnClickListener {
            Prefs.setMoreSkipped(this, true)
            render()
        }
        searchBar.setOnClickListener {
            search.requestFocus()
            imm().showSoftInput(search, 0)
        }
        searchClear.setOnClickListener { search.setText("") }
        findViewById<View>(R.id.selectionCancel).setOnClickListener { clearSelection() }
        findViewById<View>(R.id.selectionTag).setOnClickListener { tagSelected() }
        findViewById<View>(R.id.selectionAll).setOnClickListener {
            selected.addAll(adapter.shown.map { it.id })
            render()
        }
        findViewById<View>(R.id.selectionSend).setOnClickListener {
            val chosen = chosen()
            if (chosen.size > SendTo.MOST) Toast.makeText(this, getString(R.string.send_most, SendTo.MOST), Toast.LENGTH_LONG).show()
            SendTo.chats(this, chosen, pack = { MakePack.ask(this, toWhatsApp, chosen, "", ::clearSelection) })
            clearSelection()
        }
        findViewById<View>(R.id.selectionPack).setOnClickListener {
            // A search or a group says what these have in common, which is as good a name as any.
            val name = search.text?.toString()?.trim().orEmpty().ifEmpty { cards.firstOrNull { it.key == personKey }?.name.orEmpty() }
            MakePack.ask(this, toWhatsApp, chosen(), name, ::clearSelection)
        }
        findViewById<View>(R.id.personPack).setOnClickListener {
            val person = cards.firstOrNull { it.key == personKey } ?: return@setOnClickListener
            MakePack.ask(this, toWhatsApp, Repo.all.filter(person::has), person.name)
        }
        findViewById<View>(R.id.personClose).setOnClickListener {
            personKey = null
            render()
        }
        personName.setOnClickListener { cards.firstOrNull { it.key == personKey }?.let(::namePerson) }
        onBackPressedDispatcher.addCallback(this, leaveSelection)

        // From the shortcuts on the app's icon; an old one brought back by a rotation has been dealt with.
        if (savedInstanceState == null) openAsAsked(intent)

        // Lets a computer over USB start the "get all stickers ready" run, for checking it on a real library.
        if (savedInstanceState == null && intent.getBooleanExtra(SettingsActivity.EXTRA_PREPARE, false)) {
            startActivity(Intent(this, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_PREPARE, true))
        }

        columns = maxOf(3, (resources.configuration.screenWidthDp - 24) / 92)
        justBegun = savedInstanceState?.getBoolean(STATE_BEGUN) ?: !Setup.hasFolder(this)
        Ads.firstTime = justBegun
        grid.layoutManager = GridLayoutManager(this, columns).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int) = if (adapter.isAd(position)) columns else 1
            }
        }
        grid.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(list: RecyclerView, state: Int) {
                // An ad that came while its spot was on screen goes in once the user has moved on.
                if (state == RecyclerView.SCROLL_STATE_IDLE) list.post { adapter.placeAds() }
            }

            override fun onScrolled(list: RecyclerView, dx: Int, dy: Int) = adapter.wantNext()
        })
        grid.adapter = adapter
        grid.itemAnimator = null
        peopleList.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        peopleList.adapter = peopleAdapter
        peopleList.itemAnimator = null

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val now = !s.isNullOrBlank()
                if (now != searching) {
                    searching = now
                    // While searching, the cards and faces fold away so the results have the room.
                    appBar.setExpanded(!now, true)
                }
                render()
            }
        })

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                Indexer.state.collect {
                    val finished = indexState.running && !it.running
                    indexState = it
                    render()
                    // Once every sticker has been read, get the ones WhatsApp would refuse ready to send.
                    if (finished && Setup.hasFolder(this@MainActivity)) Outbox.prepareQuietly(this@MainActivity)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openAsAsked(intent)
    }

    private var startTyping = false

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // A keyboard asked for before the window has focus doesn't come.
        if (!hasFocus || !startTyping) return
        startTyping = false
        search.requestFocus()
        search.post { imm().showSoftInput(search, 0) }
    }

    private fun openAsAsked(intent: Intent) {
        when (intent.getStringExtra(EXTRA_OPEN)) {
            OPEN_SEARCH -> {
                showTab(sounds = false)
                if (Setup.hasFolder(this)) {
                    startTyping = true
                    if (hasWindowFocus()) onWindowFocusChanged(true)
                }
            }
            OPEN_SOUNDS -> showTab(sounds = true)
            OPEN_UPDATE -> {
                // From the notification: "later" was about another day.
                Notices.clear(this)
                Prefs.setUpdateLater(this, 0, 0)
                Updates.check(this, asked = true)
            }
            OPEN_MAKE -> {
                showTab(sounds = true)
                makeSound.launch(Intent(this, SoundMakerActivity::class.java))
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Repo.addListener(repoListener)
        MadeRepo.addListener(madeListener)
        Ads.addListener(adsListener)
        adsListener()
        Updates.addListener(updateListener)
        renderUpdate()
    }

    override fun onStop() {
        Repo.removeListener(repoListener)
        MadeRepo.removeListener(madeListener)
        Ads.removeListener(adsListener)
        Updates.removeListener(updateListener)
        app.stickerfind.sound.Playback.stop()
        app.stickerfind.index.CarryOnWorker.ask(this)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_SOUNDS, onSounds)
        outState.putBoolean(STATE_BEGUN, justBegun)
    }

    /** Switches tab from code; the tab bar's own listener then does the switching. */
    private fun showTab(sounds: Boolean) {
        val want = if (sounds) R.id.tab_sounds else R.id.tab_stickers
        if (tabs.selectedItemId != want) tabs.selectedItemId = want else applyTab(sounds)
    }

    private fun applyTab(sounds: Boolean) {
        if (sounds && selected.isNotEmpty()) clearSelection()
        onSounds = sounds
        if (sounds) {
            imm().hideSoftInputFromWindow(search.windowToken, 0)
            search.clearFocus()
        } else {
            app.stickerfind.sound.Playback.stop()
        }
        render()
        if (sounds) soundTab.checkWhatsApp()
        wantAds()
    }

    /** Asks for the ad this screen has room for, so that it is there before its spot is scrolled to. */
    private fun wantAds() {
        if (onSounds) {
            Ads.want(this, Ads.Place.SOUNDS, soundTab.adSpots())
        } else if (Setup.hasFolder(this)) {
            // The first one; the rest follow as the list is scrolled.
            Ads.want(this, Ads.Place.STICKERS, minOf(1, AdSpot.spots(Repo.all.size, columns)))
        }
    }

    /**
     * Now and then, as the app opens, whether someone who uses it would rate or star it (see [Asking]).
     * Not in the middle of setting up, reading or something they opened the app to do, nor on top of
     * news. The cards offering more folders and the guide don't count: many people leave them there.
     */
    private fun askForStar() {
        if (questionUp || justBegun || onSounds || startTyping || !Setup.hasFolder(this) || Repo.all.isEmpty() || !Asking.due(this)) return
        if (indexState.running || selected.isNotEmpty() || !search.text.isNullOrEmpty()) return
        if (listOf(setupCard, newsCard, updateBar).any { it.visibility == View.VISIBLE }) return
        questionUp = true
        Prefs.setStarAskedNow(this)
        val sheet = com.google.android.material.bottomsheet.BottomSheetDialog(this)
        val box = FrameLayout(this).apply {
            Ui.readsLikeTheApp(this)
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
        val view = layoutInflater.inflate(R.layout.view_support, box, false)
        box.addView(view)
        val card = SupportCard(this, view, onUse = {
            Prefs.setStarDone(this)
            sheet.dismiss()
        }, onClose = sheet::dismiss)
        sheet.setContentView(box)
        sheet.behavior.skipCollapsed = true
        sheet.behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
        sheet.show()
        card.play()
    }

    /** The line about a newer version: offered, then on its way, then ready to be put in place. */
    private fun renderUpdate() {
        val state = Updates.state
        val ready = state == Updates.State.READY
        val loading = state == Updates.State.LOADING
        val offered = state == Updates.State.NEW && !Prefs.updateLater(this, Updates.version, System.currentTimeMillis())
        updateBar.visibility = if (offered || loading || ready) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.updateTitle).setText(if (ready) R.string.update_done_title else if (loading) R.string.update_loading else R.string.update_title)
        findViewById<TextView>(R.id.updateBody).setText(if (ready) R.string.update_done_body else R.string.update_body)
        findViewById<Button>(R.id.updateGo).apply {
            visibility = if (loading) View.GONE else View.VISIBLE
            setText(if (ready) R.string.update_restart else R.string.update_go)
        }
        findViewById<View>(R.id.updateLater).visibility = if (offered) View.VISIBLE else View.GONE
        // Without the cross the button is the last thing in the line, and wants the room the cross had.
        updateBar.setPaddingRelative(updateBar.paddingStart, updateBar.paddingTop, dp(if (offered) 4 else 14), updateBar.paddingBottom)
    }

    /**
     * What is new, once after an update. Later on, and only for people who use the app, the same
     * card asks whether they want to hear about new versions. Returns whether it is showing.
     */
    private fun renderNews(quiet: Boolean): Boolean {
        val told = Prefs.tellUpdates(this)
        val what = when {
            Prefs.newsDue(this) -> "news"
            quiet && !told && !Prefs.hearAsked(this) && Repo.everything.sumOf { it.uses } >= SENT_SOME -> "hear"
            else -> ""
        }
        newsCard.visibility = if (what.isEmpty()) View.GONE else View.VISIBLE
        val key = "$what|$told"
        if (what.isEmpty() || key == newsShown) return what.isNotEmpty()
        newsShown = key
        val news = what == "news"
        findViewById<TextView>(R.id.newsTitle).setText(if (news) R.string.news_title else R.string.hear_title)
        val lines = findViewById<LinearLayout>(R.id.newsLines)
        lines.removeAllViews()
        val ink = Ui.color(this, com.google.android.material.R.attr.colorOnPrimaryContainer)
        for (line in if (news) listOf(R.string.news_sounds, R.string.news_button, R.string.news_refused, R.string.news_ads) else listOf(R.string.hear_body)) {
            lines.addView(
                TextView(this).apply {
                    setText(line)
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                    setTextColor(ink)
                    if (news) {
                        setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_check, 0, 0, 0)
                        compoundDrawableTintList = android.content.res.ColorStateList.valueOf(ink)
                        compoundDrawablePadding = dp(10)
                    }
                    setPadding(0, dp(4), 0, dp(4))
                },
            )
        }
        findViewById<Button>(R.id.newsNotify).apply {
            visibility = if (news && told) View.GONE else View.VISIBLE
            setText(if (news) R.string.news_notify else R.string.hear_yes)
        }
        findViewById<Button>(R.id.newsDone).setText(if (news) R.string.news_done else R.string.hear_no)
        return true
    }

    private fun newsDone() {
        // One card, one answer: the other question isn't put to them next.
        Prefs.setHearAsked(this)
        Prefs.setNewsSeen(this)
        render()
    }


    private fun renderTabs() {
        val folder = Setup.hasFolder(this)
        // Sound stickers need no folder, so they are there to use before one has been chosen.
        tabs.visibility = if (imeUp) View.GONE else View.VISIBLE
        welcome.visibility = if (!folder && !onSounds) View.VISIBLE else View.GONE
        library.visibility = if (folder && !onSounds) View.VISIBLE else View.GONE
        searchBar.visibility = library.visibility
        sounds.visibility = if (onSounds) View.VISIBLE else View.GONE
    }

    override fun onResume() {
        super.onResume()
        render()
        if (onSounds) soundTab.checkWhatsApp()
        // Coming back from Android's settings, the helper reports in a moment after this screen does.
        status.postDelayed({ if (!isDestroyed) render() }, 700)
        Indexer.kick(this)
        if (Setup.hasFolder(this) && !indexState.running) Outbox.prepareQuietly(this)
        askForStar()
        wantAds()
        Updates.check(this)
    }

    override fun onDestroy() {
        pictures.close()
        super.onDestroy()
    }

    private fun imm() = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

    private fun chooseFolder() = pickFolder.launch(SettingsActivity.likelyStickerFolder(this))

    private fun openGuide() {
        Prefs.setGuideSeen(this, true)
        startActivity(Intent(this, GuideActivity::class.java))
    }

    // ---- rendering ----

    private fun render() {
        val all = Repo.all
        val folder = Setup.hasFolder(this)
        val keyboard = Setup.keyboardOn(this)
        val helper = Setup.helperOn

        renderTabs()
        help.visibility = if (folder) View.VISIBLE else View.GONE
        welcomeError.text = indexState.error?.let(::getString)
        welcomeError.visibility = if (!folder && indexState.error != null) View.VISIBLE else View.GONE

        val n = NumberFormat.getIntegerInstance()
        val problem = folder && !indexState.running && indexState.error != null
        status.text = when {
            indexState.running ->
                getString(if (indexState.resting) R.string.status_resting else R.string.status_reading, n.format(indexState.done), n.format(indexState.total))
            problem -> indexState.error?.let(::getString)
            !folder -> getString(R.string.status_private)
            else -> {
                val withText = all.count { it.text.isNotBlank() }
                val named = Repo.people.map { it.name }.filter { it.isNotBlank() }.distinct().size
                listOfNotNull(
                    resources.getQuantityString(R.plurals.count_stickers, all.size, n.format(all.size)),
                    if (withText > 0) getString(R.string.status_with_text, n.format(withText)) else null,
                    if (named > 0) resources.getQuantityString(R.plurals.count_people, named, n.format(named)) else null,
                ).joinToString(" · ")
            }
        }
        status.setTextColor(getColor(if (problem) R.color.sun else R.color.on_header_dim))
        progress.visibility = if (indexState.running) View.VISIBLE else View.GONE
        if (indexState.running && indexState.total > 0) {
            progress.max = indexState.total
            progress.setProgressCompat(indexState.done, true)
        }
        if (onSounds) soundTab.render()
        if (!folder) return

        // Direct sending is optional: once both switches are on, or the user has said "not now", the card goes.
        renderNews(quiet = Prefs.guideSeen(this))
        val setUp = keyboard && helper
        val showSetup = !setUp && !Prefs.setupSkipped(this)
        setupCard.visibility = if (showSetup) View.VISIBLE else View.GONE
        if (showSetup) renderSetup(keyboard, helper)
        // The other two folders are offered once the first stickers are in, and after the setup card has gone.
        val packsOn = Prefs.packsUri(this) != null
        val savedOn = Prefs.savedUri(this) != null
        val showMore = !showSetup && !(packsOn && savedOn) && !Prefs.moreSkipped(this) && Repo.everything.isNotEmpty()
        moreCard.visibility = if (showMore) View.VISIBLE else View.GONE
        if (showMore) renderMore(packsOn, savedOn)
        guideCard.visibility = if (!showSetup && !Prefs.guideSeen(this)) View.VISIBLE else View.GONE

        cards = PersonCard.build(all, Repo.people)
        val person = cards.firstOrNull { it.key == personKey }
        if (person == null) personKey = null
        peopleSection.visibility = if (cards.isEmpty()) View.GONE else View.VISIBLE
        peopleAdapter.submit(cards, personKey)
        personBar.visibility = if (person == null) View.GONE else View.VISIBLE
        if (person != null) {
            val theirs = resources.getQuantityString(R.plurals.count_stickers, person.stickers, n.format(person.stickers))
            personTitle.text = "${person.name.ifBlank { getString(R.string.person_someone) }} · $theirs"
            personName.setText(if (person.name.isBlank()) R.string.person_name_them else R.string.person_rename)
        }

        val chips = Groups.chips(this, extras = true, all)
        val chip = chips.firstOrNull { it.id == chipId } ?: chips.first().also { chipId = it.id }
        renderChips(chips, chip.id, all)

        var pool = if (chip.id == Chips.ALL) all else all.filter(chip.matches)
        if (person != null) pool = pool.filter(person::has)

        val query = search.text?.toString().orEmpty().trim()
        searchClear.visibility = if (search.text.isNullOrEmpty()) View.GONE else View.VISIBLE
        searchInfo.visibility = if (search.text.isNullOrEmpty()) View.VISIBLE else View.GONE
        val shown = if (query.isEmpty()) {
            pool
        } else {
            Finder.find(this, pool, query, pictures.get(query), limit = 2000)
        }
        // Ads only where someone is browsing. Who searches is after something, and gets just that.
        adapter.submit(shown, room = query.isEmpty())
        renderEmpty(shown.isEmpty(), all.isEmpty(), query, chip.id != Chips.ALL || person != null)

        selected.retainAll(all.mapTo(HashSet()) { it.id })
        selectionBar.visibility = if (selected.isEmpty()) View.GONE else View.VISIBLE
        selectionCount.text = resources.getQuantityString(R.plurals.count_selected, selected.size, n.format(selected.size))
        leaveSelection.isEnabled = selected.isNotEmpty()
    }

    /** Says why the grid is empty and offers the one thing that would fill it. */
    private fun renderEmpty(nothingShown: Boolean, noStickers: Boolean, query: String, narrowed: Boolean) {
        emptyState.visibility = if (nothingShown) View.VISIBLE else View.GONE
        if (!nothingShown) return
        fun show(icon: Int, title: String, body: String, action: String? = null, onAction: (() -> Unit)? = null) {
            emptyIcon.setImageResource(icon)
            emptyTitle.text = title
            emptyBody.text = body
            emptyAction.visibility = if (action == null) View.GONE else View.VISIBLE
            emptyAction.text = action
            emptyAction.setOnClickListener { onAction?.invoke() }
        }
        when {
            noStickers && indexState.running ->
                show(R.drawable.art_heart_cat, getString(R.string.reading_title), getString(R.string.reading_body))
            noStickers ->
                show(
                    R.drawable.art_smug_cat,
                    getString(R.string.empty_folder_title),
                    getString(R.string.empty_folder_body),
                    getString(R.string.empty_folder_action),
                    ::chooseFolder,
                )
            query.isNotEmpty() && pictures.looking(query) ->
                show(R.drawable.art_heart_cat, getString(R.string.looking_title), getString(R.string.looking_body, query))
            query.isNotEmpty() ->
                show(
                    R.drawable.art_crying_cat,
                    getString(R.string.empty_search_title, query),
                    getString(if (narrowed) R.string.empty_search_group else R.string.empty_search_all),
                    getString(if (narrowed) R.string.empty_search_everything else R.string.clear_search),
                ) {
                    if (narrowed) {
                        chipId = Chips.ALL
                        personKey = null
                        render()
                    } else {
                        search.setText("")
                    }
                }
            else ->
                show(R.drawable.art_smug_cat, getString(R.string.empty_group_title), getString(R.string.empty_group_body), getString(R.string.show_all)) {
                    chipId = Chips.ALL
                    personKey = null
                    render()
                }
        }
    }

    private fun renderChips(chips: List<app.stickerfind.data.Chip>, selectedId: String, all: List<Sticker>) {
        val signature = chips.joinToString("|") { it.id } + ">" + selectedId
        if (signature == chipsShown) return
        chipsShown = signature
        filters.removeAllViews()
        for (c in chips) {
            val on = c.id == selectedId
            filters.addView(
                // Each group shows what is in it: its first sticker, in small.
                Ui.pictureChip(this, c.label, on, if (c.id == Chips.ALL) null else all.firstOrNull(c.matches)?.uri) {
                    chipId = if (on) Chips.ALL else c.id
                    render()
                },
                LinearLayout.LayoutParams(WRAP_CONTENT, dp(40)).apply { marginEnd = dp(8) },
            )
        }
        filters.addView(HelpSheet.button(this, Topic.GROUPS), LinearLayout.LayoutParams(dp(44), dp(44)))
        // A chosen group may sit off the end of the row; bring it into view.
        val at = chips.indexOfFirst { it.id == selectedId }
        filters.post {
            val view = filters.getChildAt(at) ?: return@post
            (filters.parent as HorizontalScrollView).smoothScrollTo((view.left - dp(40)).coerceAtLeast(0), 0)
        }
    }

    // ---- setup card ----

    /**
     * The folder is chosen by the time this shows. What is left are the two switches that let a
     * picked sticker go straight into the chat, one at a time: done steps are ticked, the next
     * one is opened up with its button, and the one after waits.
     */
    private fun renderSetup(keyboard: Boolean, helper: Boolean) {
        val signature = "$keyboard|$helper"
        setupCount.text = getString(R.string.setup_count, 1 + (if (keyboard) 1 else 0) + (if (helper) 1 else 0), 3)
        if (signature == setupShown) return
        setupShown = signature
        setupSteps.removeAllViews()
        setupSteps.addView(step(1, getString(R.string.setup_folder_done), done = true))
        setupSteps.addView(
            step(
                2,
                getString(if (keyboard) R.string.keyboard_done else R.string.keyboard_title),
                done = keyboard,
                body = getString(R.string.keyboard_body),
                action = getString(R.string.turn_on),
                current = !keyboard,
            ) { Setup.openKeyboardSettings(this) },
        )
        setupSteps.addView(
            step(
                3,
                getString(if (helper) R.string.helper_done else R.string.helper_title),
                done = helper,
                body = getString(R.string.helper_body),
                action = getString(R.string.helper_action),
                current = keyboard && !helper,
                link = getString(R.string.helper_hint),
                onLink = { Setup.explainRestricted(this) },
            ) { Setup.openHelperSettings(this) },
        )
    }

    /** WhatsApp's packs and its saved list live in two other folders; each is one tap and one folder pick away. */
    private fun renderMore(packsOn: Boolean, savedOn: Boolean) {
        val signature = "$packsOn|$savedOn"
        if (signature == moreShown) return
        moreShown = signature
        moreSteps.removeAllViews()
        moreSteps.addView(
            step(
                1,
                getString(if (packsOn) R.string.more_packs_done else R.string.more_packs_title),
                done = packsOn,
                body = getString(R.string.more_packs_body),
                action = getString(R.string.more_add),
                current = !packsOn,
            ) { pickPacks.launch(SettingsActivity.whatsAppFolder(this, "Media/WhatsApp Backup Excluded Stickers")) },
        )
        moreSteps.addView(
            step(
                2,
                getString(if (savedOn) R.string.more_saved_done else R.string.more_saved_title),
                done = savedOn,
                body = getString(R.string.more_saved_body),
                action = getString(R.string.more_add),
                current = !savedOn,
            ) { pickSaved.launch(SettingsActivity.whatsAppFolder(this, "Backups/Stickers")) },
        )
    }

    private fun step(
        number: Int,
        title: String,
        done: Boolean,
        body: String? = null,
        action: String? = null,
        current: Boolean = false,
        link: String? = null,
        onLink: (() -> Unit)? = null,
        onAction: (() -> Unit)? = null,
    ): View {
        val primary = Ui.color(this, androidx.appcompat.R.attr.colorPrimary)
        val dim = Ui.color(this, com.google.android.material.R.attr.colorOnSurfaceVariant)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, dp(6))
        }
        val marker: View = if (done) {
            ImageView(this).apply {
                setImageResource(R.drawable.ic_check_circle)
                setColorFilter(primary)
            }
        } else {
            TextView(this).apply {
                text = number.toString()
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(if (current) Ui.color(context, com.google.android.material.R.attr.colorOnPrimary) else dim)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    if (current) setColor(primary) else setStroke(dp(1), Ui.color(context, com.google.android.material.R.attr.colorOutline))
                }
            }
        }
        // The check icon fills its 24dp box; the numbered dot is drawn a touch smaller to match its weight.
        val inset = if (done) 0 else dp(2)
        row.addView(
            marker,
            LinearLayout.LayoutParams(dp(24) - inset * 2, dp(24) - inset * 2).apply { setMargins(inset, inset, inset, inset) },
        )

        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(
            TextView(this).apply {
                text = title
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleSmall)
                setTextColor(if (current) Ui.color(context, com.google.android.material.R.attr.colorOnSurface) else dim)
                minHeight = dp(24)
                gravity = Gravity.CENTER_VERTICAL
            },
        )
        if (current) {
            if (body != null) {
                column.addView(
                    TextView(this).apply {
                        text = body
                        setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                        setTextColor(dim)
                        setPadding(0, dp(2), 0, dp(10))
                    },
                )
            }
            // Side by side where the words are short enough, one under the other where they aren't.
            val buttons = com.google.android.material.chip.ChipGroup(this).apply { chipSpacingHorizontal = dp(4) }
            if (action != null) {
                buttons.addView(
                    MaterialButton(this).apply {
                        text = action
                        setOnClickListener { onAction?.invoke() }
                    },
                    ViewGroup.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
                )
            }
            if (link != null) {
                buttons.addView(
                    MaterialButton(this, null, androidx.appcompat.R.attr.borderlessButtonStyle).apply {
                        text = link
                        setOnClickListener { onLink?.invoke() }
                    },
                    ViewGroup.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
                )
            }
            column.addView(buttons)
        }
        row.addView(column, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(12) })
        return row
    }

    // ---- tagging and naming ----

    private fun toggle(s: Sticker) {
        if (!selected.remove(s.id)) selected.add(s.id)
        render()
    }

    private fun clearSelection() {
        selected.clear()
        render()
    }

    /** The selected stickers, in the order they are shown. */
    private fun chosen(): List<Sticker> {
        val shown = adapter.shown.filter { it.id in selected }
        val ids = shown.mapTo(HashSet()) { it.id }
        // Some may have been picked under an earlier search.
        return shown + Repo.all.filter { it.id in selected && it.id !in ids }
    }

    private fun tagSelected() {
        val (box, input) = Ui.textField(this, R.string.tags_hint, "", R.string.tags_helper)
        MaterialAlertDialogBuilder(this)
            .setTitle(resources.getQuantityString(R.plurals.tag_title, selected.size, selected.size.toString()))
            .setMessage(R.string.tag_explain)
            .setView(Ui.padded(box))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                Repo.addTags(selected.toList(), input.text.toString())
                clearSelection()
            }
            .show()
        input.requestFocus()
    }

    private fun namePerson(card: PersonCard) {
        val (box, input) = Ui.textField(this, R.string.person_hint, card.name)
        MaterialAlertDialogBuilder(this)
            .setTitle(if (card.name.isBlank()) getString(R.string.person_who) else getString(R.string.person_rename_title, card.name))
            .setMessage(resources.getQuantityString(R.plurals.person_explain, card.stickers, card.stickers.toString()))
            .setView(Ui.padded(box))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val name = input.text.toString().trim()
                personKey = name.ifBlank { card.key }
                Repo.namePeople(card.ids, name)
            }
            .show()
        input.requestFocus()
    }

    private fun showDetails(s: Sticker) = StickerSheet.show(this, s) {
        // Any sticker can become the picture of a new sound sticker.
        makeSound.launch(Intent(this, SoundMakerActivity::class.java).putExtra(SoundMakerActivity.EXTRA_STICKER_ID, s.id))
    }

    private fun dp(v: Int) = Ui.dp(this, v)

    companion object {
        private const val STATE_SOUNDS = "on_sounds"
        private const val STATE_BEGUN = "just_begun"

        /** Stickers sent before the app asks whether to tell about new versions. */
        private const val SENT_SOME = 4

        private const val STICKER = 0
        private const val AD = 1

        /** Where a shortcut on the app's icon leads (res/xml/shortcuts.xml). */
        const val EXTRA_OPEN = "open"
        private const val OPEN_SEARCH = "search"
        private const val OPEN_SOUNDS = "sounds"
        private const val OPEN_MAKE = "make"

        /** From the notification about a new version. */
        const val OPEN_UPDATE = "update"
    }

    // ---- grid ----

    private inner class GridAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private var items: List<Sticker> = emptyList()
        val shown: List<Sticker> get() = items
        private var selectedShown: Set<Long> = emptySet()

        /** Whether this list is one ads may stand in, and how many do. */
        private var room = false
        private var placed = 0

        /** The ad each placed spot was last given, to notice when it gets another. */
        private val given = HashMap<Int, NativeAd?>()

        private fun spots() = if (room) AdSpot.spots(items.size, columns) else 0

        fun isAd(position: Int) = AdSpot.spotAt(position, placed, columns) >= 0

        private fun sticker(position: Int) = items[position - AdSpot.before(position, placed, columns)]

        /** Asks for the ads the user is scrolling towards, a spot ahead of time. */
        fun wantNext() {
            val spots = spots()
            if (spots == 0) return
            val last = (grid.layoutManager as GridLayoutManager).findLastVisibleItemPosition()
            Ads.want(this@MainActivity, Ads.Place.STICKERS, minOf(spots, AdSpot.before(last, Int.MAX_VALUE, columns) + 2))
        }

        /** Puts in, changes or takes out ads without disturbing what the user is looking at. */
        @SuppressLint("NotifyDataSetChanged")
        fun placeAds() {
            val can = minOf(spots(), Ads.filled(this@MainActivity, Ads.Place.STICKERS))
            if (can < placed) {
                placed = can
                notifyDataSetChanged()
                return
            }
            for (spot in 0 until placed) {
                if (given.containsKey(spot) && given[spot] !== ad(spot)) notifyItemChanged(AdSpot.position(spot, columns))
            }
            val lm = grid.layoutManager as GridLayoutManager
            var first = lm.findFirstVisibleItemPosition()
            var last = lm.findLastVisibleItemPosition()
            while (placed < can) {
                val at = AdSpot.position(placed, columns)
                if (!AdSpot.mayAppear(at, first, last)) return
                placed++
                notifyItemInserted(at)
                if (at < first) {
                    first++
                    last++
                }
            }
        }

        private fun ad(spot: Int) = Ads.at(this@MainActivity, Ads.Place.STICKERS, spot)

        inner class AdHolder(val card: AdCard) : RecyclerView.ViewHolder(card.view)

        override fun getItemViewType(position: Int) = if (isAd(position)) AD else STICKER

        inner class Holder(
            val cell: SquareFrameLayout,
            val image: ImageView,
            val tag: TextView,
            val moving: ImageView,
            val tick: ImageView,
        ) : RecyclerView.ViewHolder(cell)

        @SuppressLint("NotifyDataSetChanged")
        fun submit(list: List<Sticker>, room: Boolean) {
            // Rebinding restarts every animation, so leave the grid alone when nothing changed.
            val same = list.size == items.size && list.indices.all { list[it] === items[it] }
            if (same && room == this.room && selectedShown == selected) return
            items = list
            // A list that was already on screen keeps the ads it has; others join as they come into reach.
            val kept = if (this.room) placed else Int.MAX_VALUE
            this.room = room
            placed = minOf(spots(), Ads.filled(this@MainActivity, Ads.Place.STICKERS), kept)
            selectedShown = HashSet(selected)
            notifyDataSetChanged()
        }

        override fun getItemCount() = items.size + placed

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val ctx = parent.context
            if (viewType == AD) return AdHolder(AdCard(ctx, parent))
            val cell = SquareFrameLayout(ctx).apply {
                layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            val image = ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(9), dp(9), dp(9), dp(9))
                foreground = Ui.tileRipple(ctx)
            }
            val tag = TextView(ctx).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(Ui.color(ctx, com.google.android.material.R.attr.colorOnSurfaceInverse))
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dp(8), dp(2), dp(8), dp(2))
                // Dark on any tile, so the label reads whatever the sticker behind it looks like.
                background = Ui.rounded(Ui.color(ctx, com.google.android.material.R.attr.colorSurfaceInverse), dp(10))
            }
            // A small mark on the ones that move, since this grid shows them still.
            val moving = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_play)
                setColorFilter(Ui.color(ctx, com.google.android.material.R.attr.colorOnSurfaceInverse))
                setPadding(dp(3), dp(3), dp(3), dp(3))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Ui.color(ctx, com.google.android.material.R.attr.colorSurfaceInverse))
                }
                alpha = 0.8f
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val tick = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_check_circle)
                setColorFilter(Ui.color(ctx, androidx.appcompat.R.attr.colorPrimary))
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            cell.addView(image, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            cell.addView(
                tag,
                FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    setMargins(dp(4), 0, dp(4), dp(4))
                },
            )
            cell.addView(
                moving,
                FrameLayout.LayoutParams(dp(18), dp(18)).apply {
                    gravity = Gravity.TOP or Gravity.END
                    setMargins(0, dp(5), dp(5), 0)
                },
            )
            cell.addView(
                tick,
                FrameLayout.LayoutParams(dp(22), dp(22)).apply {
                    gravity = Gravity.TOP or Gravity.START
                    setMargins(dp(4), dp(4), 0, 0)
                },
            )
            return Holder(cell, image, tag, moving, tick)
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            if (holder is AdHolder) {
                val spot = AdSpot.spotAt(position, placed, columns)
                val ad = ad(spot)
                given[spot] = ad
                ad?.let(holder.card::show)
                return
            }
            holder as Holder
            val s = sticker(position)
            // Stills here: this grid can show dozens at once. They play in the detail view, the sheet and the keyboard.
            Thumbs.into(holder.image, s.uri, dp(96))
            val isSelected = s.id in selected
            val spoken = s.spoken(this@MainActivity)
            holder.image.contentDescription = if (isSelected) getString(R.string.say_selected, spoken) else spoken
            val label = listOf(s.people, s.tags).filter { it.isNotBlank() }.joinToString(" ")
            holder.tag.text = label
            holder.tag.visibility = if (label.isBlank()) View.GONE else View.VISIBLE
            // A sound sticker gets the speaker instead: the sound is the thing worth knowing about.
            holder.moving.setImageResource(if (s.hasSound) R.drawable.ic_volume else R.drawable.ic_play)
            holder.moving.visibility = if (s.animated || s.hasSound) View.VISIBLE else View.GONE
            holder.tick.visibility = if (isSelected) View.VISIBLE else View.GONE
            holder.image.setBackgroundResource(if (isSelected) R.drawable.bg_tile_selected else R.drawable.bg_tile)
            holder.cell.setOnClickListener { if (selected.isEmpty()) showDetails(s) else toggle(s) }
            holder.cell.setOnLongClickListener {
                toggle(s)
                true
            }
        }
    }
}
