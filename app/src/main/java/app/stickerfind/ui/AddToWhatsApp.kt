package app.stickerfind.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.pack.OwnPacks
import app.stickerfind.pack.Pack
import app.stickerfind.pack.Packs
import app.stickerfind.pack.WhatsApp
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.concurrent.Executors

/**
 * Hands a sticker pack to WhatsApp, which asks the user whether to add it. Once it has been added,
 * the stickers sit in WhatsApp's own sticker tray with their sounds. WhatsApp keeps the pack as it
 * was that day and never looks again by itself (tried on 2.26.49.97, across restarts), so when "My
 * sounds" has changed it has to be handed over again. Made while its activity is being created,
 * since that is when Android wants to know who will receive an answer.
 */
class AddToWhatsApp(private val activity: ComponentActivity) {
    private val io = Executors.newSingleThreadExecutor()
    private var onDone: ((Boolean) -> Unit)? = null
    private var handed: Pack? = null

    /** Where a pack stands: not in WhatsApp, there but older than what is here, or there as it is. */
    enum class State { OUT, BEHIND, IN }

    private val launcher = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val problem = result.data?.getStringExtra("validation_error")
        if (problem != null) {
            // WhatsApp's reason is written for developers; keep it for the log.
            Log.w(TAG, "WhatsApp turned the pack down: $problem")
            say(R.string.pack_refused)
        }
        val pack = handed
        handed = null
        if (result.resultCode == Activity.RESULT_OK && pack != null) Prefs.setPackTaken(activity, pack.id, pack.version)
        finished(result.resultCode == Activity.RESULT_OK)
    }

    /** Adds the pack called [id]; [done] hears whether WhatsApp took it. */
    fun add(id: String, done: (Boolean) -> Unit) {
        val apps = WhatsApp.installed(activity)
        if (apps.isEmpty()) {
            say(R.string.pack_no_whatsapp)
            done(false)
            return
        }
        onDone = done
        io.execute {
            val pack = try {
                if (id == Packs.MINE) Packs.build(activity.applicationContext) else Packs.find(activity, id)
            } catch (e: Throwable) {
                Log.w(TAG, "couldn't put the pack together", e)
                null
            }
            val newer = pack != null && pack.version != Prefs.packTaken(activity, id)
            val waiting = apps.filter { newer || !WhatsApp.has(activity, it, id) }
            activity.runOnUiThread {
                when {
                    activity.isFinishing || activity.isDestroyed -> Unit
                    pack == null -> {
                        say(R.string.pack_failed)
                        finished(false)
                    }
                    waiting.isEmpty() -> finished(true)
                    waiting.size == 1 -> ask(waiting[0], pack)
                    else -> choose(waiting, pack)
                }
            }
        }
    }

    /** Asks WhatsApp where pack [id] stands; the answer arrives on the main thread. */
    fun check(id: String, answer: (State) -> Unit) {
        val ctx = activity.applicationContext
        io.execute {
            val apps = WhatsApp.installed(ctx)
            val state = when {
                apps.isEmpty() || apps.none { WhatsApp.has(ctx, it, id) } -> State.OUT
                OwnPacks.isOwn(id) -> if (OwnPacks.find(ctx, id)?.version == Prefs.packTaken(ctx, id)) State.IN else State.BEHIND
                // The ready-made packs only change with the app itself.
                id != Packs.MINE -> if (apps.all { WhatsApp.has(ctx, it, id) }) State.IN else State.OUT
                else -> {
                    val now = try {
                        Packs.build(ctx).version
                    } catch (e: Throwable) {
                        Log.w(TAG, "couldn't put the pack together", e)
                        null
                    }
                    if (now == null || now == Prefs.packTaken(ctx, id)) State.IN else State.BEHIND
                }
            }
            activity.runOnUiThread { if (!activity.isDestroyed) answer(state) }
        }
    }

    /** Both WhatsApp and WhatsApp Business are here and neither has the pack: which first? */
    private fun choose(apps: List<String>, pack: Pack) {
        val names = apps.map { pkg ->
            val pm = activity.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0))
        }
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.pack_choose)
            .setItems(names.toTypedArray()) { _, i -> ask(apps[i], pack) }
            .setOnCancelListener { finished(false) }
            .show()
    }

    private fun ask(pkg: String, pack: Pack) {
        if (pack.stickers.none { it.sound != null } || WhatsApp.takesSounds(activity, pkg)) {
            launch(pkg, pack)
            return
        }
        // An older WhatsApp would take the pack and silently leave the sounds out.
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.pack_old_title)
            .setMessage(R.string.pack_old_body)
            .setNegativeButton(R.string.pack_old_anyway) { _, _ -> launch(pkg, pack) }
            .setPositiveButton(R.string.pack_old_update) { _, _ ->
                finished(false)
                try {
                    activity.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$pkg")))
                } catch (e: ActivityNotFoundException) {
                    say(R.string.pack_failed)
                }
            }
            .setOnCancelListener { finished(false) }
            .show()
    }

    private fun launch(pkg: String, pack: Pack) {
        handed = pack
        try {
            launcher.launch(WhatsApp.addIntent(activity, pkg, pack))
        } catch (e: ActivityNotFoundException) {
            say(R.string.pack_failed)
            finished(false)
        }
    }

    private fun finished(added: Boolean) {
        val done = onDone
        onDone = null
        done?.invoke(added)
    }

    private fun say(text: Int) = Toast.makeText(activity, text, Toast.LENGTH_LONG).show()

    private companion object {
        const val TAG = "StickerPack"
    }
}
