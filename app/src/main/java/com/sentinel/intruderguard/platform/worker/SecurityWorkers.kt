package com.sentinel.intruderguard.platform.worker

import android.app.KeyguardManager
import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sentinel.intruderguard.SentinelApplication
import java.util.concurrent.TimeUnit

/**
 * Checks whether the device is currently unlocked (e.g., after biometric unlock or reboot)
 * and delivers pending incident notifications if the owner has unlocked the device.
 */
class DeferredIncidentNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SentinelApplication ?: return Result.success()
        val keyguard = applicationContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isLocked = keyguard?.isKeyguardLocked == true
        if (isLocked) {
            return Result.retry()
        }

        val pending = app.container.handleSuccessfulUnlockUseCase(System.currentTimeMillis())
        if (pending.isNotEmpty()) {
            app.container.securityNotificationManager.notifyOwnerOfPendingIncidents(pending)
            app.container.incidentRepository.markIncidentsNotified(pending.map { it.id })
        }
        return Result.success()
    }
}

class EvidenceRetentionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SentinelApplication ?: return Result.success()
        app.container.purgeExpiredEvidenceUseCase()
        return Result.success()
    }
}

class SupabaseSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SentinelApplication ?: return Result.success()
        val summary = app.container.syncIncidentsToSupabaseUseCase.syncPendingIfConsented()
        return if (summary.failedCount > 0 && runAttemptCount < 3) {
            Result.retry()
        } else {
            Result.success()
        }
    }
}

class SecurityWorkScheduler(private val context: Context) {

    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    fun scheduleDeferredUnlockCheck() {
        val request = OneTimeWorkRequestBuilder<DeferredIncidentNotificationWorker>()
            .setInitialDelay(15, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(
            DEFERRED_UNLOCK_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun schedulePeriodicRetentionCleanup() {
        val request = PeriodicWorkRequestBuilder<EvidenceRetentionWorker>(
            1,
            TimeUnit.DAYS
        ).build()
        workManager.enqueueUniquePeriodicWork(
            RETENTION_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun scheduleSupabaseSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<SupabaseSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(
            SUPABASE_SYNC_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    companion object {
        private const val DEFERRED_UNLOCK_WORK_NAME = "sentinel_deferred_unlock_check"
        private const val RETENTION_WORK_NAME = "sentinel_evidence_retention"
        private const val SUPABASE_SYNC_WORK_NAME = "sentinel_supabase_sync"
    }
}
