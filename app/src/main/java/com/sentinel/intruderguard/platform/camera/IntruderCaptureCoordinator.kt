package com.sentinel.intruderguard.platform.camera

import android.content.Context
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.sentinel.intruderguard.domain.model.CaptureStatus
import com.sentinel.intruderguard.domain.model.CloudSyncStatus
import com.sentinel.intruderguard.domain.model.IncidentStatus
import com.sentinel.intruderguard.domain.model.SecurityIncident
import com.sentinel.intruderguard.domain.repository.IncidentRepository
import com.sentinel.intruderguard.domain.repository.SettingsRepository
import com.sentinel.intruderguard.platform.worker.SecurityWorkScheduler
import java.util.UUID

class IntruderCaptureCoordinator(
    private val context: Context,
    private val eligibilityChecker: CameraEligibilityChecker,
    private val frontCameraCaptureEngine: FrontCameraCaptureEngine,
    private val incidentRepository: IncidentRepository,
    private val settingsRepository: SettingsRepository,
    private val workScheduler: SecurityWorkScheduler
) {
    /**
     * Evaluates actual runtime permissions, camera availability, and Android background execution
     * restrictions before attempting capture. Never simulates or fakes a capture.
     */
    suspend fun handleIncidentTriggered(incident: SecurityIncident) {
        val report = eligibilityChecker.buildCapabilityReport()

        when {
            !report.hasCameraPermission -> {
                incidentRepository.updateCaptureResult(
                    id = incident.id,
                    photoFilePath = null,
                    captureStatus = CaptureStatus.PERMISSION_DENIED,
                    captureDetail = "CAMERA runtime permission is denied or revoked. Incident logged without photograph.",
                    isEncrypted = false
                )
            }

            !report.hasFrontCameraHardware -> {
                incidentRepository.updateCaptureResult(
                    id = incident.id,
                    photoFilePath = null,
                    captureStatus = CaptureStatus.NO_FRONT_CAMERA,
                    captureDetail = "Device does not expose a front-facing camera. Incident logged without photograph.",
                    isEncrypted = false
                )
            }

            report.isCameraDisabledByPolicy -> {
                incidentRepository.updateCaptureResult(
                    id = incident.id,
                    photoFilePath = null,
                    captureStatus = CaptureStatus.CAMERA_DISABLED_BY_POLICY,
                    captureDetail = "Camera hardware is disabled by device administrator policy.",
                    isEncrypted = false
                )
            }

            IntruderCameraService.isSentryArmedFlow.value && IntruderCameraService.activeInstance != null -> {
                IntruderCameraService.activeInstance?.captureIncidentWhileArmed(incident.id)
                return
            }

            !report.isAppInForeground && !report.backgroundCameraAllowedByOs -> {
                incidentRepository.updateCaptureResult(
                    id = incident.id,
                    photoFilePath = null,
                    captureStatus = CaptureStatus.BLOCKED_BY_BACKGROUND_POLICY,
                    captureDetail = "${report.backgroundLimitationReason} Tip: Arm 'Live Lock-Screen Sentry' from the dashboard before locking your screen.",
                    isEncrypted = false
                )
            }

            else -> {
                try {
                    ContextCompat.startForegroundService(
                        context,
                        IntruderCameraService.createIntent(context, incident.id)
                    )
                } catch (t: Throwable) {
                    incidentRepository.updateCaptureResult(
                        id = incident.id,
                        photoFilePath = null,
                        captureStatus = CaptureStatus.BLOCKED_BY_BACKGROUND_POLICY,
                        captureDetail = "Foreground camera service blocked by Android OS: ${t.javaClass.simpleName}: ${t.message}",
                        isEncrypted = false
                    )
                    enqueueCloudSyncIfConsented(incident.id)
                }
            }
        }
        if (report.hasCameraPermission.not() ||
            report.hasFrontCameraHardware.not() ||
            report.isCameraDisabledByPolicy ||
            (!report.isAppInForeground && !report.backgroundCameraAllowedByOs)
        ) {
            enqueueCloudSyncIfConsented(incident.id)
        }
    }

    suspend fun enqueueCloudSyncIfConsented(incidentId: String) {
        if (settingsRepository.getSettings().cloudBackupConsentEnabled) {
            incidentRepository.updateCloudSyncResult(
                id = incidentId,
                cloudSyncStatus = CloudSyncStatus.PENDING_UPLOAD,
                cloudStoragePath = null,
                cloudSyncDetail = "Queued for Supabase sync."
            )
            workScheduler.scheduleSupabaseSync()
        }
    }

    /**
     * Runs a genuine foreground CameraX capture using the visible Activity's LifecycleOwner so the
     * owner can verify real front-camera capture & Keystore AES-256-GCM encryption in compliance
     * with Android's while-in-use permission rules.
     */
    suspend fun runForegroundDiagnosticCapture(lifecycleOwner: LifecycleOwner): SecurityIncident {
        val report = eligibilityChecker.buildCapabilityReport()
        val id = "DIAG-${UUID.randomUUID().toString().take(8).uppercase()}"
        val baseIncident = SecurityIncident(
            id = id,
            occurredAtEpochMillis = System.currentTimeMillis(),
            failedAttemptCount = 0,
            photoFilePath = null,
            captureStatus = CaptureStatus.NOT_ATTEMPTED,
            captureDetail = "Foreground CameraX diagnostic verification initiated by device owner.",
            incidentStatus = IncidentStatus.REVIEWED,
            isEncrypted = false,
            triggerSource = "FOREGROUND_DIAGNOSTIC_TEST",
            androidApiLevel = Build.VERSION.SDK_INT
        )
        incidentRepository.createIncident(baseIncident)

        val updatedResult = when {
            !report.hasCameraPermission -> FrontCaptureResult(
                captureStatus = CaptureStatus.PERMISSION_DENIED,
                photoFilePath = null,
                detail = "CAMERA permission not granted. Grant camera permission to run diagnostic capture.",
                isEncrypted = false
            )
            !report.hasFrontCameraHardware -> FrontCaptureResult(
                captureStatus = CaptureStatus.NO_FRONT_CAMERA,
                photoFilePath = null,
                detail = "No front-facing camera detected on this device.",
                isEncrypted = false
            )
            report.isCameraDisabledByPolicy -> FrontCaptureResult(
                captureStatus = CaptureStatus.CAMERA_DISABLED_BY_POLICY,
                photoFilePath = null,
                detail = "Camera disabled by device policy.",
                isEncrypted = false
            )
            else -> frontCameraCaptureEngine.captureEncryptedFrontPhoto(lifecycleOwner, id)
        }

        incidentRepository.updateCaptureResult(
            id = id,
            photoFilePath = updatedResult.photoFilePath,
            captureStatus = updatedResult.captureStatus,
            captureDetail = updatedResult.detail,
            isEncrypted = updatedResult.isEncrypted
        )
        enqueueCloudSyncIfConsented(id)

        return incidentRepository.getIncidentById(id) ?: baseIncident
    }
}
