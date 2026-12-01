package app.stickerfind.ui

import android.app.Activity
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.stickerfind.R
import app.stickerfind.Thumbs
import app.stickerfind.data.Repo
import app.stickerfind.data.Search
import app.stickerfind.data.Sticker
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.color.MaterialColors

/** Picks one sticker from the library, with the same word search as everywhere else. */
object StickerPickSheet {
    fun show(activity: Activity, onPick: (Sticker) -> Unit) {
        val ctx = activity
        val dp = { v: Int -> Ui.dp(ctx, v) }
        val sheet = BottomSheetDialog(ctx)
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(12), dp(8))
        }
        column.addView(BottomSheetDragHandleView(ctx), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        column.addView(
            TextView(ctx).apply {
                setText(R.string.pick_sticker_title)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleMedium)
                setPadding(dp(8), 0, dp(8), dp(8))
            },
        )
        val dim = MaterialColors.getColorStateListOrNull(ctx, com.google.android.material.R.attr.colorOnSurfaceVariant)
        val search = EditText(ctx).apply {
            setHint(R.string.search_hint)
            setHintTextColor(dim)
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            textSize = 16f
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0)
            compoundDrawablePadding = dp(12)
            compoundDrawableTintList = dim
            background = Ui.rounded(Ui.color(context, com.google.android.material.R.attr.colorSurfaceContainerHighest), dp(24))
            setPaddingRelative(dp(16), 0, dp(16), 0)
        }
        column.addView(search, LinearLayout.LayoutParams(MATCH_PARENT, dp(48)).apply { bottomMargin = dp(8) })

        val cellDp = 96
        val px = dp(cellDp)
        val empty = TextView(ctx).apply {
            gravity = Gravity.CENTER
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
            setTextColor(Ui.color(ctx, com.google.android.material.R.attr.colorOnSurfaceVariant))
            visibility = View.GONE
        }
        val adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            var items: List<Sticker> = emptyList()
            override fun getItemCount() = items.size
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val cell = SquareFrameLayout(ctx).apply {
                    layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                }
                val image = ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    setBackgroundResource(R.drawable.bg_tile)
                    foreground = Ui.tileRipple(ctx)
                }
                cell.addView(image, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                return object : RecyclerView.ViewHolder(cell) {}
            }
            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val s = items[position]
                val image = (holder.itemView as ViewGroup).getChildAt(0) as ImageView
                Thumbs.into(image, s.uri, px)
                image.contentDescription = s.text.ifBlank { s.tags.ifBlank { "Sticker" } }
                holder.itemView.setOnClickListener {
                    sheet.dismiss()
                    onPick(s)
                }
            }
        }
        val grid = RecyclerView(ctx).apply {
            layoutManager = GridLayoutManager(ctx, maxOf(3, (resources.configuration.screenWidthDp - 24) / cellDp))
            this.adapter = adapter
            itemAnimator = null
        }
        val frame = FrameLayout(ctx).apply {
            addView(grid, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(empty, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        column.addView(frame, LinearLayout.LayoutParams(MATCH_PARENT, (ctx.resources.displayMetrics.heightPixels * 0.6f).toInt()))

        fun refresh() {
            val q = search.text.toString()
            adapter.items = Search.query(Repo.all, q, limit = 600)
            adapter.notifyDataSetChanged()
            empty.visibility = if (adapter.items.isEmpty()) View.VISIBLE else View.GONE
            empty.text = if (Repo.all.isEmpty()) ctx.getString(R.string.pick_sticker_none) else ctx.getString(R.string.pick_sticker_nothing, q)
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = refresh()
        })
        refresh()
        sheet.setContentView(column)
        sheet.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        sheet.behavior.skipCollapsed = true
        sheet.show()
    }
}
