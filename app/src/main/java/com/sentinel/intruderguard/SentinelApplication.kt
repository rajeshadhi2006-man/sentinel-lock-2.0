package com.sentinel.intruderguard

import android.app.Application
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.sentinel.intruderguard.di.AppContainer
import com.sentinel.intruderguard.platform.receiver.UnlockAndBootReceiver

class SentinelApplication : Application() {

    val container: AppContainer by lazy { AppContainer(this) }

    private val dynamicUnlockReceiver = UnlockAndBootReceiver()

    override fun onCreate() {
        super.onCreate()
        container.securityNotificationManager.ensureChannelsCreated()
        container.workScheduler.schedulePeriodicRetentionCleanup()

        // Dynamically listen for ACTION_USER_PRESENT while process is alive to catch biometric unlocks
        ContextCompat.registerReceiver(
            this,
            dynamicUnlockReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_EXPORTED
        )
    }
}
