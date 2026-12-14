package com.sentinel.intruderguard.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sentinel.intruderguard.domain.model.IncidentStatus
import com.sentinel.intruderguard.domain.model.SecurityIncident
import com.sentinel.intruderguard.ui.components.CaptureStatusPill
import com.sentinel.intruderguard.ui.components.CyberCard
import com.sentinel.intruderguard.ui.components.EncryptedEvidenceImage
import com.sentinel.intruderguard.ui.components.StatusPill
import com.sentinel.intruderguard.ui.components.formatIncidentTimestamp
import com.sentinel.intruderguard.ui.theme.AlertRed
import com.sentinel.intruderguard.ui.theme.AlertRedMuted
import com.sentinel.intruderguard.ui.theme.CyberCyan
import com.sentinel.intruderguard.ui.theme.CyberCyanMuted
import com.sentinel.intruderguard.ui.theme.CyberSurfaceElevated
import com.sentinel.intruderguard.ui.theme.NeonGreen
import com.sentinel.intruderguard.ui.theme.NeonGreenMuted
import com.sentinel.intruderguard.ui.theme.TextMuted
import com.sentinel.intruderguard.ui.theme.TextPrimary
import com.sentinel.intruderguard.ui.theme.TextSecondary
import com.sentinel.intruderguard.ui.theme.VoidBackground

private enum class HistoryFilter(val label: String) {
    ALL("All"),
    CAPTURED("Photo Captured"),
    UNCAPTURED("Blocked / No Photo"),
    UNREVIEWED("Unreviewed")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IntrusionHistoryScreen(
    incidents: List<SecurityIncident>,
    statusBanner: String?,
    onDismissBanner: () -> Unit,
    onOpenIncident: (String) -> Unit,
    onMarkAllReviewed: () -> Unit,
    onBack: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }

    androidx.compose.runtime.LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            snackbarHostState.showSnackbar(statusBanner)
            onDismissBanner()
        }
    }

    val filtered = remember(incidents, selectedFilter) {
        when (selectedFilter) {
            HistoryFilter.ALL -> incidents
            HistoryFilter.CAPTURED -> incidents.filter { it.captureStatus.isSuccess }
            HistoryFilter.UNCAPTURED -> incidents.filter { !it.captureStatus.isSuccess }
            HistoryFilter.UNREVIEWED -> incidents.filter {
                it.incidentStatus == IncidentStatus.PENDING_NOTIFICATION ||
                    it.incidentStatus == IncidentStatus.NOTIFIED
            }
        }
    }

    Scaffold(
        containerColor = VoidBackground,
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Intrusion History", color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                actions = {
                    if (incidents.isNotEmpty()) {
                        IconButton(onClick = onMarkAllReviewed) {
                            Icon(Icons.Default.DoneAll, contentDescription = "Mark All Reviewed", tint = NeonGreen)
                        }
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
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(HistoryFilter.entries) { filter ->
                    val active = selectedFilter == filter
                    FilterChip(
                        selected = active,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberCyanMuted,
                            selectedLabelColor = CyberCyan,
                            containerColor = CyberSurfaceElevated,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("No Incidents", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { incident ->
                        CyberCard(
                            borderColor = if (incident.incidentStatus == IncidentStatus.NOTIFIED ||
                                incident.incidentStatus == IncidentStatus.PENDING_NOTIFICATION
                            ) AlertRed.copy(alpha = 0.5f) else CyberCyan.copy(alpha = 0.25f),
                            onClick = { onOpenIncident(incident.id) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(incident.id, style = MaterialTheme.typography.labelMedium, color = CyberCyan)
                                StatusPill(
                                    text = incident.incidentStatus.label.uppercase(),
                                    accentColor = if (incident.incidentStatus == IncidentStatus.REVIEWED ||
                                        incident.incidentStatus == IncidentStatus.DISMISSED
                                    ) NeonGreen else AlertRed,
                                    containerColor = if (incident.incidentStatus == IncidentStatus.REVIEWED ||
                                        incident.incidentStatus == IncidentStatus.DISMISSED
                                    ) NeonGreenMuted else AlertRedMuted
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "${incident.failedAttemptCount} Failed Attempts • ${formatIncidentTimestamp(incident.occurredAtEpochMillis)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(8.dp))
                            CaptureStatusPill(status = incident.captureStatus)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = incident.captureDetail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncidentDetailsScreen(
    incident: SecurityIncident?,
    cloudBusy: Boolean,
    statusBanner: String?,
    onDismissBanner: () -> Unit,
    onUploadToSupabase: () -> Unit,
    onMarkStatus: (IncidentStatus) -> Unit,
    onDeleteIncident: () -> Unit,
    onBack: () -> Unit,
    loadBitmap: suspend (String?) -> Bitmap?
) {
    val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
    androidx.compose.runtime.LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            snackbarHostState.showSnackbar(statusBanner)
            onDismissBanner()
        }
    }

    Scaffold(
        containerColor = VoidBackground,
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(incident?.id ?: "Incident Details", color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = VoidBackground)
            )
        }
    ) { padding ->
        if (incident == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Incident record not found.", color = TextSecondary)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (incident.photoFilePath != null) {
                EncryptedEvidenceImage(
                    photoFilePath = incident.photoFilePath,
                    loadBitmap = loadBitmap,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                )
            }

            CyberCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Telemetry", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    StatusPill(
                        text = incident.incidentStatus.label.uppercase(),
                        accentColor = if (incident.incidentStatus == IncidentStatus.REVIEWED ||
                            incident.incidentStatus == IncidentStatus.DISMISSED
                        ) NeonGreen else AlertRed,
                        containerColor = if (incident.incidentStatus == IncidentStatus.REVIEWED ||
                            incident.incidentStatus == IncidentStatus.DISMISSED
                        ) NeonGreenMuted else AlertRedMuted
                    )
                }
                Spacer(Modifier.height(8.dp))
                CaptureStatusPill(status = incident.captureStatus)
                Spacer(Modifier.height(12.dp))
                DetailKeyValue("Incident ID", incident.id)
                DetailKeyValue("Occurred At", formatIncidentTimestamp(incident.occurredAtEpochMillis))
                DetailKeyValue("Failed Attempts", incident.failedAttemptCount.toString())
                DetailKeyValue("Incident Status", incident.incidentStatus.label)
                DetailKeyValue("Trigger Source", incident.triggerSource)
                DetailKeyValue("Android API Level", "API ${incident.androidApiLevel}")
                DetailKeyValue("Encryption", if (incident.isEncrypted) "AES-256-GCM (Android Keystore)" else "No image stored")
                DetailKeyValue("Private Path", incident.photoFilePath ?: "None")
                DetailKeyValue("Supabase Sync", incident.cloudSyncStatus.label)
                if (!incident.cloudStoragePath.isNullOrBlank()) {
                    DetailKeyValue("Supabase Object", incident.cloudStoragePath)
                }
            }

            CyberCard {
                Text("Capture Diagnostic Log", style = MaterialTheme.typography.titleMedium, color = CyberCyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = incident.captureDetail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                if (!incident.cloudSyncDetail.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text("Cloud Sync Log", style = MaterialTheme.typography.titleMedium, color = NeonGreen)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = incident.cloudSyncDetail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            OutlinedButton(
                onClick = onUploadToSupabase,
                enabled = !cloudBusy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CloudUpload, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (cloudBusy) "Uploading to Supabase…" else "Upload Photo & Log to Supabase",
                    color = CyberCyan
                )
            }

            val isAlreadyReviewed = incident.incidentStatus == IncidentStatus.REVIEWED
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onMarkStatus(IncidentStatus.REVIEWED) },
                    enabled = !isAlreadyReviewed,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonGreen,
                        contentColor = VoidBackground,
                        disabledContainerColor = NeonGreenMuted,
                        disabledContentColor = NeonGreen
                    ),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isAlreadyReviewed) "Reviewed" else "Mark Reviewed",
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = {
                        onDeleteIncident()
                        onBack()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = AlertRed, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete", color = AlertRed)
                }
            }
        }
    }
}

@Composable
private fun DetailKeyValue(key: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(key.uppercase(), style = MaterialTheme.typography.labelMedium, color = TextMuted)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
    }
}
