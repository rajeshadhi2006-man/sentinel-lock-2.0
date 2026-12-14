package com.sentinel.intruderguard

import com.sentinel.intruderguard.data.remote.CloudEvidenceClient
import com.sentinel.intruderguard.data.remote.CloudUploadResult
import com.sentinel.intruderguard.data.remote.HttpResponseData
import com.sentinel.intruderguard.data.remote.SupabaseClient
import com.sentinel.intruderguard.data.remote.SupabaseConnectionReport
import com.sentinel.intruderguard.data.remote.SupabaseHttpTransport
import com.sentinel.intruderguard.domain.model.CaptureStatus
import com.sentinel.intruderguard.domain.model.CloudSyncStatus
import com.sentinel.intruderguard.domain.model.IncidentStatus
import com.sentinel.intruderguard.domain.model.SecurityIncident
import com.sentinel.intruderguard.domain.model.SecuritySettings
import com.sentinel.intruderguard.domain.model.UnlockAttemptState
import com.sentinel.intruderguard.domain.repository.IncidentRepository
import com.sentinel.intruderguard.domain.repository.SettingsRepository
import com.sentinel.intruderguard.domain.usecase.SyncIncidentsToSupabaseUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseSyncTest {

    private class RecordingTransport(
        private val responder: (method: String, url: String) -> HttpResponseData
    ) : SupabaseHttpTransport {
        data class RecordedCall(
            val method: String,
            val url: String,
            val headers: Map<String, String>,
            val bodyBytes: ByteArray?
        )

        val calls = mutableListOf<RecordedCall>()

        override fun request(
            method: String,
            url: String,
            headers: Map<String, String>,
            bodyBytes: ByteArray?
        ): HttpResponseData {
            calls += RecordedCall(method, url, headers, bodyBytes)
            return responder(method, url)
        }
    }

    private class StubIncidentRepo(
        initial: List<SecurityIncident>,
        private val photoBytes: ByteArray? = null
    ) : IncidentRepository {
        val store = MutableStateFlow(initial)

        override fun observeAllIncidents(): Flow<List<SecurityIncident>> = store
        override fun observeCapturedIncidents(): Flow<List<SecurityIncident>> = store
        override fun observeIncidentById(id: String): Flow<SecurityIncident?> =
            store.map { list -> list.firstOrNull { it.id == id } }
        override fun observeTotalCount(): Flow<Int> = store.map { it.size }
        override fun observeLatestIncident(): Flow<SecurityIncident?> = store.map { it.firstOrNull() }
        override suspend fun getPendingNotificationIncidents(): List<SecurityIncident> = emptyList()
        override suspend fun getIncidentsPendingCloudSync(): List<SecurityIncident> =
            store.value.filter { it.cloudSyncStatus != CloudSyncStatus.SYNCED }
        override suspend fun getIncidentById(id: String): SecurityIncident? =
            store.value.firstOrNull { it.id == id }
        override suspend fun createIncident(incident: SecurityIncident) {
            store.value = store.value + incident
        }
        override suspend fun updateCaptureResult(id: String, photoFilePath: String?, captureStatus: CaptureStatus, captureDetail: String, isEncrypted: Boolean) {}
        override suspend fun updateCloudSyncResult(
            id: String,
            cloudSyncStatus: CloudSyncStatus,
            cloudStoragePath: String?,
            cloudSyncDetail: String?
        ) {
            store.value = store.value.map {
                if (it.id == id) it.copy(
                    cloudSyncStatus = cloudSyncStatus,
                    cloudStoragePath = cloudStoragePath,
                    cloudSyncDetail = cloudSyncDetail
                ) else it
            }
        }
        override suspend fun updateIncidentStatus(id: String, status: IncidentStatus) {}
        override suspend fun markIncidentsNotified(ids: List<String>) {}
        override suspend fun deleteIncident(id: String) {}
        override suspend fun deleteIncidentsOlderThan(cutoffEpochMillis: Long): Int = 0
        override suspend fun deleteAllIncidents() {}
        override suspend fun readDecryptedEvidenceBytes(photoFilePath: String): ByteArray? = photoBytes
    }

    private class StubSettingsRepo(private var current: SecuritySettings) : SettingsRepository {
        override val settingsFlow: Flow<SecuritySettings> = MutableStateFlow(current)
        override val unlockAttemptStateFlow: Flow<UnlockAttemptState> = MutableStateFlow(UnlockAttemptState())
        override suspend fun getSettings(): SecuritySettings = current
        override suspend fun setMonitoringEnabled(enabled: Boolean) {}
        override suspend fun setFailedAttemptThreshold(threshold: Int) {}
        override suspend fun setNotificationsEnabled(enabled: Boolean) {}
        override suspend fun setNotifyOnCaptureFailure(enabled: Boolean) {}
        override suspend fun setRetentionDays(days: Int) {}
        override suspend fun setOnboardingCompleted(completed: Boolean) {}
        override suspend fun setCloudBackupConsentEnabled(enabled: Boolean) {
            current = current.copy(cloudBackupConsentEnabled = enabled)
        }
        override suspend fun setLiveSentryEnabled(enabled: Boolean) {
            current = current.copy(liveSentryEnabled = enabled)
        }
        override suspend fun getUnlockAttemptState(): UnlockAttemptState = UnlockAttemptState()
        override suspend fun recordFailedAttempt(timestampMillis: Long, systemReportedFailures: Int?): Int = 0
        override suspend fun resetFailedAttempts(timestampMillis: Long) {}
    }

    @Test
    fun supabaseClientUploadsPhotoAndMetadataUsingPublishableApikeyOnly() = runTest {
        val transport = RecordingTransport { _, _ -> HttpResponseData(200, "{}") }
        val client = SupabaseClient(
            baseUrl = "https://example.supabase.co",
            publishableKey = "sb_publishable_test_key",
            bucketName = "intruder-evidence",
            tableName = "security_incidents",
            transport = transport
        )
        val incident = SecurityIncident(
            id = "INC-AA11BB22",
            occurredAtEpochMillis = 123456789L,
            failedAttemptCount = 3,
            photoFilePath = "/private/evidence/INC-AA11BB22.enc",
            captureStatus = CaptureStatus.CAPTURED_ENCRYPTED,
            captureDetail = "ok",
            incidentStatus = IncidentStatus.NOTIFIED,
            isEncrypted = true,
            triggerSource = "DEVICE_ADMIN_WATCH_LOGIN",
            androidApiLevel = 35
        )

        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 0xFF.toByte(), 0xD9.toByte())
        val result = client.uploadIncident(incident, jpeg)

        assertTrue(result is CloudUploadResult.Success)
        assertEquals("intruder-evidence/incidents/INC-AA11BB22.jpg", (result as CloudUploadResult.Success).storageObjectPath)
        assertEquals(2, transport.calls.size)

        val storageCall = transport.calls[0]
        assertEquals("https://example.supabase.co/storage/v1/object/intruder-evidence/incidents/INC-AA11BB22.jpg", storageCall.url)
        assertEquals("sb_publishable_test_key", storageCall.headers["apikey"])
        assertNull(storageCall.headers["Authorization"])
        assertEquals("image/jpeg", storageCall.headers["Content-Type"])

        val restCall = transport.calls[1]
        assertEquals("https://example.supabase.co/rest/v1/security_incidents?on_conflict=id", restCall.url)
        assertEquals("sb_publishable_test_key", restCall.headers["apikey"])
        assertNull(restCall.headers["Authorization"])
    }

    @Test
    fun syncUseCaseBlocksAutoUploadWhenConsentIsFalseAndSyncsWhenTrue() = runTest {
        val incident = SecurityIncident(
            id = "INC-CONSENT1",
            occurredAtEpochMillis = 1000L,
            failedAttemptCount = 3,
            photoFilePath = "/data/INC-CONSENT1.enc",
            captureStatus = CaptureStatus.CAPTURED_ENCRYPTED,
            captureDetail = "ok",
            incidentStatus = IncidentStatus.NOTIFIED,
            isEncrypted = true,
            triggerSource = "WATCH",
            androidApiLevel = 35
        )
        val repo = StubIncidentRepo(listOf(incident), byteArrayOf(1, 2, 3))
        val settings = StubSettingsRepo(SecuritySettings(cloudBackupConsentEnabled = false))

        var uploadCalls = 0
        val fakeClient = object : CloudEvidenceClient {
            override suspend fun uploadIncident(incident: SecurityIncident, decryptedJpegBytes: ByteArray?): CloudUploadResult {
                uploadCalls++
                return CloudUploadResult.Success("intruder-evidence/incidents/${incident.id}.jpg", "ok")
            }

            override suspend fun testConnection(): SupabaseConnectionReport =
                SupabaseConnectionReport(true, true, true, "ok")
        }

        val useCase = SyncIncidentsToSupabaseUseCase(repo, settings, fakeClient)

        val deniedSummary = useCase.syncPendingIfConsented()
        assertEquals(0, uploadCalls)
        assertEquals(0, deniedSummary.syncedCount)
        assertEquals(CloudSyncStatus.LOCAL_ONLY, repo.getIncidentById(incident.id)?.cloudSyncStatus)

        settings.setCloudBackupConsentEnabled(true)
        val allowedSummary = useCase.syncPendingIfConsented()
        assertEquals(1, uploadCalls)
        assertEquals(1, allowedSummary.syncedCount)
        assertEquals(CloudSyncStatus.SYNCED, repo.getIncidentById(incident.id)?.cloudSyncStatus)
        assertFalse(repo.getIncidentById(incident.id)?.cloudStoragePath.isNullOrBlank())
    }
}
