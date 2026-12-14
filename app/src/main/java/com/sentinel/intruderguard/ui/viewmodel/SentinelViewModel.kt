package com.sentinel.intruderguard.ui.viewmodel

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sentinel.intruderguard.data.remote.CloudUploadResult
import com.sentinel.intruderguard.di.AppContainer
import com.sentinel.intruderguard.domain.model.CapabilityReport
import com.sentinel.intruderguard.domain.model.CaptureStatus
import com.sentinel.intruderguard.domain.model.IncidentStatus
import com.sentinel.intruderguard.domain.model.SecurityIncident
import com.sentinel.intruderguard.domain.model.SecuritySettings
import com.sentinel.intruderguard.domain.model.UnlockAttemptState
import com.sentinel.intruderguard.platform.camera.IntruderCameraService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainUiState(
    val settings: SecuritySettings = SecuritySettings(),
    val unlockState: UnlockAttemptState = UnlockAttemptState(),
    val incidents: List<SecurityIncident> = emptyList(),
    val capturedIncidents: List<SecurityIncident> = emptyList(),
    val totalIncidents: Int = 0,
    val latestIncident: SecurityIncident? = null,
    val capabilityReport: CapabilityReport? = null,
    val diagnosticBusy: Boolean = false,
    val cloudBusy: Boolean = false,
    val isSentryArmed: Boolean = false,
    val cloudConnectionReport: String? = null,
    val statusBanner: String? = null
)

class SentinelViewModel(private val container: AppContainer) : ViewModel() {

    private val capabilityFlow = MutableStateFlow(container.cameraEligibilityChecker.buildCapabilityReport())
    private val diagnosticBusyFlow = MutableStateFlow(false)
    private val cloudBusyFlow = MutableStateFlow(false)
    private val cloudConnectionReportFlow = MutableStateFlow<String?>(null)
    private val statusBannerFlow = MutableStateFlow<String?>(null)

    private val coreStateFlow = combine(
        container.settingsRepository.settingsFlow,
        container.settingsRepository.unlockAttemptStateFlow,
        container.incidentRepository.observeAllIncidents(),
        container.incidentRepository.observeCapturedIncidents(),
        container.incidentRepository.observeTotalCount()
    ) { settings, unlockState, incidents, captured, total ->
        MainUiState(
            settings = settings,
            unlockState = unlockState,
            incidents = incidents,
            capturedIncidents = captured,
            totalIncidents = total,
            latestIncident = incidents.firstOrNull()
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        coreStateFlow,
        capabilityFlow,
        diagnosticBusyFlow,
        cloudBusyFlow,
        IntruderCameraService.isSentryArmedFlow,
        cloudConnectionReportFlow,
        statusBannerFlow
    ) { values ->
        val core = values[0] as MainUiState
        val capability = values[1] as CapabilityReport?
        val busy = values[2] as Boolean
        val cloudBusy = values[3] as Boolean
        val sentryArmed = values[4] as Boolean
        val cloudReport = values[5] as String?
        val banner = values[6] as String?
        core.copy(
            capabilityReport = capability,
            diagnosticBusy = busy,
            cloudBusy = cloudBusy,
            isSentryArmed = sentryArmed,
            cloudConnectionReport = cloudReport,
            statusBanner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(
            capabilityReport = container.cameraEligibilityChecker.buildCapabilityReport()
        )
    )

    fun refreshCapabilities() {
        capabilityFlow.value = container.cameraEligibilityChecker.buildCapabilityReport()
    }

    fun checkPendingUnlockNotifications() {
        viewModelScope.launch {
            val pending = container.handleSuccessfulUnlockUseCase(System.currentTimeMillis())
            if (pending.isNotEmpty()) {
                container.securityNotificationManager.notifyOwnerOfPendingIncidents(pending)
                container.incidentRepository.markIncidentsNotified(pending.map { it.id })
            }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            container.settingsRepository.setOnboardingCompleted(true)
        }
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setMonitoringEnabled(enabled)
        }
    }

    fun setFailedAttemptThreshold(threshold: Int) {
        viewModelScope.launch {
            container.settingsRepository.setFailedAttemptThreshold(threshold)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setNotificationsEnabled(enabled)
        }
    }

    fun setNotifyOnCaptureFailure(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setNotifyOnCaptureFailure(enabled)
        }
    }

    fun setRetentionDays(days: Int) {
        viewModelScope.launch {
            container.settingsRepository.setRetentionDays(days)
        }
    }

    fun setCloudBackupConsent(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setCloudBackupConsentEnabled(enabled)
            if (enabled) {
                container.workScheduler.scheduleSupabaseSync()
                statusBannerFlow.value = "Supabase backup enabled. Pending incidents scheduled for sync."
            } else {
                statusBannerFlow.value = "Supabase cloud backup disabled. Evidence stays local-only."
            }
        }
    }

    fun testSupabaseConnection() {
        if (cloudBusyFlow.value) return
        viewModelScope.launch {
            cloudBusyFlow.value = true
            try {
                val report = container.cloudEvidenceClient.testConnection()
                cloudConnectionReportFlow.value = report.summary
            } finally {
                cloudBusyFlow.value = false
            }
        }
    }

    fun syncPendingToSupabase() {
        if (cloudBusyFlow.value) return
        viewModelScope.launch {
            cloudBusyFlow.value = true
            try {
                val summary = container.syncIncidentsToSupabaseUseCase.syncPendingIfConsented()
                cloudConnectionReportFlow.value =
                    "Synced: ${summary.syncedCount}, Failed: ${summary.failedCount}\n${summary.lastMessage}"
                statusBannerFlow.value = "Supabase sync finished (${summary.syncedCount} uploaded, ${summary.failedCount} failed)."
            } finally {
                cloudBusyFlow.value = false
            }
        }
    }

    fun uploadIncidentToSupabase(id: String) {
        if (cloudBusyFlow.value) return
        viewModelScope.launch {
            cloudBusyFlow.value = true
            try {
                val res = container.syncIncidentsToSupabaseUseCase.uploadIncidentById(id)
                statusBannerFlow.value = when (res) {
                    is CloudUploadResult.Success -> "Uploaded to Supabase: ${res.detail}"
                    is CloudUploadResult.Failure -> "Upload failed: ${res.reason}"
                }
            } finally {
                cloudBusyFlow.value = false
            }
        }
    }

    fun purgeExpiredNow() {
        viewModelScope.launch {
            val deleted = container.purgeExpiredEvidenceUseCase()
            statusBannerFlow.value = "Retention cleanup complete: removed $deleted expired incident(s)."
        }
    }

    fun deleteAllIncidents() {
        viewModelScope.launch {
            container.incidentRepository.deleteAllIncidents()
            statusBannerFlow.value = "All local incidents and encrypted evidence wiped."
        }
    }

    fun markIncidentStatus(id: String, status: IncidentStatus) {
        viewModelScope.launch {
            container.incidentRepository.updateIncidentStatus(id, status)
        }
    }

    fun markAllReviewed() {
        viewModelScope.launch {
            uiState.value.incidents
                .filter { it.incidentStatus != IncidentStatus.REVIEWED && it.incidentStatus != IncidentStatus.DISMISSED }
                .forEach { container.incidentRepository.updateIncidentStatus(it.id, IncidentStatus.REVIEWED) }
            statusBannerFlow.value = "All active incidents marked as reviewed."
        }
    }

    fun deleteIncident(id: String) {
        viewModelScope.launch {
            container.incidentRepository.deleteIncident(id)
        }
    }

    fun runForegroundCameraDiagnostic(lifecycleOwner: LifecycleOwner) {
        if (diagnosticBusyFlow.value) return
        viewModelScope.launch {
            diagnosticBusyFlow.value = true
            try {
                val result = container.intruderCaptureCoordinator.runForegroundDiagnosticCapture(lifecycleOwner)
                statusBannerFlow.value = when (result.captureStatus) {
                    CaptureStatus.CAPTURED_ENCRYPTED ->
                        "Diagnostic passed: Front camera captured & encrypted (${result.id})."
                    else ->
                        "Diagnostic result: ${result.captureStatus.label}"
                }
            } finally {
                diagnosticBusyFlow.value = false
                refreshCapabilities()
            }
        }
    }

    fun toggleLiveSentry(context: android.content.Context, arm: Boolean) {
        val report = container.cameraEligibilityChecker.buildCapabilityReport()
        if (arm && !report.isForegroundCameraReady) {
            statusBannerFlow.value = "Grant Camera permission first before arming Live Lock-Screen Sentry."
            return
        }
        viewModelScope.launch {
            container.settingsRepository.setLiveSentryEnabled(arm)
        }
        try {
            if (arm) {
                androidx.core.content.ContextCompat.startForegroundService(
                    context,
                    IntruderCameraService.createArmSentryIntent(context)
                )
                statusBannerFlow.value = "Live Lock-Screen Sentry ARMED. You can now lock your device."
            } else {
                context.startService(IntruderCameraService.createDisarmSentryIntent(context))
                statusBannerFlow.value = "Live Lock-Screen Sentry disarmed."
            }
        } catch (t: Throwable) {
            statusBannerFlow.value = "Unable to start Sentry service: ${t.message}"
        }
    }

    fun ensureSentryArmedIfEligible(context: android.content.Context) {
        viewModelScope.launch {
            val settings = container.settingsRepository.getSettings()
            val report = container.cameraEligibilityChecker.buildCapabilityReport()
            if (settings.monitoringEnabled &&
                settings.liveSentryEnabled &&
                report.isForegroundCameraReady &&
                report.hasNotificationPermission &&
                !IntruderCameraService.isSentryArmedFlow.value
            ) {
                runCatching {
                    androidx.core.content.ContextCompat.startForegroundService(
                        context,
                        IntruderCameraService.createArmSentryIntent(context)
                    )
                }
            }
        }
    }

    fun deactivateDeviceAdmin() {
        val removed = container.deviceAdminHelper.deactivateDeviceAdmin()
        refreshCapabilities()
        statusBannerFlow.value = if (removed) {
            "Device Administrator deactivated."
        } else {
            "Device Administrator was already inactive."
        }
    }

    fun clearStatusBanner() {
        statusBannerFlow.value = null
    }

    suspend fun loadDecryptedBitmap(photoFilePath: String?): Bitmap? {
        if (photoFilePath.isNullOrBlank()) return null
        return withContext(Dispatchers.IO) {
            val bytes = container.incidentRepository.readDecryptedEvidenceBytes(photoFilePath)
                ?: return@withContext null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
    }

    fun observeIncident(id: String) = container.incidentRepository.observeIncidentById(id)

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SentinelViewModel(container) as T
        }
    }
}
