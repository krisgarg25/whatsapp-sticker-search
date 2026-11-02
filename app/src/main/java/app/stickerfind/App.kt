package app.stickerfind

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.stickerfind.index.IndexWorker
import java.util.concurrent.TimeUnit

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        // Nothing is loaded here. Android starts this process for the helper as the phone boots,
        // when it is busiest; the index is read only once something actually needs it.

        // Picks up stickers that arrive while neither the app nor the keyboard is open. Only while
        // the phone is charging and not in use (overnight, usually), so reading stickers never
        // warms it in a pocket or straight after a restart. Opening the app or the sheet catches
        // up at once anyway.
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "index",
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<IndexWorker>(6, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiresCharging(true)
                        .setRequiresDeviceIdle(true)
                        .setRequiresBatteryNotLow(true)
                        .build(),
                )
                .build(),
        )
    }
}
