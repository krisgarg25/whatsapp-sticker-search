package app.stickerfind.update

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import app.stickerfind.Prefs
import app.stickerfind.R
import app.stickerfind.ui.Languages
import app.stickerfind.ui.MainActivity
import com.google.android.gms.tasks.Tasks
import com.google.android.play.core.install.model.UpdateAvailability
import java.util.concurrent.TimeUnit

/**
 * One notification per new version, for people who said they want it, and never any other. Once a day
 * the phone's Play Store is asked whether there is a newer version: nothing is sent from here, and
 * nobody can push a message through it.
 */
object Notices {
    private const val CHANNEL = "updates"
    private const val WORK = "updates"
    private const val ID = 1

    fun allowed(ctx: Context) = NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    /** Android 13 and up asks the user first; [ask]'s answer goes to [answered]. */
    fun turnOn(ctx: Context, ask: ActivityResultLauncher<String>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            answered(ctx, true)
        }
    }

    fun answered(ctx: Context, yes: Boolean) {
        // A "no" to Android's question still leaves the wish: the switch in Settings then says what is in the way.
        Prefs.setTellUpdates(ctx, true)
        Prefs.setHearAsked(ctx)
        if (!yes || !allowed(ctx)) return
        schedule(ctx)
        Toast.makeText(ctx, R.string.hear_on, Toast.LENGTH_LONG).show()
    }

    fun turnOff(ctx: Context) {
        Prefs.setTellUpdates(ctx, false)
        WorkManager.getInstance(ctx).cancelUniqueWork(WORK)
        NotificationManagerCompat.from(ctx).cancel(ID)
    }

    fun openSettings(ctx: Context) {
        schedule(ctx)
        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
    }

    fun schedule(ctx: Context) {
        if (!Prefs.tellUpdates(ctx)) return
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build(),
        )
    }

    @SuppressLint("MissingPermission")
    fun show(app: Context) {
        if (!allowed(app)) return
        val ctx = Languages.speaking(app)
        val manager = NotificationManagerCompat.from(ctx)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, ctx.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(ctx, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN, MainActivity.OPEN_UPDATE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        manager.notify(
            ID,
            NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_sticker)
                .setColor(ctx.getColor(R.color.brand))
                .setContentTitle(ctx.getString(R.string.update_notice_title))
                .setContentText(ctx.getString(R.string.update_notice_body))
                .setContentIntent(PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                .setAutoCancel(true)
                .build(),
        )
    }

    /** The user has seen for themselves that there is a new version. */
    fun clear(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(ID)
}

class UpdateWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        val app = applicationContext
        if (!Prefs.tellUpdates(app)) return Result.success()
        try {
            val info = Tasks.await(Updates.manager(app).appUpdateInfo, 60, TimeUnit.SECONDS)
            val newer = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
            Log.i("Updates", "daily look: newer=$newer")
            // Said once for each version, however long it is left.
            if (newer && info.availableVersionCode() > Prefs.toldVersion(app)) {
                Prefs.setToldVersion(app, info.availableVersionCode())
                Notices.show(app)
            }
        } catch (e: Exception) {
            // No Play Store, or no answer from it today. Tomorrow will do.
            Log.i("Updates", "daily look: no answer (${e.message})")
        }
        return Result.success()
    }
}
