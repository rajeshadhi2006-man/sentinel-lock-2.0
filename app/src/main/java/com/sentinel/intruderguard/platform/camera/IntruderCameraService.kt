package com.sentinel.intruderguard.platform.camera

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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Foreground camera service supporting:
 * 1. Armed Live Lock-Screen Sentry (started while MainActivity is in foreground so the OS grants
 *    while-in-use FOREGROUND_SERVICE_TYPE_CAMERA eligibility across lock-screen transitions).
 * 2. One-shot compliant capture when OS background policies permit.
 */
class IntruderCameraService : LifecycleService() {

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
    }

    override fun onDestroy() {
        isSentryArmedMutable.value = false
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val app = application as SentinelApplication
        val action = intent?.action ?: ACTION_ONE_SHOT_CAPTURE

        return when (action) {
            ACTION_ARM_SENTRY -> handleArmSentry(app, startId)
            ACTION_DISARM_SENTRY -> {
                isSentryArmedMutable.value = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
                START_NOT_STICKY
            }
            else -> handleOneShotCapture(app, intent?.getStringExtra(EXTRA_INCIDENT_ID), startId)
        }
    }

    private fun handleArmSentry(app: SentinelApplication, startId: Int): Int {
        val notification = app.container.securityNotificationManager
            .buildCameraServiceNotification("Live Lock-Screen Sentry Armed • Watching failed unlocks")
        return try {
            startForegroundCamera(notification)
            isSentryArmedMutable.value = true
            Log.i(TAG, "Live Lock-Screen Sentry armed in foreground.")
            START_STICKY
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to arm Live Lock-Screen Sentry", t)
            isSentryArmedMutable.value = false
            stopSelf(startId)
            START_NOT_STICKY
        }
    }

    private fun handleOneShotCapture(
        app: SentinelApplication,
        incidentId: String?,
        startId: Int
    ): Int {
        if (incidentId.isNullOrBlank()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val notification = app.container.securityNotificationManager
            .buildCameraServiceNotification("Attempting compliant front-camera capture…")

        try {
            startForegroundCamera(notification)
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
                executeCapture(app, incidentId)
            } finally {
                if (!isSentryArmedMutable.value) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                }
            }
        }

        return START_NOT_STICKY
    }

    fun captureIncidentWhileArmed(incidentId: String) {
        val app = application as SentinelApplication
        lifecycleScope.launch {
            Log.i(TAG, "Armed sentry capturing incident $incidentId")
            executeCapture(app, incidentId)
        }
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

    private fun startForegroundCamera(notification: android.app.Notification) {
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
        const val ACTION_ONE_SHOT_CAPTURE = "com.sentinel.intruderguard.ACTION_ONE_SHOT_CAPTURE"
        const val ACTION_ARM_SENTRY = "com.sentinel.intruderguard.ACTION_ARM_SENTRY"
        const val ACTION_DISARM_SENTRY = "com.sentinel.intruderguard.ACTION_DISARM_SENTRY"

        private val isSentryArmedMutable = MutableStateFlow(false)
        val isSentryArmedFlow: StateFlow<Boolean> = isSentryArmedMutable.asStateFlow()

        @Volatile
        var activeInstance: IntruderCameraService? = null
            private set

        fun createIntent(context: Context, incidentId: String): Intent =
            Intent(context, IntruderCameraService::class.java).apply {
                action = ACTION_ONE_SHOT_CAPTURE
                putExtra(EXTRA_INCIDENT_ID, incidentId)
            }

        fun createArmSentryIntent(context: Context): Intent =
            Intent(context, IntruderCameraService::class.java).apply {
                action = ACTION_ARM_SENTRY
            }

        fun createDisarmSentryIntent(context: Context): Intent =
            Intent(context, IntruderCameraService::class.java).apply {
                action = ACTION_DISARM_SENTRY
            }
    }
}
