package com.sentinel.intruderguard

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sentinel.intruderguard.platform.notification.SecurityNotificationManager
import com.sentinel.intruderguard.ui.navigation.SentinelNavGraph
import com.sentinel.intruderguard.ui.theme.SentinelLockTheme
import com.sentinel.intruderguard.ui.viewmodel.SentinelViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: SentinelViewModel by viewModels {
        SentinelViewModel.Factory((application as SentinelApplication).container)
    }

    private var deepLinkIncidentId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLinkIncidentId = intent?.getStringExtra(SecurityNotificationManager.EXTRA_INCIDENT_ID)

        val adminIntent = (application as SentinelApplication)
            .container
            .deviceAdminHelper
            .createActivateAdminIntent()

        setContent {
            SentinelLockTheme {
                SentinelNavGraph(
                    viewModel = viewModel,
                    activateAdminIntent = adminIntent,
                    initialIncidentId = deepLinkIncidentId,
                    onClearInitialIncident = { deepLinkIncidentId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLinkIncidentId = intent.getStringExtra(SecurityNotificationManager.EXTRA_INCIDENT_ID)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshCapabilities()
        viewModel.checkPendingUnlockNotifications()
        viewModel.ensureSentryArmedIfEligible(this)
    }
}
