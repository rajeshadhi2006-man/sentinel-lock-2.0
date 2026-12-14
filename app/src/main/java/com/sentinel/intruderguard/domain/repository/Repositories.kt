package com.sentinel.intruderguard.domain.repository

import com.sentinel.intruderguard.domain.model.CaptureStatus
import com.sentinel.intruderguard.domain.model.CloudSyncStatus
import com.sentinel.intruderguard.domain.model.IncidentStatus
import com.sentinel.intruderguard.domain.model.SecurityIncident
import com.sentinel.intruderguard.domain.model.SecuritySettings
import com.sentinel.intruderguard.domain.model.UnlockAttemptState
import kotlinx.coroutines.flow.Flow

interface IncidentRepository {
    fun observeAllIncidents(): Flow<List<SecurityIncident>>
    fun observeCapturedIncidents(): Flow<List<SecurityIncident>>
    fun observeIncidentById(id: String): Flow<SecurityIncident?>
    fun observeTotalCount(): Flow<Int>
    fun observeLatestIncident(): Flow<SecurityIncident?>

    suspend fun getPendingNotificationIncidents(): List<SecurityIncident>
    suspend fun getIncidentsPendingCloudSync(): List<SecurityIncident>
    suspend fun getIncidentById(id: String): SecurityIncident?
    suspend fun createIncident(incident: SecurityIncident)
    suspend fun updateCaptureResult(
        id: String,
        photoFilePath: String?,
        captureStatus: CaptureStatus,
        captureDetail: String,
        isEncrypted: Boolean
    )
    suspend fun updateCloudSyncResult(
        id: String,
        cloudSyncStatus: CloudSyncStatus,
        cloudStoragePath: String?,
        cloudSyncDetail: String?
    )
    suspend fun updateIncidentStatus(id: String, status: IncidentStatus)
    suspend fun markIncidentsNotified(ids: List<String>)
    suspend fun deleteIncident(id: String)
    suspend fun deleteIncidentsOlderThan(cutoffEpochMillis: Long): Int
    suspend fun deleteAllIncidents()
    suspend fun readDecryptedEvidenceBytes(photoFilePath: String): ByteArray?
}

interface SettingsRepository {
    val settingsFlow: Flow<SecuritySettings>
    val unlockAttemptStateFlow: Flow<UnlockAttemptState>

    suspend fun getSettings(): SecuritySettings
    suspend fun setMonitoringEnabled(enabled: Boolean)
    suspend fun setFailedAttemptThreshold(threshold: Int)
    suspend fun setNotificationsEnabled(enabled: Boolean)
    suspend fun setNotifyOnCaptureFailure(enabled: Boolean)
    suspend fun setRetentionDays(days: Int)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setCloudBackupConsentEnabled(enabled: Boolean)
    suspend fun setLiveSentryEnabled(enabled: Boolean)

    suspend fun getUnlockAttemptState(): UnlockAttemptState
    suspend fun recordFailedAttempt(timestampMillis: Long, systemReportedFailures: Int? = null): Int
    suspend fun resetFailedAttempts(timestampMillis: Long)
}
