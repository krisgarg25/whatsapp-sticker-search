package app.stickerfind.ui

import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import app.stickerfind.data.Sticker

/**
 * Updates a sticker grid by the rows that actually changed. Typing a letter then moves or adds a
 * few cells instead of redrawing the whole grid, which is what made the results blink.
 */
object StickerDiff {
    fun apply(old: List<Sticker>, new: List<Sticker>, adapter: RecyclerView.Adapter<*>) {
        DiffUtil.calculateDiff(
            object : DiffUtil.Callback() {
                override fun getOldListSize() = old.size
                override fun getNewListSize() = new.size
                override fun areItemsTheSame(oldPos: Int, newPos: Int) = old[oldPos].id == new[newPos].id
                override fun areContentsTheSame(oldPos: Int, newPos: Int) = old[oldPos] == new[newPos]
            },
        ).dispatchUpdatesTo(adapter)
    }
}
