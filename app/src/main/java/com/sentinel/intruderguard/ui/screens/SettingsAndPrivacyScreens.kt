package com.sentinel.intruderguard.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sentinel.intruderguard.BuildConfig
import com.sentinel.intruderguard.domain.model.CapabilityReport
import com.sentinel.intruderguard.domain.model.SecuritySettings
import com.sentinel.intruderguard.ui.components.CyberCard
import com.sentinel.intruderguard.ui.components.StatusPill
import com.sentinel.intruderguard.ui.theme.AlertRed
import com.sentinel.intruderguard.ui.theme.AlertRedMuted
import com.sentinel.intruderguard.ui.theme.CyberCyan
import com.sentinel.intruderguard.ui.theme.CyberCyanMuted
import com.sentinel.intruderguard.ui.theme.CyberSurfaceElevated
import com.sentinel.intruderguard.ui.theme.NeonGreen
import com.sentinel.intruderguard.ui.theme.NeonGreenMuted
import com.sentinel.intruderguard.ui.theme.TextPrimary
import com.sentinel.intruderguard.ui.theme.TextSecondary
import com.sentinel.intruderguard.ui.theme.VoidBackground
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: SecuritySettings,
    capabilityReport: CapabilityReport?,
    cloudBusy: Boolean,
    cloudConnectionReport: String?,
    statusBanner: String?,
    onDismissBanner: () -> Unit,
    onToggleMonitoring: (Boolean) -> Unit,
    onThresholdChange: (Int) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleNotifyOnFailure: (Boolean) -> Unit,
    onRetentionDaysChange: (Int) -> Unit,
    onToggleCloudBackupConsent: (Boolean) -> Unit,
    onTestSupabaseConnection: () -> Unit,
    onSyncPendingToSupabase: () -> Unit,
    onPurgeExpiredNow: () -> Unit,
    onWipeAllData: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenDeviceAdmin: () -> Unit,
    onOpenPrivacySecurity: () -> Unit,
    onBack: () -> Unit
) {
    var showWipeDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            snackbarHostState.showSnackbar(statusBanner)
            onDismissBanner()
        }
    }

    if (showWipeDialog) {
        AlertDialog(
            onDismissRequest = { showWipeDialog = false },
            title = { Text("Wipe All Local Evidence?") },
            text = { Text("This permanently deletes all Room incident logs and Keystore-encrypted evidence files from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onWipeAllData()
                        showWipeDialog = false
                    }
                ) { Text("Wipe All", color = AlertRed) }
            },
            dismissButton = {
                TextButton(onClick = { showWipeDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = VoidBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Security Settings", color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = VoidBackground)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Monitoring & Threshold
            CyberCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Monitoring", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Watch failed unlocks", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Switch(
                        checked = settings.monitoringEnabled,
                        onCheckedChange = onToggleMonitoring,
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidBackground, checkedTrackColor = NeonGreen)
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Attempt Threshold: ${settings.failedAttemptThreshold}",
                    style = MaterialTheme.typography.titleMedium,
                    color = CyberCyan
                )
                Slider(
                    value = settings.failedAttemptThreshold.toFloat(),
                    onValueChange = { onThresholdChange(it.roundToInt()) },
                    valueRange = 1f..10f,
                    steps = 8,
                    colors = SliderDefaults.colors(thumbColor = NeonGreen, activeTrackColor = NeonGreen)
                )
            }

            // Notification Preferences
            CyberCard {
                Text("Notifications", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Alert on Unlock", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    Switch(
                        checked = settings.notificationsEnabled,
                        onCheckedChange = onToggleNotifications,
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidBackground, checkedTrackColor = CyberCyan)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Alert if Camera Blocked", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    Switch(
                        checked = settings.notifyOnCaptureFailure,
                        onCheckedChange = onToggleNotifyOnFailure,
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidBackground, checkedTrackColor = CyberCyan)
                    )
                }
            }

            // Retention Policy
            CyberCard {
                Text("Auto-Delete Retention (${settings.retentionDays}d)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 14, 30, 90).forEach { days ->
                        FilterChip(
                            selected = settings.retentionDays == days,
                            onClick = { onRetentionDaysChange(days) },
                            label = { Text("${days}d") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonGreenMuted,
                                selectedLabelColor = NeonGreen,
                                containerColor = CyberSurfaceElevated,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onPurgeExpiredNow, modifier = Modifier.fillMaxWidth()) {
                    Text("Purge Expired Now", color = CyberCyan)
                }
            }

            // Opt-In Supabase Cloud Backup
            CyberCard(borderColor = if (settings.cloudBackupConsentEnabled) NeonGreen.copy(alpha = 0.45f) else CyberCyan.copy(alpha = 0.3f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = CyberCyan)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Supabase Cloud Backup", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Bucket: ${BuildConfig.SUPABASE_STORAGE_BUCKET}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    Switch(
                        checked = settings.cloudBackupConsentEnabled,
                        onCheckedChange = onToggleCloudBackupConsent,
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidBackground, checkedTrackColor = NeonGreen)
                    )
                }
                if (!cloudConnectionReport.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = cloudConnectionReport,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CyberCyan
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onTestSupabaseConnection,
                        enabled = !cloudBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Test", color = CyberCyan)
                    }
                    Button(
                        onClick = onSyncPendingToSupabase,
                        enabled = !cloudBusy && settings.cloudBackupConsentEnabled,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = VoidBackground),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Sync Now", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Device Admin & Permissions Shortcuts
            CyberCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = CyberCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("Device Admin", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    StatusPill(
                        text = if (capabilityReport?.isDeviceAdminActive == true) "ACTIVE" else "INACTIVE",
                        accentColor = if (capabilityReport?.isDeviceAdminActive == true) NeonGreen else AlertRed,
                        containerColor = if (capabilityReport?.isDeviceAdminActive == true) NeonGreenMuted else AlertRedMuted
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenDeviceAdmin, modifier = Modifier.weight(1f)) {
                        Text("Device Admin", color = TextPrimary)
                    }
                    OutlinedButton(onClick = onOpenPermissions, modifier = Modifier.weight(1f)) {
                        Text("Permissions", color = TextPrimary)
                    }
                }
            }

            Button(
                onClick = onOpenPrivacySecurity,
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyanMuted, contentColor = CyberCyan),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.PrivacyTip, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Privacy & Security", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { showWipeDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.DeleteForever, contentDescription = null, tint = AlertRed)
                Spacer(Modifier.width(8.dp))
                Text("Wipe All Data", color = AlertRed)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySecurityScreen(
    capabilityReport: CapabilityReport?,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = VoidBackground,
        topBar = {
            TopAppBar(
                title = { Text("Privacy & Security", color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = VoidBackground)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CyberCard(borderColor = NeonGreen.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = NeonGreen)
                    Spacer(Modifier.width(8.dp))
                    Text("Security Guarantees", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "• Zero PIN / password access\n" +
                        "• AES-256-GCM Keystore encryption\n" +
                        "• Private storage only (no gallery)\n" +
                        "• Opt-in cloud sync only",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            CyberCard(borderColor = CyberCyan.copy(alpha = 0.4f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = CyberCyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Platform Limits", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "• Android 8–10: Background FGS capture allowed\n" +
                        "• Android 11–16: Background camera restricted by OS\n" +
                        "• Always notifies owner on unlock",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            if (capabilityReport != null) {
                CyberCard {
                    Text("This Device Snapshot", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${capabilityReport.androidVersionName} (API ${capabilityReport.apiLevel})\n" +
                            "Device Admin Active: ${capabilityReport.isDeviceAdminActive}\n" +
                            "Camera Permission: ${capabilityReport.hasCameraPermission}\n" +
                            "Front Camera Available: ${capabilityReport.hasFrontCameraHardware}\n" +
                            "Background Camera Allowed: ${capabilityReport.backgroundCameraAllowedByOs}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
