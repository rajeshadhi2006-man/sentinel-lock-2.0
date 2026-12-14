package com.sentinel.intruderguard

import com.sentinel.intruderguard.data.security.EvidenceCipher
import com.sentinel.intruderguard.data.security.EvidenceFileStore
import com.sentinel.intruderguard.domain.model.CaptureStatus
import com.sentinel.intruderguard.domain.model.CloudSyncStatus
import com.sentinel.intruderguard.domain.model.IncidentStatus
import com.sentinel.intruderguard.domain.model.SecurityIncident
import com.sentinel.intruderguard.domain.model.SecuritySettings
import com.sentinel.intruderguard.domain.model.UnlockAttemptState
import com.sentinel.intruderguard.domain.repository.IncidentRepository
import com.sentinel.intruderguard.domain.repository.SettingsRepository
import com.sentinel.intruderguard.domain.usecase.FailedUnlockOutcome
import com.sentinel.intruderguard.domain.usecase.HandleFailedUnlockUseCase
import com.sentinel.intruderguard.domain.usecase.HandleSuccessfulUnlockUseCase
import com.sentinel.intruderguard.domain.usecase.PurgeExpiredEvidenceUseCase
import java.io.File
import java.nio.file.Files
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityUseCasesTest {

    private class FakeSettingsRepository(
        initialSettings: SecuritySettings = SecuritySettings()
    ) : SettingsRepository {
        private val settings = MutableStateFlow(initialSettings)
        private val attemptState = MutableStateFlow(UnlockAttemptState())

        override val settingsFlow: Flow<SecuritySettings> = settings
        override val unlockAttemptStateFlow: Flow<UnlockAttemptState> = attemptState

        override suspend fun getSettings(): SecuritySettings = settings.value
        override suspend fun setMonitoringEnabled(enabled: Boolean) {
            settings.value = settings.value.copy(monitoringEnabled = enabled)
        }
        override suspend fun setFailedAttemptThreshold(threshold: Int) {
            settings.value = settings.value.copy(failedAttemptThreshold = threshold.coerceIn(1, 10))
        }
        override suspend fun setNotificationsEnabled(enabled: Boolean) {
            settings.value = settings.value.copy(notificationsEnabled = enabled)
        }
        override suspend fun setNotifyOnCaptureFailure(enabled: Boolean) {
            settings.value = settings.value.copy(notifyOnCaptureFailure = enabled)
        }
        override suspend fun setRetentionDays(days: Int) {
            settings.value = settings.value.copy(retentionDays = days)
        }
        override suspend fun setOnboardingCompleted(completed: Boolean) {
            settings.value = settings.value.copy(onboardingCompleted = completed)
        }
        override suspend fun setCloudBackupConsentEnabled(enabled: Boolean) {
            settings.value = settings.value.copy(cloudBackupConsentEnabled = enabled)
        }
        override suspend fun setLiveSentryEnabled(enabled: Boolean) {
            settings.value = settings.value.copy(liveSentryEnabled = enabled)
        }
        override suspend fun getUnlockAttemptState(): UnlockAttemptState = attemptState.value

        override suspend fun recordFailedAttempt(timestampMillis: Long, systemReportedFailures: Int?): Int {
            val next = attemptState.value.consecutiveFailures + 1
            val aligned = if (systemReportedFailures != null && systemReportedFailures > next) {
                systemReportedFailures
            } else next
            attemptState.value = attemptState.value.copy(
                consecutiveFailures = aligned,
                lastFailedAtEpochMillis = timestampMillis
            )
            return aligned
        }

        override suspend fun resetFailedAttempts(timestampMillis: Long) {
            attemptState.value = attemptState.value.copy(
                consecutiveFailures = 0,
                lastSucceededAtEpochMillis = timestampMillis
            )
        }
    }

    private class FakeIncidentRepository : IncidentRepository {
        val items = MutableStateFlow<List<SecurityIncident>>(emptyList())

        override fun observeAllIncidents(): Flow<List<SecurityIncident>> = items
        override fun observeCapturedIncidents(): Flow<List<SecurityIncident>> =
            items.map { list -> list.filter { it.captureStatus == CaptureStatus.CAPTURED_ENCRYPTED } }
        override fun observeIncidentById(id: String): Flow<SecurityIncident?> =
            items.map { list -> list.firstOrNull { it.id == id } }
        override fun observeTotalCount(): Flow<Int> = items.map { it.size }
        override fun observeLatestIncident(): Flow<SecurityIncident?> = items.map { it.firstOrNull() }

        override suspend fun getPendingNotificationIncidents(): List<SecurityIncident> =
            items.value.filter { it.incidentStatus == IncidentStatus.PENDING_NOTIFICATION }

        override suspend fun getIncidentsPendingCloudSync(): List<SecurityIncident> =
            items.value.filter { it.cloudSyncStatus != CloudSyncStatus.SYNCED }

        override suspend fun getIncidentById(id: String): SecurityIncident? =
            items.value.firstOrNull { it.id == id }

        override suspend fun createIncident(incident: SecurityIncident) {
            items.value = listOf(incident) + items.value
        }

        override suspend fun updateCaptureResult(
            id: String,
            photoFilePath: String?,
            captureStatus: CaptureStatus,
            captureDetail: String,
            isEncrypted: Boolean
        ) {
            items.value = items.value.map {
                if (it.id == id) it.copy(
                    photoFilePath = photoFilePath,
                    captureStatus = captureStatus,
                    captureDetail = captureDetail,
                    isEncrypted = isEncrypted
                ) else it
            }
        }

        override suspend fun updateCloudSyncResult(
            id: String,
            cloudSyncStatus: CloudSyncStatus,
            cloudStoragePath: String?,
            cloudSyncDetail: String?
        ) {
            items.value = items.value.map {
                if (it.id == id) it.copy(
                    cloudSyncStatus = cloudSyncStatus,
                    cloudStoragePath = cloudStoragePath,
                    cloudSyncDetail = cloudSyncDetail
                ) else it
            }
        }

        override suspend fun updateIncidentStatus(id: String, status: IncidentStatus) {
            items.value = items.value.map {
                if (it.id == id) it.copy(incidentStatus = status) else it
            }
        }

        override suspend fun markIncidentsNotified(ids: List<String>) {
            items.value = items.value.map {
                if (it.id in ids) it.copy(incidentStatus = IncidentStatus.NOTIFIED) else it
            }
        }

        override suspend fun deleteIncident(id: String) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun deleteIncidentsOlderThan(cutoffEpochMillis: Long): Int {
            val before = items.value.size
            items.value = items.value.filter { it.occurredAtEpochMillis >= cutoffEpochMillis }
            return before - items.value.size
        }

        override suspend fun deleteAllIncidents() {
            items.value = emptyList()
        }

        override suspend fun readDecryptedEvidenceBytes(photoFilePath: String): ByteArray? = null
    }

    private class JvmAesGcmCipher : EvidenceCipher {
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        private val random = SecureRandom()

        override fun encrypt(plaintext: ByteArray): ByteArray {
            val iv = ByteArray(12).also { random.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            val encrypted = cipher.doFinal(plaintext)
            return byteArrayOf(1, iv.size.toByte()) + iv + encrypted
        }

        override fun decrypt(payload: ByteArray): ByteArray {
            val ivLen = payload[1].toInt() and 0xFF
            val iv = payload.copyOfRange(2, 2 + ivLen)
            val body = payload.copyOfRange(2 + ivLen, payload.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            return cipher.doFinal(body)
        }
    }

    @Test
    fun threeConsecutiveFailuresTriggerIncidentAndUnlockResetsCounter() = runTest {
        val incidentRepo = FakeIncidentRepository()
        val settingsRepo = FakeSettingsRepository(SecuritySettings(failedAttemptThreshold = 3))
        val failUseCase = HandleFailedUnlockUseCase(incidentRepo, settingsRepo)
        val unlockUseCase = HandleSuccessfulUnlockUseCase(incidentRepo, settingsRepo)

        val r1 = failUseCase(1000L, 35)
        val r2 = failUseCase(2000L, 35)
        val r3 = failUseCase(3000L, 35)

        assertTrue(r1 is FailedUnlockOutcome.CountIncremented)
        assertTrue(r2 is FailedUnlockOutcome.CountIncremented)
        assertTrue(r3 is FailedUnlockOutcome.IncidentTriggered)
        assertEquals(1, incidentRepo.items.value.size)

        // Simulate OS blocking background camera capture — owner must STILL be notified on unlock
        val triggeredId = (r3 as FailedUnlockOutcome.IncidentTriggered).incident.id
        incidentRepo.updateCaptureResult(
            id = triggeredId,
            photoFilePath = null,
            captureStatus = CaptureStatus.BLOCKED_BY_BACKGROUND_POLICY,
            captureDetail = "Blocked by Android 15 background restriction",
            isEncrypted = false
        )

        val pending = unlockUseCase(4000L)
        assertEquals(1, pending.size)
        assertEquals(CaptureStatus.BLOCKED_BY_BACKGROUND_POLICY, pending.first().captureStatus)
        assertEquals(0, settingsRepo.getUnlockAttemptState().consecutiveFailures)
    }

    @Test
    fun monitoringDisabledIgnoresFailedAttempts() = runTest {
        val incidentRepo = FakeIncidentRepository()
        val settingsRepo = FakeSettingsRepository(SecuritySettings(monitoringEnabled = false))
        val failUseCase = HandleFailedUnlockUseCase(incidentRepo, settingsRepo)

        val outcome = failUseCase(1000L, 35)
        assertTrue(outcome is FailedUnlockOutcome.MonitoringDisabled)
        assertEquals(0, incidentRepo.items.value.size)
        assertEquals(0, settingsRepo.getUnlockAttemptState().consecutiveFailures)
    }

    @Test
    fun retentionPurgeDeletesOnlyExpiredIncidents() = runTest {
        val incidentRepo = FakeIncidentRepository()
        val settingsRepo = FakeSettingsRepository(SecuritySettings(retentionDays = 7))
        val purgeUseCase = PurgeExpiredEvidenceUseCase(incidentRepo, settingsRepo)

        val now = 20L * 86_400_000L
        val oldTs = now - 10L * 86_400_000L
        val freshTs = now - 2L * 86_400_000L

        incidentRepo.createIncident(
            SecurityIncident("OLD-1", oldTs, 3, null, CaptureStatus.PERMISSION_DENIED, "old", IncidentStatus.NOTIFIED, false, "WATCH", 35)
        )
        incidentRepo.createIncident(
            SecurityIncident("NEW-1", freshTs, 3, null, CaptureStatus.CAPTURED_ENCRYPTED, "fresh", IncidentStatus.NOTIFIED, true, "WATCH", 35)
        )

        val purgedCount = purgeUseCase(now)
        assertEquals(1, purgedCount)
        assertNull(incidentRepo.getIncidentById("OLD-1"))
        assertNotNull(incidentRepo.getIncidentById("NEW-1"))
    }

    @Test
    fun evidenceFileStoreEncryptsAndDecryptsAndBlocksTraversal() = runTest {
        val tempDir = Files.createTempDirectory("sentinel_evidence_test").toFile()
        try {
            val store = EvidenceFileStore(tempDir, JvmAesGcmCipher())
            val rawJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 4, 0xFF.toByte(), 0xD9.toByte())

            val savedPath = store.saveEncryptedPhoto("INC-TEST01", rawJpeg)
            val diskBytes = File(savedPath).readBytes()
            assertTrue(diskBytes.size > rawJpeg.size)

            val decrypted = store.readDecryptedPhoto(savedPath)
            assertNotNull(decrypted)
            assertArrayEquals(rawJpeg, decrypted)

            // Reject paths outside evidence directory
            val outsideFile = File(tempDir.parentFile, "outside.txt").apply { writeText("secret") }
            assertNull(store.readDecryptedPhoto(outsideFile.absolutePath))
            outsideFile.delete()
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
