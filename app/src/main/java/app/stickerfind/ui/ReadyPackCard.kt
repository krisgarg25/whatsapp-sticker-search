package app.stickerfind.ui

import android.app.Activity
import android.graphics.BitmapFactory
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.stickerfind.R
import app.stickerfind.data.SoundWords
import app.stickerfind.pack.Pack
import app.stickerfind.pack.PackLock
import app.stickerfind.pack.Packs
import app.stickerfind.pack.WhatsApp
import app.stickerfind.sound.Playback
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import java.util.concurrent.Executors

/**
 * A pack that ships with the app, in the Sounds tab: its stickers in a row, each playing its sound
 * when tapped, and one button that adds them all to WhatsApp. One that is still closed can be heard
 * and looked at all the same; its button asks about opening it.
 */
class ReadyPackCard(
    private val activity: Activity,
    parent: LinearLayout,
    private val pack: Pack,
    private val toWhatsApp: AddToWhatsApp,
) {
    private val add: MaterialButton
    private val card = MaterialCardView(activity)
    private val tiles = ArrayList<Pair<View, String>>()
    private val count = TextView(activity)
    private var added = false
    private val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }

    init {
        val dim = Ui.color(activity, com.google.android.material.R.attr.colorOnSurfaceVariant)
        card.apply {
            setCardBackgroundColor(Ui.color(activity, com.google.android.material.R.attr.colorSurfaceContainerLow))
            radius = dp(24).toFloat()
            cardElevation = 0f
            strokeWidth = 0
        }
        val column = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(16), 0, dp(16))
        }
        column.addView(
            TextView(activity).apply {
                text = pack.title(activity)
                setTextAppearance(R.style.TextAppearance_App_CardTitle)
                setPadding(dp(16), 0, dp(16), 0)
                androidx.core.view.ViewCompat.setAccessibilityHeading(this, true)
            },
        )
        column.addView(
            count.apply {
                text = activity.resources.getQuantityString(R.plurals.pack_ready_count, pack.stickers.size, pack.stickers.size)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                setTextColor(dim)
                setPadding(dp(16), dp(2), dp(16), dp(12))
            },
        )
        row.setPadding(dp(12), 0, dp(12), 0)
        for (s in pack.stickers) {
            val tile = tile(s.picture, s.sound, s.name)
            tiles.add(tile to "${s.name} ${s.about} ${SoundWords.ofReady(activity, s.picture)}")
            row.addView(tile, LinearLayout.LayoutParams(dp(92), dp(92)).apply { marginEnd = dp(8) })
        }
        column.addView(
            HorizontalScrollView(activity).apply {
                isHorizontalScrollBarEnabled = false
                clipToPadding = false
                addView(row)
            },
        )
        add = MaterialButton(activity).apply {
            setText(R.string.pack_add)
            setIconResource(R.drawable.ic_add)
            setOnClickListener {
                Playback.stop()
                if (!PackLock.isOpen(activity, pack.id)) {
                    OpenPack.ask(activity, pack) { show(added) }
                } else if (added) {
                    WhatsApp.open(activity)?.let(activity::startActivity)
                } else {
                    isEnabled = false
                    toWhatsApp.add(pack.id, ::show)
                }
            }
        }
        column.addView(
            add,
            LinearLayout.LayoutParams(MATCH_PARENT, dp(52)).apply { setMargins(dp(16), dp(12), dp(16), 0) },
        )
        show(false)
        card.addView(column)
        parent.addView(card, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(12) })
    }

    /** Asks WhatsApp again whether it has the pack; it may have been removed there. */
    fun refresh() = toWhatsApp.check(pack.id) { show(it == AddToWhatsApp.State.IN) }

    /** Leaves only the stickers a search found, and the whole card out if there are none. Returns whether there are any. */
    fun narrow(found: (String) -> Boolean): Boolean {
        var any = false
        for ((tile, words) in tiles) {
            val on = found(words)
            tile.visibility = if (on) View.VISIBLE else View.GONE
            any = any || on
        }
        card.visibility = if (any) View.VISIBLE else View.GONE
        return any
    }

    private fun show(added: Boolean) {
        this.added = added
        add.isEnabled = true
        val n = pack.stickers.size
        // One WhatsApp already has stays usable, whatever happens to the lock afterwards.
        val closed = !added && !PackLock.isOpen(activity, pack.id)
        add.setText(if (closed) R.string.pack_open else if (added) R.string.use_open_whatsapp else R.string.pack_add)
        add.setIconResource(if (closed) R.drawable.ic_lock else if (added) R.drawable.ic_open_in_new else R.drawable.ic_add)
        val words = if (closed) R.plurals.pack_closed_count else if (added) R.plurals.pack_ready_in else R.plurals.pack_ready_count
        count.text = activity.resources.getQuantityString(words, n, n)
    }

    private fun tile(picture: String, sound: String?, name: String): View {
        val tile = FrameLayout(activity).apply {
            setBackgroundResource(R.drawable.bg_tile)
            foreground = Ui.tileRipple(activity)
            contentDescription = activity.getString(R.string.sounds_play_named, name)
        }
        val image = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        tile.addView(image, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        val playing = ImageView(activity).apply {
            setImageResource(R.drawable.ic_volume)
            setColorFilter(android.graphics.Color.WHITE)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(0xCC172220.toInt())
            }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        tile.addView(
            playing,
            FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.TOP or Gravity.END
                setMargins(0, dp(4), dp(4), 0)
            },
        )
        io.execute {
            val bmp = try {
                activity.assets.open(Packs.assetPath(pack.id, picture)).use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })
                }
            } catch (e: Exception) {
                null
            }
            image.post { image.setImageBitmap(bmp) }
        }
        if (sound != null) {
            val key = Packs.assetPath(pack.id, sound)
            tile.setOnClickListener {
                if (Playback.playing == key) {
                    Playback.stop()
                } else if (Playback.playAsset(activity, key, times = 1) { playing.setImageResource(R.drawable.ic_volume) }) {
                    playing.setImageResource(R.drawable.ic_stop)
                }
            }
        }
        return tile
    }

    private fun dp(v: Int) = Ui.dp(activity, v)

    private companion object {
        val io = Executors.newSingleThreadExecutor()
    }
}
