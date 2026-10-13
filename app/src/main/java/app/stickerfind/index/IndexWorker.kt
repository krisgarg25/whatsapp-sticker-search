package app.stickerfind.index

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class IndexWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        Indexer.runOnce(applicationContext)
        return Result.success()
    }
}
