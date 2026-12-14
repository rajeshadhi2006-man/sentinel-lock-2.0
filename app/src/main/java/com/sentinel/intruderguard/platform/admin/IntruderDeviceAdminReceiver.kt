package com.sentinel.intruderguard.platform.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.UserHandle
import android.util.Log
import com.sentinel.intruderguard.SentinelApplication
import com.sentinel.intruderguard.domain.usecase.FailedUnlockOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives system watch-login callbacks when the user or a potential intruder
 * fails or succeeds in authenticating at the Android lock screen.
 *
 * Never attempts to read, intercept, or store the user's PIN, pattern, or password.
 */
class IntruderDeviceAdminReceiver : DeviceAdminReceiver() {

    private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Log.i(TAG, "Device Administrator watch-login policy enabled.")
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        Log.i(TAG, "Device Administrator watch-login policy disabled.")
    }

    override fun onPasswordFailed(context: Context, intent: Intent, user: UserHandle) {
        super.onPasswordFailed(context, intent, user)
        processPasswordFailed(context.applicationContext)
    }

    @Deprecated("Deprecated in API 26; kept for compatibility delegation")
    override fun onPasswordFailed(context: Context, intent: Intent) {
        super.onPasswordFailed(context, intent)
        // On API 26+, the 3-arg overload delegates here in default DeviceAdminReceiver;
        // guard against double-counting by handling only in the 3-arg overload when API >= 26.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            processPasswordFailed(context.applicationContext)
        }
    }

    override fun onPasswordSucceeded(context: Context, intent: Intent, user: UserHandle) {
        super.onPasswordSucceeded(context, intent, user)
        processPasswordSucceeded(context.applicationContext)
    }

    @Deprecated("Deprecated in API 26; kept for compatibility delegation")
    override fun onPasswordSucceeded(context: Context, intent: Intent) {
        super.onPasswordSucceeded(context, intent)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            processPasswordSucceeded(context.applicationContext)
        }
    }

    private fun processPasswordFailed(appContext: Context) {
        val pendingResult = goAsync()
        val app = appContext as? SentinelApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        receiverScope.launch {
            try {
                val container = app.container
                val systemCount = container.deviceAdminHelper.getCurrentSystemFailedAttempts()
                val outcome = container.handleFailedUnlockUseCase(
                    timestampMillis = System.currentTimeMillis(),
                    apiLevel = Build.VERSION.SDK_INT,
                    systemReportedFailures = systemCount,
                    triggerSource = "DEVICE_ADMIN_WATCH_LOGIN"
                )
                if (outcome is FailedUnlockOutcome.IncidentTriggered) {
                    container.intruderCaptureCoordinator.handleIncidentTriggered(outcome.incident)
                    container.workScheduler.scheduleDeferredUnlockCheck()
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Error processing failed unlock event", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun processPasswordSucceeded(appContext: Context) {
        val pendingResult = goAsync()
        val app = appContext as? SentinelApplication
        if (app == null) {
            pendingResult.finish()
            return
        }

        receiverScope.launch {
            try {
                val container = app.container
                val pendingIncidents = container.handleSuccessfulUnlockUseCase(
                    timestampMillis = System.currentTimeMillis()
                )
                if (pendingIncidents.isNotEmpty()) {
                    container.securityNotificationManager.notifyOwnerOfPendingIncidents(pendingIncidents)
                    container.incidentRepository.markIncidentsNotified(pendingIncidents.map { it.id })
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Error processing successful unlock event", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "IntruderAdminReceiver"
    }
}
