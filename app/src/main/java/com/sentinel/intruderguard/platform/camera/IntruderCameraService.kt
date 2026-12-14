package com.sentinel.intruderguard.platform.camera

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.sentinel.intruderguard.SentinelApplication
import com.sentinel.intruderguard.domain.model.CaptureStatus
import com.sentinel.intruderguard.platform.notification.SecurityNotificationManager
import kotlinx.coroutines.launch

/**
 * One-shot camera foreground service launched strictly when the failed-unlock threshold
 * (default 3) is exceeded. Immediately unbinds CameraX and stops itself after capture.
 */
class IntruderCameraService : LifecycleService() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val app = application as SentinelApplication
        val incidentId = intent?.getStringExtra(EXTRA_INCIDENT_ID)

        if (incidentId.isNullOrBlank()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val notification = app.container.securityNotificationManager
            .buildCameraServiceNotification("Capturing front-camera evidence for $incidentId…")

        try {
            startForegroundCamera(notification)
        } catch (t: Throwable) {
            Log.w(TAG, "OS blocked on-demand camera foreground service start for $incidentId", t)
            lifecycleScope.launch {
                app.container.incidentRepository.updateCaptureResult(
                    id = incidentId,
                    photoFilePath = null,
                    captureStatus = CaptureStatus.BLOCKED_BY_BACKGROUND_POLICY,
                    captureDetail = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) blocked background camera service start: ${t.javaClass.simpleName}: ${t.message}",
                    isEncrypted = false
                )
                app.container.intruderCaptureCoordinator.enqueueCloudSyncIfConsented(incidentId)
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }

        lifecycleScope.launch {
            try {
                executeCapture(app, incidentId)
            } finally {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            }
        }

        return START_NOT_STICKY
    }

    private suspend fun executeCapture(app: SentinelApplication, incidentId: String) {
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "SentinelLock::IntruderCaptureWakeLock"
        )
        wakeLock?.acquire(10_000L)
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
            if (wakeLock?.isHeld == true) {
                wakeLock.release()
            }
        }
    }

    private fun startForegroundCamera(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                SecurityNotificationManager.SERVICE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            )
        } else {
            startForeground(SecurityNotificationManager.SERVICE_NOTIFICATION_ID, notification)
        }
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
