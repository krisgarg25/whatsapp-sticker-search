package app.stickerfind.ui

import android.widget.Toast
import androidx.activity.ComponentActivity
import app.stickerfind.R
import app.stickerfind.data.Sticker
import app.stickerfind.pack.OwnPacks
import app.stickerfind.pack.PackRules
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import java.util.concurrent.Executors

/** Turns stickers from the library into a pack in WhatsApp's own tray: a name, a moment's work, and WhatsApp asks to add it. */
object MakePack {
    private val io = Executors.newSingleThreadExecutor()

    fun ask(activity: ComponentActivity, toWhatsApp: AddToWhatsApp, stickers: List<Sticker>, name: String, done: () -> Unit = {}) {
        val most = PackRules.MAX_STICKERS
        val (box, input) = Ui.textField(activity, R.string.own_pack_name, name, R.string.own_pack_helper)
        val count = minOf(stickers.size, most)
        val message = if (stickers.size > most) {
            activity.getString(R.string.own_pack_body_many, stickers.size, most)
        } else {
            activity.resources.getQuantityString(R.plurals.own_pack_body, count, count)
        }
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.own_pack_title)
            .setMessage(message)
            .setView(Ui.padded(box))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.own_pack_make) { _, _ ->
                val chosen = input.text.toString().trim().take(MAX_NAME).ifEmpty { activity.getString(R.string.own_pack_untitled) }
                make(activity, toWhatsApp, stickers, chosen, done)
            }
            .show()
        if (name.isEmpty()) input.requestFocus()
    }

    private fun make(activity: ComponentActivity, toWhatsApp: AddToWhatsApp, stickers: List<Sticker>, name: String, done: () -> Unit) {
        val total = minOf(stickers.size, PackRules.MAX_STICKERS)
        val bar = LinearProgressIndicator(activity).apply { max = total }
        var stopped = false
        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.own_pack_working)
            .setView(Ui.padded(bar))
            .setNegativeButton(R.string.cancel) { _, _ -> stopped = true }
            .setOnCancelListener { stopped = true }
            .show()
        val app = activity.applicationContext
        io.execute {
            val result = try {
                Result.success(
                    OwnPacks.add(app, name, stickers) { n ->
                        activity.runOnUiThread { bar.setProgressCompat(n, true) }
                        !stopped
                    },
                )
            } catch (e: Throwable) {
                android.util.Log.w("StickerPack", "couldn't make the pack", e)
                Result.failure(e)
            }
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                dialog.dismiss()
                result.onSuccess { pack ->
                    if (pack != null) {
                        toWhatsApp.add(pack.id) { ok ->
                            if (ok) Toast.makeText(activity, activity.getString(R.string.own_pack_added, pack.name), Toast.LENGTH_LONG).show()
                            done()
                        }
                    }
                }.onFailure { e ->
                    val text = if (e is OwnPacks.TooFew) R.string.own_pack_few else R.string.pack_failed
                    Toast.makeText(activity, text, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private const val MAX_NAME = 60
}
