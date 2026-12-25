package app.stickerfind.index

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters

class IndexWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        // Stops between stickers as soon as the phone is unplugged or picked up; the rest waits for next time.
        Indexer.runOnce(applicationContext) { isStopped }
        return again(applicationContext)
    }
}

/**
 * A read stops early when the phone gets warm or its battery low. "Done" would be the end of it, so
 * while there are stickers left, ask to be started again: Android waits a little longer each time.
 */
private fun Worker.again(ctx: Context): ListenableWorker.Result {
    val left = Indexer.left(ctx)
    Log.i("Indexer", "background read ends, $left left, stopped=$isStopped")
    return if (left > 0 && runAttemptCount < MOST_TRIES) ListenableWorker.Result.retry() else ListenableWorker.Result.success()
}

/** A folder that can no longer be read never gets done: don't try for ever. */
private const val MOST_TRIES = 12

/** Sees a long read through after the user has left the app; without a job, Android freezes the app within seconds. */
class CarryOnWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        Indexer.carryOn(applicationContext) { isStopped }
        return again(applicationContext)
    }

    companion object {
        private const val NAME = "carry-on"

        /**
         * Call as the app leaves the screen. Does nothing unless a scan is under way; that may still
         * be listing the folder, with all the reading yet to come.
         */
        fun ask(ctx: Context) {
            if (!Indexer.working) return
            WorkManager.getInstance(ctx).enqueueUniqueWork(
                NAME,
                // One left waiting from an earlier time would wait on; this one starts now.
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<CarryOnWorker>().apply {
                    // The user has just set this going, so it goes ahead of ordinary background work, which
                    // some phones hold back for as long as other apps are in use. Before Android 12 that
                    // would take a notification; there an ordinary job does. The reader itself stops at a low battery.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    } else {
                        setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                    }
                }.build(),
            )
        }
    }
}
