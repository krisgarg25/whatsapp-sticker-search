package app.stickerfind.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.ads.AdCard
import app.stickerfind.ads.Ads
import app.stickerfind.data.Made
import app.stickerfind.data.MadeRepo
import app.stickerfind.data.Repo
import app.stickerfind.data.SoundWords
import app.stickerfind.pack.PackRules
import app.stickerfind.pack.Packs
import app.stickerfind.sound.Playback
import app.stickerfind.ui.help.HelpSheet
import app.stickerfind.ui.help.Topic
import java.io.File

/**
 * The Sounds tab of the main screen: the way into the sound sticker maker, the ready-made packs, the
 * sound stickers found in the user's chats, and the ones made here with the pack that takes them to
 * WhatsApp. Each is a tap from playing or being used.
 */
class SoundTab(
    private val activity: Activity,
    root: View,
    private val onMake: () -> Unit,
    private val onEdit: (Made) -> Unit,
    private val onShowChatSounds: () -> Unit,
    private val toWhatsApp: AddToWhatsApp,
) {
    private val chatCard: View = root.findViewById(R.id.chatSounds)
    private val chatTitle: TextView = root.findViewById(R.id.chatSoundsTitle)
    private val chatBody: TextView = root.findViewById(R.id.chatSoundsBody)
    private val grid: RecyclerView = root.findViewById(R.id.madeGrid)
    private val empty: View = root.findViewById(R.id.madeEmpty)
    private val hint: View = root.findViewById(R.id.madeHint)
    private val madeHead: View = root.findViewById(R.id.madeHead)
    private val adapter = MadeAdapter()
    private val mineCard: View = root.findViewById(R.id.minePack)
    private val mineTitle: TextView = root.findViewById(R.id.minePackTitle)
    private val mineBody: TextView = root.findViewById(R.id.minePackBody)
    private val mineAdd: Button = root.findViewById(R.id.minePackAdd)
    private val readyBox: LinearLayout = root.findViewById(R.id.readyPacks)
    private val ready = ArrayList<ReadyPackCard>()
    private val adBox: FrameLayout = root.findViewById(R.id.soundsAd)
    private val adMid: FrameLayout = root.findViewById(R.id.soundsAdMid)
    private val adPacks = FrameLayout(activity).apply { visibility = View.GONE }
    private val adCards = HashMap<FrameLayout, AdCard>()
    private val page = root as androidx.core.widget.NestedScrollView
    private val search: EditText = root.findViewById(R.id.soundSearch)
    private val field = search.parent as View
    private val searchClear: View = root.findViewById(R.id.soundSearchClear)
    private val searchNone: TextView = root.findViewById(R.id.soundSearchNone)

    /** Everything that isn't a sound, and steps aside while one is being looked for. */
    private val around: List<View> = listOf(R.id.soundsHero, R.id.soundsHow).map(root::findViewById)
    private val query get() = search.text?.toString()?.trim().orEmpty()

    init {
        mineAdd.setOnClickListener {
            mineAdd.isEnabled = false
            toWhatsApp.add(Packs.MINE) {
                mineAdd.isEnabled = true
                checkWhatsApp()
            }
        }
        for (id in readyIds()) {
            val pack = Packs.ready(activity, id) ?: continue
            ready.add(ReadyPackCard(activity, readyBox, pack, toWhatsApp))
            // A long row of packs has room for an ad among them, below what is seen on opening the tab.
            if (ready.size == PACKS_BEFORE_AD) readyBox.addView(adPacks, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                render()
                // What stood above the field is gone, or back: either way it is the field that matters.
                page.post { page.scrollTo(0, if (query.isEmpty()) maxOf(0, field.top - dp(12)) else 0) }
            }
        })
        searchClear.setOnClickListener { search.setText("") }
        // The word list is read from a file the first time.
        Thread {
            Finder.load(activity.applicationContext)
            root.post { if (query.isNotEmpty()) render() }
        }.start()
        root.findViewById<View>(R.id.makeSound).setOnClickListener { onMake() }
        chatCard.setOnClickListener { onShowChatSounds() }
        HelpSheet.wire(activity, root.findViewById(R.id.soundsInfo), Topic.SOUND, Ui.color(activity, com.google.android.material.R.attr.colorOnPrimaryContainer))
        HelpSheet.wire(activity, root.findViewById(R.id.madeInfo), Topic.SOUND)
        page.setOnScrollChangeListener { _: android.view.View, _: Int, _: Int, _: Int, _: Int -> if (adMid.visibility == View.GONE || adPacks.visibility == View.GONE) renderMid() }
        val columns = maxOf(2, (activity.resources.configuration.screenWidthDp - 32) / 150)
        grid.layoutManager = GridLayoutManager(activity, columns)
        grid.adapter = adapter
        grid.itemAnimator = null
    }

    fun render() {
        val made = MadeRepo.all
        val query = query
        val looking = query.isNotEmpty()
        val meaning = if (looking) Finder.meaning(activity, query) else null
        fun found(words: String) = SoundWords.matches(words, query, meaning)
        val shown = made.filter { found(SoundWords.ofMade(it)) }
        adapter.submit(shown)
        var packs = false
        for (card in ready) packs = card.narrow(::found) || packs
        searchClear.visibility = if (looking) View.VISIBLE else View.GONE
        searchNone.visibility = if (looking && shown.isEmpty() && !packs) View.VISIBLE else View.GONE
        if (looking) searchNone.text = activity.getString(R.string.sounds_search_none, query)
        around.forEach { it.visibility = if (looking) View.GONE else View.VISIBLE }
        madeHead.visibility = if (looking && shown.isEmpty()) View.GONE else View.VISIBLE
        empty.visibility = if (made.isEmpty() && !looking) View.VISIBLE else View.GONE
        hint.visibility = if (made.isEmpty()) View.GONE else View.VISIBLE
        // Who searches is after something, and gets just that.
        renderAd()

        val fromChats = Repo.all.count { it.hasSound }
        chatCard.visibility = if (fromChats > 0 && !looking) View.VISIBLE else View.GONE
        if (fromChats > 0) {
            chatTitle.text = activity.resources.getQuantityString(R.plurals.sounds_in_chats, fromChats, fromChats)
            chatBody.setText(R.string.sounds_in_chats_body)
        }

        mineCard.visibility = if (made.isEmpty() || looking) View.GONE else View.VISIBLE
        showMine(mineState)
        if (made.isNotEmpty() && made != checkedFor) checkWhatsApp()
    }

    /** The end of the page and the ready-made packs have room for one each; the middle only when there is plenty of the user's own below it. */
    fun adSpots() = if (MadeRepo.all.size >= ENOUGH_MADE) 3 else 2

    /** The one at the very end has nothing under it to push along, so it can come in whenever it is ready. */
    fun renderAd() {
        put(adBox, if (query.isEmpty()) Ads.at(activity, Ads.Place.SOUNDS, 0) else null)
        renderMid()
    }

    /** The ones in the middle come in only while their place is out of sight, so nothing moves under a finger. */
    private fun renderMid() {
        if (query.isNotEmpty()) {
            put(adPacks, null)
            put(adMid, null)
            return
        }
        putUnseen(adPacks, readyBox.top + adPacks.top, Ads.at(activity, Ads.Place.SOUNDS, 1))
        putUnseen(adMid, readyBox.bottom, if (adSpots() > 2) Ads.at(activity, Ads.Place.SOUNDS, 2) else null)
    }

    private fun putUnseen(place: FrameLayout, at: Int, ad: com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd?) {
        val unseen = at >= page.scrollY + page.height || at < page.scrollY
        if (ad == null || place.visibility == View.VISIBLE || unseen) put(place, ad)
    }

    private fun put(place: FrameLayout, ad: com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd?) {
        if (ad == null) {
            place.removeAllViews()
            adCards.remove(place)
            place.visibility = View.GONE
            return
        }
        val card = adCards.getOrPut(place) { AdCard(activity, place).also { place.addView(it.view) } }
        card.show(ad)
        place.visibility = View.VISIBLE
    }

    /** Asks WhatsApp which of the packs it has; one may have been added or removed there since. */
    fun checkWhatsApp() {
        checkedFor = MadeRepo.all
        toWhatsApp.check(Packs.MINE, ::showMine)
        ready.forEach { it.refresh() }
    }

    private var checkedFor: List<Made>? = null
    private var mineState = AddToWhatsApp.State.OUT

    private fun showMine(state: AddToWhatsApp.State) {
        mineState = state
        val added = state == AddToWhatsApp.State.IN
        val count = MadeRepo.all.size
        // Nothing is said to be in WhatsApp that isn't.
        val without = if (state == AddToWhatsApp.State.OUT) null else MadeRepo.all.take(PackRules.MAX_STICKERS).firstOrNull { !Packs.holds(it) }
        mineTitle.setText(
            if (without != null) R.string.pack_mine_without else when (state) {
                AddToWhatsApp.State.IN -> R.string.pack_mine_in
                AddToWhatsApp.State.BEHIND -> R.string.pack_mine_behind
                AddToWhatsApp.State.OUT -> R.string.pack_mine_out
            },
        )
        mineAdd.visibility = if (added) View.GONE else View.VISIBLE
        mineAdd.setText(if (state == AddToWhatsApp.State.BEHIND) R.string.pack_update else R.string.pack_add)
        val missing = PackRules.MIN_STICKERS - count
        mineBody.text = when {
            without != null -> activity.getString(R.string.pack_mine_without_body, without.title(activity))
            count > PackRules.MAX_STICKERS -> activity.getString(R.string.pack_mine_full, PackRules.MAX_STICKERS)
            missing > 0 -> activity.resources.getQuantityString(R.plurals.pack_mine_few, missing, missing)
            added -> activity.getString(R.string.pack_mine_in_body)
            state == AddToWhatsApp.State.BEHIND -> activity.getString(R.string.pack_mine_behind_body)
            else -> activity.getString(R.string.pack_mine_out_body)
        }
    }

    /** New Year stickers are only worth offering around New Year; for the rest it depends on what the user reads. */
    private fun readyIds(): List<String> {
        val today = java.time.LocalDate.now()
        val season = (today.monthValue == 12 && today.dayOfMonth >= 10) || (today.monthValue == 1 && today.dayOfMonth <= 15)
        return Packs.shownTo(Finder.tongues(activity), season)
    }

    /** Opens the sheet for a sticker just made, so the next step is right there. */
    fun open(id: Long) {
        MadeRepo.all.firstOrNull { it.id == id }?.let { SoundUseSheet.show(activity, it, playNow = true, toWhatsApp, onEdit) }
    }

    private fun dp(v: Int) = Ui.dp(activity, v)

    private companion object {
        /** Sounds made here before a second ad has room above them. */
        const val ENOUGH_MADE = 4

        /** Ready-made packs above the ad that stands among them. */
        const val PACKS_BEFORE_AD = 3
    }

    private inner class MadeAdapter : RecyclerView.Adapter<MadeAdapter.Holder>() {
        private var items: List<Made> = emptyList()

        inner class Holder(
            val card: LinearLayout,
            val image: ImageView,
            val play: ImageView,
            val name: TextView,
            val length: TextView,
        ) : RecyclerView.ViewHolder(card)

        @SuppressLint("NotifyDataSetChanged")
        fun submit(list: List<Made>) {
            if (list == items) return
            items = list
            notifyDataSetChanged()
        }

        override fun getItemCount() = items.size

        private fun refresh(holder: Holder) {
            val at = holder.bindingAdapterPosition
            if (at != RecyclerView.NO_POSITION) notifyItemChanged(at)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val ctx = parent.context
            val card = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
                setPadding(dp(4), dp(4), dp(4), dp(10))
            }
            val tile = SquareFrameLayout(ctx).apply {
                setBackgroundResource(R.drawable.bg_tile)
                foreground = Ui.tileRipple(ctx)
            }
            val image = ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(10), dp(10), dp(10), dp(10))
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            tile.addView(image, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            // Its own target: hear it without opening anything.
            val play = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_volume)
                setColorFilter(android.graphics.Color.WHITE)
                scaleType = ImageView.ScaleType.CENTER
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(0xCC172220.toInt())
                }
            }
            tile.addView(
                play,
                FrameLayout.LayoutParams(dp(40), dp(40)).apply {
                    gravity = Gravity.BOTTOM or Gravity.END
                    setMargins(0, 0, dp(6), dp(6))
                },
            )
            card.addView(tile, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            val name = TextView(ctx).apply {
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleSmall)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(4), dp(8), dp(4), 0)
            }
            card.addView(name)
            val length = TextView(ctx).apply {
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                setTextColor(Ui.color(ctx, com.google.android.material.R.attr.colorOnSurfaceVariant))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(dp(4), 0, dp(4), 0)
            }
            card.addView(length)
            return Holder(card, image, play, name, length)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val m = items[position]
            Thumbs.into(holder.image, m.pictureUri, dp(160), m.animated)
            holder.name.text = m.title(activity)
            holder.length.text = activity.getString(R.string.sounds_tile_length, WaveView.seconds(m.durationMs))
            val playing = Playback.playing == m.sound
            holder.play.setImageResource(if (playing) R.drawable.ic_stop else R.drawable.ic_volume)
            holder.play.contentDescription = activity.getString(if (playing) R.string.maker_stop else R.string.sounds_play_named, m.title(activity))
            holder.play.setOnClickListener {
                if (Playback.playing == m.sound) {
                    Playback.stop()
                } else {
                    Playback.playFile(activity, File(m.sound)) { refresh(holder) }
                    (holder.image.drawable as? android.graphics.drawable.AnimatedImageDrawable)?.let {
                        it.stop()
                        it.start()
                    }
                }
                refresh(holder)
            }
            holder.card.contentDescription = activity.getString(R.string.sounds_tile_description, m.title(activity), WaveView.seconds(m.durationMs))
            holder.card.setOnClickListener { SoundUseSheet.show(activity, m, playNow = false, toWhatsApp, onEdit) }
            (holder.image.parent as View).setOnClickListener { SoundUseSheet.show(activity, m, playNow = false, toWhatsApp, onEdit) }
        }
    }
}
