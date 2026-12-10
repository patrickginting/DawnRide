package com.example.data.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.DawnRideApplication

/**
 * Offline-first synchronization worker for Community entities (Crews, Dawn Calls, RSVPs, Reviews).
 * Runs automatically when network connectivity is restored and marks PENDING local records as SYNCED.
 */
class CommunitySyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DawnRideApplication ?: return Result.failure()
        app.container.communityRepository.syncPendingChanges()
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "dawnride_community_sync"

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<CommunitySyncWorker>()
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(
                    UNIQUE_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request,
                )
        }
    }
}
