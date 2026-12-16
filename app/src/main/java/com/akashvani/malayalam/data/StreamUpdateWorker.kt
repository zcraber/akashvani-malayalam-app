package com.akashvani.malayalam.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class StreamUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            StationRepository(applicationContext).refreshStreamsFromSource()
            Result.success()
        } catch (_: IOException) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        } catch (_: Exception) {
            Result.failure()
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "akashvani_daily_stream_update"
    }
}
