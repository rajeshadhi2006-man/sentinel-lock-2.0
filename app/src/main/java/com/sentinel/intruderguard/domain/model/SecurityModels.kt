package com.sentinel.intruderguard.domain.model

enum class CaptureStatus(val label: String, val isSuccess: Boolean) {
    CAPTURED_ENCRYPTED("Captured & Encrypted", true),
    BLOCKED_BY_BACKGROUND_POLICY("Blocked by Android Background Policy", false),
    PERMISSION_DENIED("Camera Permission Denied", false),
    NO_FRONT_CAMERA("Front Camera Unavailable", false),
    CAMERA_DISABLED_BY_POLICY("Camera Disabled by Policy", false),
    CAPTURE_FAILED("Camera Capture Failed", false),
    NOT_ATTEMPTED("Capture Not Attempted", false)
}

enum class IncidentStatus(val label: String) {
    PENDING_NOTIFICATION("Pending Owner Unlock"),
    NOTIFIED("Owner Notified"),
    REVIEWED("Reviewed"),
    DISMISSED("Resolved")
}

enum class CloudSyncStatus(val label: String) {
    LOCAL_ONLY("Local Only"),
    PENDING_UPLOAD("Pending Cloud Sync"),
    SYNCED("Synced to Supabase"),
    SYNC_FAILED("Cloud Sync Failed")
}

data class SecurityIncident(
    val id: String,
    val occurredAtEpochMillis: Long,
    val failedAttemptCount: Int,
    val photoFilePath: String?,
    val captureStatus: CaptureStatus,
    val captureDetail: String,
    val incidentStatus: IncidentStatus,
    val isEncrypted: Boolean,
    val triggerSource: String,
    val androidApiLevel: Int,
    val cloudSyncStatus: CloudSyncStatus = CloudSyncStatus.LOCAL_ONLY,
    val cloudStoragePath: String? = null,
    val cloudSyncDetail: String? = null
)

data class SecuritySettings(
    val monitoringEnabled: Boolean = true,
    val failedAttemptThreshold: Int = 3,
    val notificationsEnabled: Boolean = true,
    val notifyOnCaptureFailure: Boolean = true,
    val retentionDays: Int = 30,
    val onboardingCompleted: Boolean = false,
    val cloudBackupConsentEnabled: Boolean = false,
    val liveSentryEnabled: Boolean = true
)

data class UnlockAttemptState(
    val consecutiveFailures: Int = 0,
    val lastFailedAtEpochMillis: Long = 0L,
    val lastSucceededAtEpochMillis: Long = 0L
)

data class CapabilityReport(
    val androidVersionName: String,
    val apiLevel: Int,
    val isDeviceAdminActive: Boolean,
    val hasCameraPermission: Boolean,
    val hasNotificationPermission: Boolean,
    val hasFrontCameraHardware: Boolean,
    val isCameraDisabledByPolicy: Boolean,
    val isAppInForeground: Boolean,
    val backgroundCameraAllowedByOs: Boolean,
    val backgroundLimitationReason: String
) {
    val isCoreMonitoringReady: Boolean
        get() = isDeviceAdminActive && hasNotificationPermission

    val isForegroundCameraReady: Boolean
        get() = hasCameraPermission && hasFrontCameraHardware && !isCameraDisabledByPolicy
}
