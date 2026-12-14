package com.sentinel.intruderguard.data.repository

import com.sentinel.intruderguard.data.local.db.IncidentDao
import com.sentinel.intruderguard.data.local.db.IncidentEntity
import com.sentinel.intruderguard.data.local.prefs.SecurityPreferencesStore
import com.sentinel.intruderguard.data.security.EvidenceFileStore
import com.sentinel.intruderguard.domain.model.CaptureStatus
import com.sentinel.intruderguard.domain.model.CloudSyncStatus
import com.sentinel.intruderguard.domain.model.IncidentStatus
import com.sentinel.intruderguard.domain.model.SecurityIncident
import com.sentinel.intruderguard.domain.model.SecuritySettings
import com.sentinel.intruderguard.domain.model.UnlockAttemptState
import com.sentinel.intruderguard.domain.repository.IncidentRepository
import com.sentinel.intruderguard.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class IncidentRepositoryImpl(
    private val dao: IncidentDao,
    private val evidenceFileStore: EvidenceFileStore
) : IncidentRepository {

    override fun observeAllIncidents(): Flow<List<SecurityIncident>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeCapturedIncidents(): Flow<List<SecurityIncident>> =
        dao.observeCaptured().map { list -> list.map { it.toDomain() } }

    override fun observeIncidentById(id: String): Flow<SecurityIncident?> =
        dao.observeById(id).map { it?.toDomain() }

    override fun observeTotalCount(): Flow<Int> = dao.observeTotalCount()

    override fun observeLatestIncident(): Flow<SecurityIncident?> =
        dao.observeLatest().map { it?.toDomain() }

    override suspend fun getPendingNotificationIncidents(): List<SecurityIncident> =
        dao.getPendingNotificationIncidents().map { it.toDomain() }

    override suspend fun getIncidentsPendingCloudSync(): List<SecurityIncident> =
        dao.getPendingCloudSyncIncidents().map { it.toDomain() }

    override suspend fun getIncidentById(id: String): SecurityIncident? =
        dao.getById(id)?.toDomain()

    override suspend fun createIncident(incident: SecurityIncident) {
        dao.insert(IncidentEntity.fromDomain(incident))
    }

    override suspend fun updateCaptureResult(
        id: String,
        photoFilePath: String?,
        captureStatus: CaptureStatus,
        captureDetail: String,
        isEncrypted: Boolean
    ) {
        dao.updateCaptureResult(id, photoFilePath, captureStatus, captureDetail, isEncrypted)
    }

    override suspend fun updateCloudSyncResult(
        id: String,
        cloudSyncStatus: CloudSyncStatus,
        cloudStoragePath: String?,
        cloudSyncDetail: String?
    ) {
        dao.updateCloudSyncResult(id, cloudSyncStatus, cloudStoragePath, cloudSyncDetail)
    }

    override suspend fun updateIncidentStatus(id: String, status: IncidentStatus) {
        dao.updateIncidentStatus(id, status)
    }

    override suspend fun markIncidentsNotified(ids: List<String>) {
        if (ids.isNotEmpty()) {
            dao.markNotified(ids)
        }
    }

    override suspend fun deleteIncident(id: String) {
        val existing = dao.getById(id)
        if (existing != null) {
            evidenceFileStore.deleteEvidenceFile(existing.photoFilePath)
            dao.deleteById(id)
        }
    }

    override suspend fun deleteIncidentsOlderThan(cutoffEpochMillis: Long): Int {
        val expired = dao.getOlderThan(cutoffEpochMillis)
        expired.forEach { entity ->
            evidenceFileStore.deleteEvidenceFile(entity.photoFilePath)
        }
        return dao.deleteOlderThan(cutoffEpochMillis)
    }

    override suspend fun deleteAllIncidents() {
        evidenceFileStore.clearAllEvidence()
        dao.deleteAll()
    }

    override suspend fun readDecryptedEvidenceBytes(photoFilePath: String): ByteArray? =
        evidenceFileStore.readDecryptedPhoto(photoFilePath)
}

class SettingsRepositoryImpl(
    private val preferencesStore: SecurityPreferencesStore
) : SettingsRepository {
    override val settingsFlow: Flow<SecuritySettings> = preferencesStore.settingsFlow
    override val unlockAttemptStateFlow: Flow<UnlockAttemptState> = preferencesStore.unlockAttemptStateFlow

    override suspend fun getSettings(): SecuritySettings = preferencesStore.getSettings()
    override suspend fun setMonitoringEnabled(enabled: Boolean) = preferencesStore.setMonitoringEnabled(enabled)
    override suspend fun setFailedAttemptThreshold(threshold: Int) = preferencesStore.setFailedAttemptThreshold(threshold)
    override suspend fun setNotificationsEnabled(enabled: Boolean) = preferencesStore.setNotificationsEnabled(enabled)
    override suspend fun setNotifyOnCaptureFailure(enabled: Boolean) = preferencesStore.setNotifyOnCaptureFailure(enabled)
    override suspend fun setRetentionDays(days: Int) = preferencesStore.setRetentionDays(days)
    override suspend fun setOnboardingCompleted(completed: Boolean) = preferencesStore.setOnboardingCompleted(completed)
    override suspend fun setCloudBackupConsentEnabled(enabled: Boolean) =
        preferencesStore.setCloudBackupConsentEnabled(enabled)
    override suspend fun setLiveSentryEnabled(enabled: Boolean) =
        preferencesStore.setLiveSentryEnabled(enabled)
    override suspend fun getUnlockAttemptState(): UnlockAttemptState = preferencesStore.getUnlockAttemptState()

    override suspend fun recordFailedAttempt(timestampMillis: Long, systemReportedFailures: Int?): Int =
        preferencesStore.recordFailedAttempt(timestampMillis, systemReportedFailures)

    override suspend fun resetFailedAttempts(timestampMillis: Long) =
        preferencesStore.resetFailedAttempts(timestampMillis)
}
