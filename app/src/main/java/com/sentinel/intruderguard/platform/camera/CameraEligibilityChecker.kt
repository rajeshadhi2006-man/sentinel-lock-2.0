package com.sentinel.intruderguard.platform.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.sentinel.intruderguard.domain.model.CapabilityReport
import com.sentinel.intruderguard.platform.admin.DeviceAdminHelper
import com.sentinel.intruderguard.platform.notification.SecurityNotificationManager

class CameraEligibilityChecker(
    private val context: Context,
    private val deviceAdminHelper: DeviceAdminHelper,
    private val notificationManager: SecurityNotificationManager
) {
    fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

    fun hasFrontCameraHardware(): Boolean {
        val pm = context.packageManager
        if (pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)) {
            return true
        }
        return runCatching {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return@runCatching false
            cameraManager.cameraIdList.any { id ->
                val facing = cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING)
                facing == CameraCharacteristics.LENS_FACING_FRONT
            }
        }.getOrDefault(false)
    }

    fun isAppInForeground(): Boolean {
        return runCatching {
            ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }.getOrDefault(false)
    }

    fun isBackgroundCameraSupported(): Boolean {
        // Android 11 (API 30) introduced while-in-use camera restrictions for foreground services
        // started from the background; Android 14+ (API 34) strictly blocks starting a camera FGS
        // from a background BroadcastReceiver with SecurityException / ForegroundServiceStartNotAllowedException.
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.R
    }

    fun buildCapabilityReport(): CapabilityReport {
        val api = Build.VERSION.SDK_INT
        val release = Build.VERSION.RELEASE
        val isForeground = isAppInForeground()
        val bgAllowed = isBackgroundCameraSupported()
        val reason = when {
            api >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                "Android $release (API $api) prohibits launching a camera foreground service from a background BroadcastReceiver without an active visible Activity or Device Owner exemption. Foreground capture and post-unlock alerts operate normally."
            api >= Build.VERSION_CODES.R ->
                "Android $release (API $api) enforces while-in-use permission restrictions on camera foreground services started from the background. Background capture is restricted unless an eligible foreground session is active."
            else ->
                "Android $release (API $api) permits foreground-service camera capture when permissions and camera hardware are available."
        }

        return CapabilityReport(
            androidVersionName = "Android $release",
            apiLevel = api,
            isDeviceAdminActive = deviceAdminHelper.isDeviceAdminActive(),
            hasCameraPermission = hasCameraPermission(),
            hasNotificationPermission = notificationManager.hasNotificationPermission(),
            hasFrontCameraHardware = hasFrontCameraHardware(),
            isCameraDisabledByPolicy = deviceAdminHelper.isCameraDisabledByPolicy(),
            isAppInForeground = isForeground,
            backgroundCameraAllowedByOs = bgAllowed,
            backgroundLimitationReason = reason
        )
    }
}
