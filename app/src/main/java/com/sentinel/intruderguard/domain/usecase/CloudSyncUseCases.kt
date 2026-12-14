package com.sentinel.intruderguard.domain.usecase

import com.sentinel.intruderguard.data.remote.CloudEvidenceClient
import com.sentinel.intruderguard.data.remote.CloudUploadResult
import com.sentinel.intruderguard.domain.model.CloudSyncStatus
import com.sentinel.intruderguard.domain.model.SecurityIncident
import com.sentinel.intruderguard.domain.repository.IncidentRepository
import com.sentinel.intruderguard.domain.repository.SettingsRepository

data class CloudSyncSummary(
    val syncedCount: Int,
    val failedCount: Int,
    val lastMessage: String
)

class SyncIncidentsToSupabaseUseCase(
    private val incidentRepository: IncidentRepository,
    private val settingsRepository: SettingsRepository,
    private val cloudClient: CloudEvidenceClient
) {
    /**
     * Automatically syncs all unsynced incidents only if explicit user consent is enabled.
     */
    suspend fun syncPendingIfConsented(): CloudSyncSummary {
        val settings = settingsRepository.getSettings()
        if (!settings.cloudBackupConsentEnabled) {
            return CloudSyncSummary(0, 0, "Cloud backup disabled (opt-in consent required).")
        }

        val pending = incidentRepository.getIncidentsPendingCloudSync()
        if (pending.isEmpty()) {
            return CloudSyncSummary(0, 0, "All incidents already synced to Supabase.")
        }

        var synced = 0
        var failed = 0
        var lastMsg = ""
        pending.forEach { incident ->
            when (val res = uploadSingleIncident(incident)) {
                is CloudUploadResult.Success -> {
                    synced++
                    lastMsg = res.detail
                }
                is CloudUploadResult.Failure -> {
                    failed++
                    lastMsg = res.reason
                }
            }
        }
        return CloudSyncSummary(synced, failed, lastMsg)
    }

    /**
     * Explicit user-triggered upload for a single incident (e.g., from Incident Details).
     */
    suspend fun uploadIncidentById(incidentId: String): CloudUploadResult {
        val incident = incidentRepository.getIncidentById(incidentId)
            ?: return CloudUploadResult.Failure("Incident $incidentId not found.")
        return uploadSingleIncident(incident)
    }

    private suspend fun uploadSingleIncident(incident: SecurityIncident): CloudUploadResult {
        val decryptedBytes = incident.photoFilePath?.let { path ->
            incidentRepository.readDecryptedEvidenceBytes(path)
        }
        val result = cloudClient.uploadIncident(incident, decryptedBytes)
        when (result) {
            is CloudUploadResult.Success -> {
                incidentRepository.updateCloudSyncResult(
                    id = incident.id,
                    cloudSyncStatus = CloudSyncStatus.SYNCED,
                    cloudStoragePath = result.storageObjectPath,
                    cloudSyncDetail = result.detail
                )
            }
            is CloudUploadResult.Failure -> {
                incidentRepository.updateCloudSyncResult(
                    id = incident.id,
                    cloudSyncStatus = CloudSyncStatus.SYNC_FAILED,
                    cloudStoragePath = incident.cloudStoragePath,
                    cloudSyncDetail = result.reason
                )
            }
        }
        return result
    }
}
