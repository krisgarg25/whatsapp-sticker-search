package app.stickerfind.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.data.Made
import app.stickerfind.data.MadeRepo
import app.stickerfind.data.Repo
import app.stickerfind.sound.Playback
import java.io.File

/**
 * The Sounds tab of the main screen: the way into the sound sticker maker, the sound stickers found
 * in the user's chats, and the ones made here, each a tap from playing or being used.
 */
class SoundTab(
    private val activity: Activity,
    root: View,
    private val onMake: () -> Unit,
    private val onShowChatSounds: () -> Unit,
) {
    private val chatCard: View = root.findViewById(R.id.chatSounds)
    private val chatTitle: TextView = root.findViewById(R.id.chatSoundsTitle)
    private val chatBody: TextView = root.findViewById(R.id.chatSoundsBody)
    private val grid: RecyclerView = root.findViewById(R.id.madeGrid)
    private val empty: View = root.findViewById(R.id.madeEmpty)
    private val hint: View = root.findViewById(R.id.madeHint)
    private val adapter = MadeAdapter()

    init {
        root.findViewById<View>(R.id.makeSound).setOnClickListener { onMake() }
        chatCard.setOnClickListener { onShowChatSounds() }
        val columns = maxOf(2, (activity.resources.configuration.screenWidthDp - 32) / 150)
        grid.layoutManager = GridLayoutManager(activity, columns)
        grid.adapter = adapter
        grid.itemAnimator = null
    }

    fun render() {
        val made = MadeRepo.all
        adapter.submit(made)
        empty.visibility = if (made.isEmpty()) View.VISIBLE else View.GONE
        hint.visibility = if (made.isEmpty()) View.GONE else View.VISIBLE

        val fromChats = Repo.all.count { it.hasSound }
        chatCard.visibility = if (fromChats > 0) View.VISIBLE else View.GONE
        if (fromChats > 0) {
            chatTitle.text = activity.resources.getQuantityString(R.plurals.sounds_in_chats, fromChats, fromChats)
            chatBody.setText(R.string.sounds_in_chats_body)
        }
    }

    /** Opens the sheet for a sticker just made, so the next step is right there. */
    fun open(id: Long) {
        MadeRepo.all.firstOrNull { it.id == id }?.let { SoundUseSheet.show(activity, it, playNow = true) }
    }

    private fun dp(v: Int) = Ui.dp(activity, v)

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
            holder.name.text = m.label
            holder.length.text = activity.getString(R.string.sounds_tile_length, WaveView.seconds(m.durationMs))
            val playing = Playback.playing == m.sound
            holder.play.setImageResource(if (playing) R.drawable.ic_stop else R.drawable.ic_volume)
            holder.play.contentDescription = activity.getString(if (playing) R.string.maker_stop else R.string.sounds_play_named, m.label)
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
            holder.card.contentDescription = activity.getString(R.string.sounds_tile_description, m.label, WaveView.seconds(m.durationMs))
            holder.card.setOnClickListener { SoundUseSheet.show(activity, m, playNow = false) }
            (holder.image.parent as View).setOnClickListener { SoundUseSheet.show(activity, m, playNow = false) }
        }
    }
}
