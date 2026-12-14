package com.sentinel.intruderguard.domain.usecase

import com.sentinel.intruderguard.domain.model.CaptureStatus
import com.sentinel.intruderguard.domain.model.IncidentStatus
import com.sentinel.intruderguard.domain.model.SecurityIncident
import com.sentinel.intruderguard.domain.repository.IncidentRepository
import com.sentinel.intruderguard.domain.repository.SettingsRepository
import java.util.UUID

sealed class FailedUnlockOutcome {
    data object MonitoringDisabled : FailedUnlockOutcome()
    data class CountIncremented(val currentCount: Int, val threshold: Int) : FailedUnlockOutcome()
    data class IncidentTriggered(val incident: SecurityIncident) : FailedUnlockOutcome()
}

class HandleFailedUnlockUseCase(
    private val incidentRepository: IncidentRepository,
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(
        timestampMillis: Long,
        apiLevel: Int,
        systemReportedFailures: Int? = null,
        triggerSource: String = "DEVICE_ADMIN_WATCH_LOGIN"
    ): FailedUnlockOutcome {
        val settings = settingsRepository.getSettings()
        if (!settings.monitoringEnabled) {
            return FailedUnlockOutcome.MonitoringDisabled
        }

        val count = settingsRepository.recordFailedAttempt(timestampMillis, systemReportedFailures)
        val threshold = settings.failedAttemptThreshold.coerceIn(1, 10)

        if (count < threshold || count % threshold != 0) {
            return FailedUnlockOutcome.CountIncremented(count, threshold)
        }

        val incident = SecurityIncident(
            id = "INC-${UUID.randomUUID().toString().take(8).uppercase()}",
            occurredAtEpochMillis = timestampMillis,
            failedAttemptCount = count,
            photoFilePath = null,
            captureStatus = CaptureStatus.NOT_ATTEMPTED,
            captureDetail = "Intruder threshold ($threshold) reached; evaluating camera capture eligibility.",
            incidentStatus = IncidentStatus.PENDING_NOTIFICATION,
            isEncrypted = false,
            triggerSource = triggerSource,
            androidApiLevel = apiLevel
        )
        incidentRepository.createIncident(incident)
        return FailedUnlockOutcome.IncidentTriggered(incident)
    }
}

class HandleSuccessfulUnlockUseCase(
    private val incidentRepository: IncidentRepository,
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(timestampMillis: Long): List<SecurityIncident> {
        settingsRepository.resetFailedAttempts(timestampMillis)
        val settings = settingsRepository.getSettings()
        val pending = incidentRepository.getPendingNotificationIncidents()
        if (!settings.notificationsEnabled || pending.isEmpty()) {
            return emptyList()
        }
        return if (settings.notifyOnCaptureFailure) {
            pending
        } else {
            pending.filter { it.captureStatus.isSuccess }
        }
    }
}

class PurgeExpiredEvidenceUseCase(
    private val incidentRepository: IncidentRepository,
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(nowEpochMillis: Long = System.currentTimeMillis()): Int {
        val settings = settingsRepository.getSettings()
        val retentionMillis = settings.retentionDays.coerceAtLeast(1) * MILLIS_PER_DAY
        val cutoff = nowEpochMillis - retentionMillis
        return incidentRepository.deleteIncidentsOlderThan(cutoff)
    }

    companion object {
        private const val MILLIS_PER_DAY = 86_400_000L
    }
}
