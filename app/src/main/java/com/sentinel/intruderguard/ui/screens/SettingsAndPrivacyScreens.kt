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
                        Text("Intruder Monitoring", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Track failed lock-screen attempts", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Switch(
                        checked = settings.monitoringEnabled,
                        onCheckedChange = onToggleMonitoring,
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidBackground, checkedTrackColor = NeonGreen)
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Failed-Attempt Threshold: ${settings.failedAttemptThreshold}",
                    style = MaterialTheme.typography.titleMedium,
                    color = CyberCyan
                )
                Text(
                    text = "Trigger an incident after this many consecutive failed unlocks (default 3).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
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
                Text("Owner Notifications", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Post-Unlock Alerts", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Text("Notify after your next successful unlock", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Notify When Camera Blocked/Failed", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Text("Always alert even without a captured photo", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                    Switch(
                        checked = settings.notifyOnCaptureFailure,
                        onCheckedChange = onToggleNotifyOnFailure,
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidBackground, checkedTrackColor = CyberCyan)
                    )
                }
            }

            // Retention Policy
            CyberCard {
                Text("Encrypted Evidence Retention", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    text = "WorkManager automatically purges incidents & encrypted photos older than ${settings.retentionDays} days.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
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
                    Text("Run Retention Cleanup Now", color = CyberCyan)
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
                            Text("Supabase Cloud Evidence Backup", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Explicit consent required before upload", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    Switch(
                        checked = settings.cloudBackupConsentEnabled,
                        onCheckedChange = onToggleCloudBackupConsent,
                        colors = SwitchDefaults.colors(checkedThumbColor = VoidBackground, checkedTrackColor = NeonGreen)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Project: ${BuildConfig.SUPABASE_URL}\n" +
                        "Storage bucket: ${BuildConfig.SUPABASE_STORAGE_BUCKET} • Table: ${BuildConfig.SUPABASE_INCIDENTS_TABLE}\n" +
                        "When enabled, SentinelLock uploads captured intruder JPEGs and incident metadata via WorkManager when online. No PIN/password is ever collected.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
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
                        Text("Test Connection", color = CyberCyan)
                    }
                    Button(
                        onClick = onSyncPendingToSupabase,
                        enabled = !cloudBusy && settings.cloudBackupConsentEnabled,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = VoidBackground),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Sync Pending", fontWeight = FontWeight.Bold)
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
                        Text("Device Administrator", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    StatusPill(
                        text = if (capabilityReport?.isDeviceAdminActive == true) "ACTIVE" else "INACTIVE",
                        accentColor = if (capabilityReport?.isDeviceAdminActive == true) NeonGreen else AlertRed,
                        containerColor = if (capabilityReport?.isDeviceAdminActive == true) NeonGreenMuted else AlertRedMuted
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Manage activation, deactivation, and uninstall instructions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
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
                Text("Privacy, Security & Platform Limitations", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { showWipeDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.DeleteForever, contentDescription = null, tint = AlertRed)
                Spacer(Modifier.width(8.dp))
                Text("Wipe All Local Incidents & Evidence", color = AlertRed)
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
                    Text("Zero-Credential & Consent-Gated Cloud Architecture", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "• SentinelLock NEVER reads, logs, or stores your PIN, password, or pattern.\n" +
                        "• Evidence photos are encrypted with AES-256-GCM using hardware-backed Android Keystore keys and saved exclusively in private app storage (filesDir/evidence/).\n" +
                        "• Network access (INTERNET) is used ONLY when you explicitly opt into Supabase Cloud Evidence Backup in Settings or tap Upload on an incident.\n" +
                        "• Android cloud backup (allowBackup) is explicitly disabled.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            CyberCard(borderColor = CyberCyan.copy(alpha = 0.4f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = CyberCyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Android Platform Capability Matrix", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "• Standard Devices (Android 8.0–10 / API 26–29): DeviceAdminReceiver watch-login detects failed PIN/password/pattern attempts and may start a camera foreground service if permitted by OEM.\n" +
                        "• Standard Devices (Android 11–16 / API 30–36): Android enforces strict 'while-in-use' permission rules. Starting a camera foreground service from a background BroadcastReceiver (including DeviceAdminReceiver) is blocked by the OS unless an active foreground UI or Device Owner exemption exists.\n" +
                        "• Compliant Fallback: Whenever the OS blocks background capture, SentinelLock records the exact platform restriction in Room and notifies you upon your next unlock.",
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
