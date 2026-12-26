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
import app.stickerfind.data.Search
import app.stickerfind.data.Semantic
import app.stickerfind.data.Sticker
import app.stickerfind.index.IndexState
import app.stickerfind.index.Indexer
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
    private lateinit var starCard: View
    private lateinit var search: EditText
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
    private val peopleAdapter = FaceStrip(prompt = "Name?", onHold = ::namePerson) { card ->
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
            askAboutAds()
            wantAds()
        }
    }
    private val adsListener: () -> Unit = {
        adapter.placeAd()
        if (::soundTab.isInitialized) soundTab.renderAd()
    }
    private val madeListener: () -> Unit = { if (::soundTab.isInitialized) soundTab.render() }

    private val toWhatsApp = AddToWhatsApp(this)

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
        pictures = PictureLookup(this) { render() }

        val root = findViewById<View>(R.id.root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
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
        starCard = findViewById(R.id.starCard)
        search = findViewById(R.id.search)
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
        findViewById<View>(R.id.settings).setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        help.setOnClickListener { openGuide() }
        guideCard.setOnClickListener { openGuide() }
        findViewById<View>(R.id.guideDismiss).setOnClickListener {
            Prefs.setGuideSeen(this, true)
            render()
        }
        findViewById<View>(R.id.starDismiss).setOnClickListener { starDone() }
        findViewById<View>(R.id.starRate).setOnClickListener {
            starDone()
            Links.rate(this)
        }
        findViewById<View>(R.id.starGithub).setOnClickListener {
            starDone()
            Links.star(this)
        }
        findViewById<View>(R.id.setupSkip).setOnClickListener {
            Prefs.setSetupSkipped(this, true)
            render()
        }
        findViewById<View>(R.id.moreSkip).setOnClickListener {
            Prefs.setMoreSkipped(this, true)
            render()
        }
        findViewById<View>(R.id.searchBar).setOnClickListener {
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
        grid.layoutManager = GridLayoutManager(this, columns).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int) = if (position == adapter.adAt) columns else 1
            }
        }
        grid.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(list: RecyclerView, state: Int) {
                // An ad that came while its spot was on screen goes in once the user has moved on.
                if (state == RecyclerView.SCROLL_STATE_IDLE) list.post { adapter.placeAd() }
            }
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
    }

    override fun onStop() {
        Repo.removeListener(repoListener)
        MadeRepo.removeListener(madeListener)
        Ads.removeListener(adsListener)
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
            Ads.want(this, Ads.Place.SOUNDS)
        } else if (Setup.hasFolder(this) && AdSpot.of(Repo.all.size, columns) >= 0) {
            Ads.want(this, Ads.Place.STICKERS)
        }
    }

    /**
     * The question about ads, once: when someone comes back to a library that is up and running,
     * not in the middle of setting up, reading or something they opened the app to do.
     */
    private fun askAboutAds() {
        if (questionUp || Prefs.adsAsked(this) || justBegun || !Setup.hasFolder(this) || Repo.all.isEmpty()) return
        if (indexState.running || onSounds || startTyping || selected.isNotEmpty() || !search.text.isNullOrEmpty()) return
        questionUp = true
        startActivity(Intent(this, AdsChoiceActivity::class.java))
    }

    private fun starDone() {
        Prefs.setStarAsked(this, true)
        render()
    }

    private fun renderTabs() {
        val folder = Setup.hasFolder(this)
        // Sound stickers need no folder, so they are there to use before one has been chosen.
        tabs.visibility = if (imeUp) View.GONE else View.VISIBLE
        welcome.visibility = if (!folder && !onSounds) View.VISIBLE else View.GONE
        library.visibility = if (folder && !onSounds) View.VISIBLE else View.GONE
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
        askAboutAds()
        wantAds()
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
        welcomeError.text = indexState.error
        welcomeError.visibility = if (!folder && indexState.error != null) View.VISIBLE else View.GONE

        val n = NumberFormat.getIntegerInstance()
        val problem = folder && !indexState.running && indexState.error != null
        status.text = when {
            indexState.running && indexState.resting != null ->
                "Paused, ${indexState.resting} · ${n.format(indexState.done)} of ${n.format(indexState.total)}"
            indexState.running -> "Reading stickers · ${n.format(indexState.done)} of ${n.format(indexState.total)}"
            problem -> indexState.error
            !folder -> "Your stickers stay on this phone"
            else -> {
                val withText = all.count { it.text.isNotBlank() }
                val named = Repo.people.map { it.name }.filter { it.isNotBlank() }.distinct().size
                buildString {
                    append("${n.format(all.size)} ${if (all.size == 1) "sticker" else "stickers"}")
                    if (withText > 0) append(" · ${n.format(withText)} with text")
                    if (named > 0) append(" · $named ${if (named == 1) "person" else "people"}")
                }
            }
        }
        status.setTextColor(Ui.color(this, if (problem) androidx.appcompat.R.attr.colorError else com.google.android.material.R.attr.colorOnSurfaceVariant))
        progress.visibility = if (indexState.running) View.VISIBLE else View.GONE
        if (indexState.running && indexState.total > 0) {
            progress.max = indexState.total
            progress.setProgressCompat(indexState.done, true)
        }
        if (onSounds) soundTab.render()
        if (!folder) return

        // Direct sending is optional: once both switches are on, or the user has said "not now", the card goes.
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

        val showGuide = guideCard.visibility == View.VISIBLE
        val showStar = !showSetup && !showMore && !showGuide && Prefs.adsAsked(this) && !Prefs.starAsked(this) &&
            Repo.everything.sumOf { it.uses } >= SENT_ENOUGH
        starCard.visibility = if (showStar) View.VISIBLE else View.GONE

        cards = PersonCard.build(all, Repo.people)
        val person = cards.firstOrNull { it.key == personKey }
        if (person == null) personKey = null
        peopleSection.visibility = if (cards.isEmpty()) View.GONE else View.VISIBLE
        peopleAdapter.submit(cards, personKey)
        personBar.visibility = if (person == null) View.GONE else View.VISIBLE
        if (person != null) {
            personTitle.text = "${person.name.ifBlank { "Someone" }} · ${person.stickers} ${if (person.stickers == 1) "sticker" else "stickers"}"
            personName.text = if (person.name.isBlank()) "Name them" else "Rename"
        }

        val chips = Chips.build(all, Repo.people, extras = true)
        val chip = chips.firstOrNull { it.id == chipId } ?: chips.first().also { chipId = it.id }
        renderChips(chips, chip.id)

        var pool = if (chip.id == Chips.ALL) all else all.filter(chip.matches)
        if (person != null) pool = pool.filter(person::has)

        val query = search.text?.toString().orEmpty().trim()
        searchClear.visibility = if (search.text.isNullOrEmpty()) View.GONE else View.VISIBLE
        val shown = if (query.isEmpty()) {
            pool
        } else {
            val byWords = Search.query(pool, query, limit = 2000)
            val vector = pictures.get(query)
            if (vector != null) Semantic.merge(byWords, Semantic.rank(pool, vector)) else byWords
        }
        // Only in the whole list: someone searching or in a group is after something.
        adapter.submit(shown, room = query.isEmpty() && chip.id == Chips.ALL && person == null)
        renderEmpty(shown.isEmpty(), all.isEmpty(), query, chip.id != Chips.ALL || person != null)

        selected.retainAll(all.mapTo(HashSet()) { it.id })
        selectionBar.visibility = if (selected.isEmpty()) View.GONE else View.VISIBLE
        selectionCount.text = "${selected.size} selected"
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
                show(R.drawable.ic_sticker_outline, getString(R.string.reading_title), getString(R.string.reading_body))
            noStickers ->
                show(
                    R.drawable.ic_folder,
                    "No stickers in that folder yet",
                    "Stickers you send or receive in WhatsApp show up here by themselves.",
                    "Choose a different folder",
                    ::chooseFolder,
                )
            query.isNotEmpty() && pictures.looking(query) ->
                show(R.drawable.ic_search, getString(R.string.looking_title), getString(R.string.looking_body, query))
            query.isNotEmpty() ->
                show(
                    R.drawable.ic_search,
                    "Nothing matches “$query”",
                    if (narrowed) "Try searching all your stickers instead of just this group." else "Try another word, or describe what the sticker shows.",
                    if (narrowed) "Search everything" else "Clear search",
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
                show(R.drawable.ic_sticker_outline, "Nothing here yet", "No stickers fall into this group.", "Show all") {
                    chipId = Chips.ALL
                    personKey = null
                    render()
                }
        }
    }

    private fun renderChips(chips: List<app.stickerfind.data.Chip>, selectedId: String) {
        val signature = chips.joinToString("|") { it.id } + ">" + selectedId
        if (signature == chipsShown) return
        chipsShown = signature
        filters.removeAllViews()
        for (c in chips) {
            val on = c.id == selectedId
            filters.addView(
                Ui.chip(this, c.label, on) {
                    chipId = if (on) Chips.ALL else c.id
                    render()
                },
                Ui.chipParams(this),
            )
        }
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
        setupCount.text = "${1 + (if (keyboard) 1 else 0) + (if (helper) 1 else 0)} of 3 done"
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
            val buttons = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            if (action != null) {
                buttons.addView(
                    MaterialButton(this).apply {
                        text = action
                        setOnClickListener { onAction?.invoke() }
                    },
                    LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT),
                )
            }
            if (link != null) {
                buttons.addView(
                    MaterialButton(this, null, androidx.appcompat.R.attr.borderlessButtonStyle).apply {
                        text = link
                        setOnClickListener { onLink?.invoke() }
                    },
                    LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(4) },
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
            .setTitle("Tag ${selected.size} ${if (selected.size == 1) "sticker" else "stickers"}")
            .setMessage("Tags are words you can search by. They are added to any tags these stickers already have.")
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
            .setTitle(if (card.name.isBlank()) "Who is this?" else "Rename ${card.name}")
            .setMessage(
                "Their name will find all ${card.stickers} of their stickers, and new ones as they arrive. " +
                    "Use the same name twice to merge two faces into one person.",
            )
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

    private fun showDetails(s: Sticker) {
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val image = ImageView(this).apply {
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundResource(R.drawable.bg_tile)
        }
        Thumbs.into(image, s.uri, dp(180), s.animated)
        column.addView(image, LinearLayout.LayoutParams(dp(200), dp(200)).apply { gravity = Gravity.CENTER_HORIZONTAL })

        lateinit var dialog: androidx.appcompat.app.AlertDialog
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        actions.addView(
            MaterialButton(this).apply {
                setText(R.string.send)
                setIconResource(R.drawable.ic_send)
                setOnClickListener {
                    dialog.dismiss()
                    SendTo.chats(this@MainActivity, listOf(s))
                }
            },
        )
        actions.addView(
            MaterialButton(this, null, com.google.android.material.R.attr.materialIconButtonFilledTonalStyle).apply {
                setIconResource(R.drawable.ic_share)
                contentDescription = getString(R.string.send_other)
                setOnClickListener {
                    dialog.dismiss()
                    SendTo.otherApps(this@MainActivity, listOf(s))
                }
            },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginStart = dp(8) },
        )
        column.addView(actions, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })

        fun line(label: String, value: String) {
            if (value.isBlank()) return
            column.addView(
                TextView(this).apply {
                    text = label
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelMedium)
                    setTextColor(Ui.color(context, com.google.android.material.R.attr.colorOnSurfaceVariant))
                    setPadding(0, dp(14), 0, 0)
                },
            )
            column.addView(
                TextView(this).apply {
                    text = value.trim().replace('\n', ' ')
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
                    setTextIsSelectable(true)
                },
            )
        }
        line("Text on it", s.text)
        if (s.indexed && s.text.isBlank()) line("Text on it", "None found")
        line("Also found by", s.alt)
        line(
            "Group",
            listOf(s.group, if (s.animated) getString(R.string.animated) else "", if (s.hasSound) getString(R.string.sound_group) else "")
                .filter { it.isNotBlank() }.joinToString(" · "),
        )
        line("People", s.people)
        line("About it", s.about)
        if (s.hasSound) {
            line(
                getString(R.string.sound_detail_label),
                getString(
                    when {
                        s.saved -> R.string.sound_detail_saved
                        Prefs.savedUri(this) == null -> R.string.sound_detail_unknown
                        else -> R.string.sound_detail_unsaved
                    },
                ),
            )
        }

        val (box, input) = Ui.textField(this, R.string.tags_hint, s.tags, R.string.tags_helper)
        column.addView(box, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(20) })

        dialog = MaterialAlertDialogBuilder(this)
            .setView(Ui.padded(android.widget.ScrollView(this).apply { addView(column) }))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ -> Repo.setTags(listOf(s.id), input.text.toString()) }
            // Any sticker can become the picture of a new sound sticker.
            .setNeutralButton(R.string.details_add_sound) { _, _ ->
                makeSound.launch(Intent(this, SoundMakerActivity::class.java).putExtra(SoundMakerActivity.EXTRA_STICKER_ID, s.id))
            }
            .show()
    }

    private fun dp(v: Int) = Ui.dp(this, v)

    private companion object {
        const val STATE_SOUNDS = "on_sounds"
        const val STATE_BEGUN = "just_begun"

        /** Stickers sent before the app asks for a star or a rating. */
        const val SENT_ENOUGH = 10

        const val STICKER = 0
        const val AD = 1

        /** Where a shortcut on the app's icon leads (res/xml/shortcuts.xml). */
        const val EXTRA_OPEN = "open"
        const val OPEN_SEARCH = "search"
        const val OPEN_SOUNDS = "sounds"
        const val OPEN_MAKE = "make"
    }

    // ---- grid ----

    private inner class GridAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private var items: List<Sticker> = emptyList()
        val shown: List<Sticker> get() = items
        private var selectedShown: Set<Long> = emptySet()

        /** Whether this list is one an ad may stand in, and the ad standing in it. */
        private var room = false
        private var ad: NativeAd? = null

        /** Where the ad is among the stickers, or -1. */
        val adAt: Int get() = if (ad == null || !room) -1 else AdSpot.of(items.size, columns)

        private fun sticker(position: Int): Sticker {
            val at = adAt
            return items[if (at in 0 until position) position - 1 else position]
        }

        /** Puts in, changes or takes out the ad without disturbing what the user is looking at. */
        fun placeAd() {
            val now = Ads.at(this@MainActivity, Ads.Place.STICKERS)
            if (now === ad) return
            val was = adAt
            if (now == null) {
                ad = null
                if (was >= 0) notifyItemRemoved(was)
                return
            }
            if (was >= 0) {
                ad = now
                notifyItemChanged(was)
                return
            }
            val at = if (room) AdSpot.of(items.size, columns) else -1
            val lm = grid.layoutManager as GridLayoutManager
            if (at >= 0 && !AdSpot.mayAppear(at, lm.findFirstVisibleItemPosition(), lm.findLastVisibleItemPosition())) return
            ad = now
            if (at >= 0) notifyItemInserted(at)
        }

        inner class AdHolder(val card: AdCard) : RecyclerView.ViewHolder(card.view)

        override fun getItemViewType(position: Int) = if (position == adAt) AD else STICKER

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
            this.room = room
            selectedShown = HashSet(selected)
            notifyDataSetChanged()
        }

        override fun getItemCount() = items.size + if (adAt >= 0) 1 else 0

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val ctx = parent.context
            if (viewType == AD) return AdHolder(AdCard(ctx, parent))
            val cell = SquareFrameLayout(ctx).apply {
                layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
                setPadding(dp(4), dp(4), dp(4), dp(4))
            }
            val image = ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(8), dp(8), dp(8), dp(8))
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
                ad?.let(holder.card::show)
                return
            }
            holder as Holder
            val s = sticker(position)
            // Stills here: this grid can show dozens at once. They play in the detail view, the sheet and the keyboard.
            Thumbs.into(holder.image, s.uri, dp(96))
            val isSelected = s.id in selected
            holder.image.contentDescription = buildString {
                append(s.text.ifBlank { s.tags.ifBlank { "Sticker" } })
                if (s.hasSound) append(", with sound")
                if (isSelected) append(", selected")
            }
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
