package app.stickerfind.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.content.Intent
import android.net.Uri
import android.os.Parcelable
import android.widget.Toast
import app.stickerfind.Handoff
import app.stickerfind.Outbox
import app.stickerfind.R
import app.stickerfind.bubble.BubbleService
import app.stickerfind.data.Repo
import app.stickerfind.data.Sticker
import app.stickerfind.pack.WhatsApp
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.concurrent.Executors

/**
 * Sends stickers from this app's own screens. WhatsApp takes a sticker only from a keyboard or a
 * pack; what another app shares with it arrives as a photo. So the ones chosen here wait while the
 * user opens a chat, where the sticker keyboard offers them as one tap.
 */
object SendTo {
    private val io = Executors.newSingleThreadExecutor()

    /** The most sent in one go; any more belong in a pack. */
    const val MOST = 10

    /** [then] runs once WhatsApp has been asked for, or couldn't be. [pack] is the way without the keyboard. */
    fun chats(activity: Activity, stickers: List<Sticker>, pack: (() -> Unit)? = null, then: () -> Unit = {}) {
        val whatsApp = WhatsApp.open(activity)
        if (whatsApp == null) {
            prepare(activity, stickers, then) { uris -> Intent.createChooser(intent(uris), null) }
            return
        }
        if (!Setup.keyboardOn(activity)) {
            withoutKeyboard(activity, stickers, pack, then)
            return
        }
        val chosen = stickers.take(MOST)
        val helper = BubbleService.canSendDirectly(activity)
        Handoff.park(chosen, offer = helper)
        // Fitting them starts now, so they are ready by the time the chat is open.
        val app = activity.applicationContext
        io.execute { chosen.forEach { Outbox.warm(app, it) } }
        Toast.makeText(activity, if (helper) R.string.send_choose else R.string.send_choose_switch, Toast.LENGTH_LONG).show()
        activity.startActivity(whatsApp)
        then()
    }

    private fun withoutKeyboard(activity: Activity, stickers: List<Sticker>, pack: (() -> Unit)?, then: () -> Unit) {
        val dialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.send_how_title)
            .setMessage(R.string.send_how_body)
            .setPositiveButton(R.string.send_how_keyboard) { _, _ -> Setup.openKeyboardSettings(activity) }
            .setNegativeButton(R.string.send_how_picture) { _, _ ->
                prepare(activity, stickers, then) { uris -> intent(uris).setPackage(WhatsApp.installed(activity).first()) }
            }
        if (pack != null) dialog.setNeutralButton(R.string.send_how_pack) { _, _ -> pack() }
        dialog.show()
    }

    /** Any other app: chat apps that know stickers (Telegram does) show them as such, the rest as a picture. */
    fun otherApps(activity: Activity, stickers: List<Sticker>) =
        prepare(activity, stickers, {}) { uris -> Intent.createChooser(intent(uris), null) }

    private fun prepare(activity: Activity, stickers: List<Sticker>, then: () -> Unit, build: (List<Uri>) -> Intent) {
        if (stickers.isEmpty()) return
        val chosen = stickers.take(MOST)
        Toast.makeText(activity, R.string.send_preparing, Toast.LENGTH_SHORT).show()
        val app = activity.applicationContext
        io.execute {
            val uris = chosen.mapNotNull { s ->
                try {
                    Outbox.forSharing(app, s)
                } catch (e: Exception) {
                    android.util.Log.w("StickerSend", "couldn't get ${s.name} ready", e)
                    null
                }
            }
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                try {
                    check(uris.isNotEmpty())
                    activity.startActivity(build(uris))
                    chosen.forEach { Repo.markUsed(it.id) }
                } catch (e: Exception) {
                    Toast.makeText(activity, R.string.send_failed, Toast.LENGTH_LONG).show()
                }
                then()
            }
        }
    }

    private fun intent(uris: List<Uri>): Intent {
        val type = "image/webp"
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0] as Parcelable)
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Parcelable>(uris))
        }
        // The other app may read exactly these files, and only for this.
        val clip = ClipData(ClipDescription("Stickers", arrayOf(type)), ClipData.Item(uris[0]))
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        intent.clipData = clip
        return intent.setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
