package com.sentinel.intruderguard.platform.camera

import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.sentinel.intruderguard.SentinelApplication
import com.sentinel.intruderguard.domain.model.CaptureStatus
import com.sentinel.intruderguard.platform.notification.SecurityNotificationManager
import kotlinx.coroutines.launch

/**
 * Foreground camera service used only when Android OS policy allows starting a camera
 * foreground service (e.g., Android 8–10 or when invoked from a visible foreground Activity).
 */
class IntruderCameraService : LifecycleService() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val incidentId = intent?.getStringExtra(EXTRA_INCIDENT_ID)
        if (incidentId.isNullOrBlank()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val app = application as SentinelApplication
        val notification = app.container.securityNotificationManager
            .buildCameraServiceNotification("Attempting compliant front-camera capture…")

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    SecurityNotificationManager.SERVICE_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                )
            } else {
                startForeground(SecurityNotificationManager.SERVICE_NOTIFICATION_ID, notification)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Foreground service start blocked by OS policy", t)
            lifecycleScope.launch {
                app.container.incidentRepository.updateCaptureResult(
                    id = incidentId,
                    photoFilePath = null,
                    captureStatus = CaptureStatus.BLOCKED_BY_BACKGROUND_POLICY,
                    captureDetail = "OS blocked camera foreground service start: ${t.javaClass.simpleName}: ${t.message}",
                    isEncrypted = false
                )
                app.container.intruderCaptureCoordinator.enqueueCloudSyncIfConsented(incidentId)
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }

        lifecycleScope.launch {
            try {
                val result = app.container.frontCameraCaptureEngine.captureEncryptedFrontPhoto(
                    lifecycleOwner = this@IntruderCameraService,
                    incidentId = incidentId
                )
                app.container.incidentRepository.updateCaptureResult(
                    id = incidentId,
                    photoFilePath = result.photoFilePath,
                    captureStatus = result.captureStatus,
                    captureDetail = result.detail,
                    isEncrypted = result.isEncrypted
                )
                app.container.intruderCaptureCoordinator.enqueueCloudSyncIfConsented(incidentId)
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            }
        }

        return START_NOT_STICKY
    }

    companion object {
        private const val TAG = "IntruderCameraService"
        const val EXTRA_INCIDENT_ID = "extra_incident_id"

        fun createIntent(context: Context, incidentId: String): Intent =
            Intent(context, IntruderCameraService::class.java).apply {
                putExtra(EXTRA_INCIDENT_ID, incidentId)
            }
    }
}
