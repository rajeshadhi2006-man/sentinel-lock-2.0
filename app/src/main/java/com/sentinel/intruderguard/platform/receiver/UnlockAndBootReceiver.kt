package com.sentinel.intruderguard.platform.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sentinel.intruderguard.SentinelApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class UnlockAndBootReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as? SentinelApplication ?: return
        val pendingResult = goAsync()

        scope.launch {
            try {
                when (action) {
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED -> {
                        app.container.workScheduler.schedulePeriodicRetentionCleanup()
                        app.container.workScheduler.scheduleDeferredUnlockCheck()
                    }

                    Intent.ACTION_USER_PRESENT -> {
                        val pending = app.container.handleSuccessfulUnlockUseCase(
                            timestampMillis = System.currentTimeMillis()
                        )
                        if (pending.isNotEmpty()) {
                            app.container.securityNotificationManager
                                .notifyOwnerOfPendingIncidents(pending)
                            app.container.incidentRepository
                                .markIncidentsNotified(pending.map { it.id })
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
