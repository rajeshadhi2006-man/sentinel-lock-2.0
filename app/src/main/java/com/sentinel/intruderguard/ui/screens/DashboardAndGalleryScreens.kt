package com.sentinel.intruderguard.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sentinel.intruderguard.domain.model.IncidentStatus
import com.sentinel.intruderguard.ui.components.CapabilityStatusRow
import com.sentinel.intruderguard.ui.components.CaptureStatusPill
import com.sentinel.intruderguard.ui.components.CyberCard
import com.sentinel.intruderguard.ui.components.EncryptedEvidenceImage
import com.sentinel.intruderguard.ui.components.IntrusionTimelineChart
import com.sentinel.intruderguard.ui.components.SectionHeader
import com.sentinel.intruderguard.ui.components.StatusPill
import com.sentinel.intruderguard.ui.components.formatIncidentTimestamp
import com.sentinel.intruderguard.ui.theme.AlertRed
import com.sentinel.intruderguard.ui.theme.AlertRedMuted
import com.sentinel.intruderguard.ui.theme.AmberWarn
import com.sentinel.intruderguard.ui.theme.AmberWarnMuted
import com.sentinel.intruderguard.ui.theme.CyberBorder
import com.sentinel.intruderguard.ui.theme.CyberCyan
import com.sentinel.intruderguard.ui.theme.CyberCyanMuted
import com.sentinel.intruderguard.ui.theme.CyberSurface
import com.sentinel.intruderguard.ui.theme.NeonGreen
import com.sentinel.intruderguard.ui.theme.NeonGreenMuted
import com.sentinel.intruderguard.ui.theme.TextMuted
import com.sentinel.intruderguard.ui.theme.TextPrimary
import com.sentinel.intruderguard.ui.theme.TextSecondary
import com.sentinel.intruderguard.ui.theme.VoidBackground
import com.sentinel.intruderguard.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    uiState: MainUiState,
    onToggleMonitoring: (Boolean) -> Unit,
    onToggleLiveSentry: (Boolean) -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenDeviceAdmin: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenIncident: (String) -> Unit,
    onRunForegroundDiagnostic: () -> Unit,
    onDismissBanner: () -> Unit,
    loadBitmap: suspend (String?) -> Bitmap?
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val capability = uiState.capabilityReport
    val isMonitoringArmed = uiState.settings.monitoringEnabled && (capability?.isDeviceAdminActive == true)

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onDismissBanner()
        }
    }

    Scaffold(
        containerColor = VoidBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("SENTINELLOCK", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(
                            text = if (isMonitoringArmed) "INTRUDER MONITOR ARMED" else "SETUP OR MONITORING PAUSED",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isMonitoringArmed) NeonGreen else AmberWarn
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = CyberCyan)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = VoidBackground)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Security Posture Card
            item {
                val heroBorder = when {
                    !uiState.settings.monitoringEnabled -> CyberBorder
                    capability?.isDeviceAdminActive != true -> AlertRed
                    else -> NeonGreen.copy(alpha = 0.6f)
                }
                CyberCard(
                    borderColor = heroBorder,
                    containerColor = CyberSurface
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            if (isMonitoringArmed) listOf(NeonGreenMuted, CyberCyanMuted)
                                            else listOf(AlertRedMuted, CyberCyanMuted)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isMonitoringArmed) Icons.Default.Shield else Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = if (isMonitoringArmed) NeonGreen else AlertRed,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (isMonitoringArmed) "Active Lock Watch" else "Attention Required",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Threshold: ${uiState.settings.failedAttemptThreshold} failed unlocks • Current streak: ${uiState.unlockState.consecutiveFailures}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = uiState.settings.monitoringEnabled,
                            onCheckedChange = onToggleMonitoring,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBackground,
                                checkedTrackColor = NeonGreen
                            )
                        )
                    }

                    if (capability != null && !capability.isCoreMonitoringReady) {
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!capability.isDeviceAdminActive) {
                                Button(
                                    onClick = onOpenDeviceAdmin,
                                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed, contentColor = TextPrimary),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Enable Device Admin")
                                }
                            }
                            if (!capability.hasNotificationPermission || !capability.hasCameraPermission) {
                                OutlinedButton(
                                    onClick = onOpenPermissions,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Fix Permissions", color = CyberCyan)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onToggleLiveSentry(!uiState.isSentryArmed) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.isSentryArmed) AlertRed else CyberCyan,
                            contentColor = if (uiState.isSentryArmed) TextPrimary else VoidBackground
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraFront,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (uiState.isSentryArmed) {
                                "Disarm Live Lock-Screen Sentry"
                            } else {
                                "Arm Live Lock-Screen Sentry"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // KPI Telemetry Row
            item {
                val pendingCount = uiState.incidents.count {
                    it.incidentStatus == IncidentStatus.PENDING_NOTIFICATION ||
                        it.incidentStatus == IncidentStatus.NOTIFIED
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiStatCard(
                        label = "TOTAL EVENTS",
                        value = uiState.totalIncidents.toString(),
                        accent = CyberCyan,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenHistory
                    )
                    KpiStatCard(
                        label = "VAULT PHOTOS",
                        value = uiState.capturedIncidents.size.toString(),
                        accent = NeonGreen,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenGallery
                    )
                    KpiStatCard(
                        label = "UNREVIEWED",
                        value = pendingCount.toString(),
                        accent = if (pendingCount > 0) AlertRed else TextSecondary,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenHistory
                    )
                }
            }

            // 7-Day Intrusion Activity Chart
            item {
                IntrusionTimelineChart(incidents = uiState.incidents)
            }

            // Latest Incident Card
            item {
                SectionHeader(
                    title = "Latest Intrusion Event",
                    actionText = "FULL HISTORY",
                    onActionClick = onOpenHistory
                )
                Spacer(Modifier.height(8.dp))
                val latest = uiState.latestIncident
                if (latest == null) {
                    CyberCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = NeonGreen)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("No Unauthorized Attempts Recorded", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    "Real lock-screen failures reaching your threshold will appear here automatically.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                } else {
                    CyberCard(
                        borderColor = AlertRed.copy(alpha = 0.45f),
                        onClick = { onOpenIncident(latest.id) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(latest.id, style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                            CaptureStatusPill(status = latest.captureStatus)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${latest.failedAttemptCount} Failed Unlock Attempts",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = formatIncidentTimestamp(latest.occurredAtEpochMillis),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = latest.captureDetail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Recent Encrypted Photos Strip
            item {
                SectionHeader(
                    title = "Encrypted Evidence Vault",
                    subtitle = "AES-256-GCM private app storage",
                    actionText = "OPEN VAULT",
                    onActionClick = onOpenGallery
                )
                Spacer(Modifier.height(8.dp))
                if (uiState.capturedIncidents.isEmpty()) {
                    CyberCard {
                        Text(
                            text = "No captured photographs yet. Photographs are only stored when CameraX succeeds on an eligible OS/foreground state.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(uiState.capturedIncidents.take(8), key = { it.id }) { incident ->
                            EncryptedEvidenceImage(
                                photoFilePath = incident.photoFilePath,
                                loadBitmap = loadBitmap,
                                modifier = Modifier
                                    .size(110.dp)
                                    .clickable { onOpenIncident(incident.id) }
                            )
                        }
                    }
                }
            }

            // CameraX Foreground Verification & Capabilities
            item {
                SectionHeader(
                    title = "Platform Diagnostics & Capabilities",
                    subtitle = "Verified live against Android ${capability?.androidVersionName ?: ""}"
                )
                Spacer(Modifier.height(8.dp))
                if (capability != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CapabilityStatusRow(
                            title = "Device Administrator",
                            detail = if (capability.isDeviceAdminActive) "Watch-login listener active" else "Tap setup to enable watch-login detection",
                            isHealthy = capability.isDeviceAdminActive,
                            icon = Icons.Default.AdminPanelSettings,
                            modifier = Modifier.clickable(onClick = onOpenDeviceAdmin)
                        )
                        CapabilityStatusRow(
                            title = "CameraX & Permissions",
                            detail = when {
                                !capability.hasCameraPermission -> "Camera permission denied"
                                !capability.hasFrontCameraHardware -> "No front camera hardware"
                                capability.isCameraDisabledByPolicy -> "Camera disabled by policy"
                                capability.backgroundCameraAllowedByOs -> "Foreground & background capture eligible"
                                else -> "Foreground capture ready; background capture restricted on ${capability.androidVersionName}"
                            },
                            isHealthy = capability.isForegroundCameraReady,
                            icon = Icons.Default.CameraFront,
                            modifier = Modifier.clickable(onClick = onOpenPermissions)
                        )
                        CapabilityStatusRow(
                            title = "Notification Channel",
                            detail = if (capability.hasNotificationPermission) "Post-unlock alerts ready" else "Notification permission missing",
                            isHealthy = capability.hasNotificationPermission,
                            icon = Icons.Default.Notifications,
                            modifier = Modifier.clickable(onClick = onOpenPermissions)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onRunForegroundDiagnostic,
                    enabled = !uiState.diagnosticBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = VoidBackground),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (uiState.diagnosticBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = VoidBackground,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Running Real CameraX Capture…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.CameraFront, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Run Foreground CameraX Diagnostic", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Quick Navigation Footer
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onOpenHistory, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.History, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("History", color = TextPrimary)
                    }
                    OutlinedButton(onClick = onOpenGallery, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Vault", color = TextPrimary)
                    }
                    OutlinedButton(onClick = onOpenSettings, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Policy, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Settings", color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiStatCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    CyberCard(
        modifier = modifier,
        borderColor = accent.copy(alpha = 0.35f),
        onClick = onClick
    ) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = accent)
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CapturedImagesScreen(
    uiState: MainUiState,
    onOpenIncident: (String) -> Unit,
    onDeleteIncident: (String) -> Unit,
    onBack: () -> Unit,
    loadBitmap: suspend (String?) -> Bitmap?
) {
    Scaffold(
        containerColor = VoidBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Encrypted Vault", color = TextPrimary)
                        Text(
                            "${uiState.capturedIncidents.size} Keystore-encrypted evidence file(s)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = VoidBackground)
            )
        }
    ) { padding ->
        if (uiState.capturedIncidents.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Encrypted Vault is Empty", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Only genuine encrypted front-camera captures are shown here. Nothing is ever saved to your public photo gallery.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(uiState.capturedIncidents, key = { it.id }) { incident ->
                    CyberCard(onClick = { onOpenIncident(incident.id) }) {
                        EncryptedEvidenceImage(
                            photoFilePath = incident.photoFilePath,
                            loadBitmap = loadBitmap,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(incident.id, style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                                Text(
                                    formatIncidentTimestamp(incident.occurredAtEpochMillis),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onDeleteIncident(incident.id) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = AlertRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
