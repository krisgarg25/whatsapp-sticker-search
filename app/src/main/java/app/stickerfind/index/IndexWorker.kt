package app.stickerfind.index

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class IndexWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        // Stops between stickers as soon as the phone is unplugged or picked up; the rest waits for next time.
        Indexer.runOnce(applicationContext) { isStopped }
        return Result.success()
    }
}
