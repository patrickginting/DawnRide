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
import com.example.data.local.entity.BackupStatus

/**
 * Background cloud backup worker for Pro riders (Blueprint Section 4 & 6.2).
 * Cloud endpoint integration is pending owner decision (Q11); pending rides
 * are explicitly marked FAILED when no cloud endpoint is configured so riders
 * see accurate backup state and can retry once configured.
 */
class RideBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DawnRideApplication ?: return Result.failure()
        val rideRepository = app.container.rideRepository
        val pendingRides = rideRepository.getRidesNeedingBackup()
        if (pendingRides.isEmpty()) {
            return Result.success()
        }

        // Cloud backup backend is [OPEN] (Blueprint Q11). Mark pending rides as FAILED
        // rather than fabricating a successful cloud upload (antislop R-36 / R-38).
        for (ride in pendingRides) {
            rideRepository.updateBackupStatus(ride.id, BackupStatus.FAILED)
        }
        return Result.failure()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "dawnride_pro_cloud_backup"

        fun enqueue(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<RideBackupWorker>()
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
