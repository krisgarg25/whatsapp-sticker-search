package app.stickerfind.ui

import android.annotation.SuppressLint
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.data.Person
import app.stickerfind.data.Sticker
import com.google.android.material.color.MaterialColors

/** One person as shown in a strip of faces: every face group that carries the same name. */
class PersonCard(val key: String, val name: String, val ids: List<Long>, val stickers: Int, val face: Person) {
    fun has(s: Sticker) = s.personIds.any { it in ids }

    companion object {
        /**
         * Named people first, then whoever is in the most stickers. An unnamed face only earns a
         * place once it shows up in more than one sticker.
         */
        fun build(all: List<Sticker>, people: List<Person>): List<PersonCard> = people
            .groupBy { it.name.ifBlank { "#${it.id}" } }
            .map { (key, group) ->
                val ids = group.map { it.id }
                PersonCard(key, group.first().name, ids, all.count { s -> s.personIds.any { it in ids } }, group.first())
            }
            // Someone with no stickers among those being shown has no place in the row.
            .filter { it.stickers > 0 && (it.name.isNotBlank() || it.stickers >= 2) }
            .sortedWith(compareByDescending<PersonCard> { it.name.isNotBlank() }.thenByDescending { it.stickers })
    }
}

/**
 * The row of faces in the app and the sticker sheet: tap one to see only that person's stickers.
 * With a [prompt], someone unnamed is labelled with it rather than with a count, and [onHold]
 * is where naming them starts.
 */
class FaceStrip(
    private val prompt: (() -> String)? = null,
    private val onHold: ((PersonCard) -> Unit)? = null,
    private val onTap: (PersonCard) -> Unit,
) : RecyclerView.Adapter<FaceStrip.Holder>() {
    private var items: List<PersonCard> = emptyList()
    private var selected: String? = null

    class Holder(val cell: LinearLayout, val ring: FrameLayout, val face: ImageView, val label: TextView) : RecyclerView.ViewHolder(cell)

    @SuppressLint("NotifyDataSetChanged")
    fun submit(list: List<PersonCard>, selectedKey: String?) {
        // Rebinding reloads every face, so leave the row alone when nothing changed.
        if (selected == selectedKey && list.size == items.size && list.indices.all { list[it].key == items[it].key && list[it].stickers == items[it].stickers }) return
        items = list
        selected = selectedKey
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val ctx = parent.context
        fun dp(v: Int) = (v * ctx.resources.displayMetrics.density + 0.5f).toInt()
        val face = ImageView(ctx).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) = outline.setOval(0, 0, view.width, view.height)
            }
            setBackgroundColor(ctx.getColor(R.color.tile))
        }
        // The ring round the chosen face.
        val ring = FrameLayout(ctx).apply {
            setPadding(dp(3), dp(3), dp(3), dp(3))
            addView(face, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        val label = TextView(ctx).apply {
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        val cell = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = RecyclerView.LayoutParams(dp(68), WRAP_CONTENT)
            setPadding(dp(2), dp(4), dp(2), dp(2))
            addView(ring, LinearLayout.LayoutParams(dp(56), dp(56)))
            addView(label, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(2) })
        }
        return Holder(cell, ring, face, label)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val card = items[position]
        val density = holder.cell.resources.displayMetrics.density
        Thumbs.face(holder.face, card.face.faceUri, card.face.faceBox, (48 * density).toInt())
        val on = card.key == selected
        holder.ring.background = if (on) {
            GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(MaterialColors.getColor(holder.cell, androidx.appcompat.R.attr.colorPrimary))
            }
        } else {
            null
        }
        holder.face.alpha = if (selected == null || on) 1f else 0.45f
        // An unnamed person shows how many stickers they're in, which says more than "?" would.
        holder.label.text = card.name.ifBlank { prompt?.invoke() ?: card.stickers.toString() }
        holder.label.setTextColor(
            MaterialColors.getColor(
                holder.cell,
                when {
                    on -> androidx.appcompat.R.attr.colorPrimary
                    // Still to be named: the accent colour marks it as something to do.
                    prompt != null && card.name.isBlank() -> com.google.android.material.R.attr.colorTertiary
                    else -> com.google.android.material.R.attr.colorOnSurfaceVariant
                },
            ),
        )
        holder.face.contentDescription = card.name.ifBlank { holder.cell.resources.getQuantityString(R.plurals.person_unnamed, card.stickers, card.stickers.toString()) }
        holder.cell.setOnClickListener { onTap(card) }
        if (onHold != null) {
            holder.cell.setOnLongClickListener {
                onHold.invoke(card)
                true
            }
        }
    }
}
