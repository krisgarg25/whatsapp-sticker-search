package app.stickerfind.update

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import app.stickerfind.R
import app.stickerfind.ui.Links
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Whether Google Play has a newer version, and getting it without leaving the app. The Play Store on
 * the phone is what looks and downloads; this app only asks it, and opens no connection of its own.
 * A copy that didn't come from Google Play gets no answer, and is sent to the store's page instead.
 */
object Updates {
    enum class State { UNKNOWN, CHECKING, LATEST, NEW, LOADING, READY, NO_ANSWER }

    private const val TAG = "Updates"

    /** Opening the app over and over doesn't ask the Play Store each time. */
    private const val MIN_GAP_MS = 60 * 60_000L

    /** Unless one is being downloaded: then it may have finished while the app was out of sight. */
    private const val LOADING_GAP_MS = 20_000L

    @Volatile
    var state = State.UNKNOWN
        private set(value) {
            if (field == value) return
            field = value
            listeners.forEach { it() }
        }

    /** The newer version's code, once [state] says there is one. */
    var version = 0
        private set

    private val listeners = CopyOnWriteArraySet<() -> Unit>()
    private var manager: AppUpdateManager? = null
    private var asked = -MIN_GAP_MS

    /** Swapped for a pretend one when trying this out in a debug build. */
    internal var source: (Context) -> AppUpdateManager = AppUpdateManagerFactory::create
        set(value) {
            field = value
            manager = null
            asked = -MIN_GAP_MS
            state = State.UNKNOWN
        }

    private val progress = InstallStateUpdatedListener {
        when (it.installStatus()) {
            InstallStatus.PENDING, InstallStatus.DOWNLOADING -> state = State.LOADING
            InstallStatus.DOWNLOADED -> state = State.READY
            InstallStatus.FAILED, InstallStatus.CANCELED -> state = State.NEW
            else -> Unit
        }
    }

    fun addListener(l: () -> Unit) {
        listeners.add(l)
    }

    fun removeListener(l: () -> Unit) {
        listeners.remove(l)
    }

    internal fun manager(ctx: Context): AppUpdateManager =
        manager ?: source(ctx.applicationContext).also {
            manager = it
            it.registerListener(progress)
        }

    /** Finds out where things stand. [asked] by the user: look now, however recently that was done. */
    fun check(ctx: Context, asked: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (state == State.CHECKING || !asked && now - this.asked < (if (state == State.LOADING) LOADING_GAP_MS else MIN_GAP_MS)) return
        this.asked = now
        if (state == State.UNKNOWN || asked && state != State.LOADING) state = State.CHECKING
        try {
            manager(ctx).appUpdateInfo
                .addOnSuccessListener { note(it) }
                .addOnFailureListener {
                    Log.i(TAG, "no answer from the Play Store: ${it.message}")
                    state = State.NO_ANSWER
                }
        } catch (e: Exception) {
            Log.w(TAG, "couldn't ask the Play Store", e)
            state = State.NO_ANSWER
        }
    }

    private fun note(info: AppUpdateInfo) {
        version = info.availableVersionCode()
        state = when {
            info.installStatus() == InstallStatus.DOWNLOADED -> State.READY
            info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE -> State.NEW
            info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> State.LOADING
            info.updateAvailability() == UpdateAvailability.UPDATE_NOT_AVAILABLE -> State.LATEST
            else -> State.NO_ANSWER
        }
    }

    /**
     * Has the Play Store ask "update?" in a small sheet of its own, and then download while the app
     * stays in use. [flow]'s result goes to [answered].
     */
    fun start(activity: Activity, flow: ActivityResultLauncher<IntentSenderRequest>) {
        // What the Play Store said earlier can be used only once, so it is asked afresh.
        manager(activity).appUpdateInfo
            .addOnSuccessListener { info ->
                if (activity.isFinishing || activity.isDestroyed) return@addOnSuccessListener
                note(info)
                if (state != State.NEW) return@addOnSuccessListener
                val here = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) && try {
                    manager(activity).startUpdateFlowForResult(info, flow, AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build())
                } catch (e: Exception) {
                    Log.w(TAG, "couldn't start the update", e)
                    false
                }
                if (!here) Links.store(activity)
            }
            .addOnFailureListener { Links.store(activity) }
    }

    fun answered(result: Int) {
        if (result == Activity.RESULT_OK) state = State.LOADING
    }

    /** Puts the downloaded version in place; the app closes and opens again. */
    fun restart(ctx: Context) {
        manager(ctx).completeUpdate().addOnFailureListener {
            Log.w(TAG, "couldn't put the update in place", it)
            Toast.makeText(ctx, R.string.update_failed, Toast.LENGTH_LONG).show()
            Links.store(ctx)
        }
    }
}
