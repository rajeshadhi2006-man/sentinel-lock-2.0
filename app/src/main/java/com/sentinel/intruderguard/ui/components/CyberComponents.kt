package com.sentinel.intruderguard.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sentinel.intruderguard.domain.model.CaptureStatus
import com.sentinel.intruderguard.domain.model.SecurityIncident
import com.sentinel.intruderguard.ui.theme.AlertRed
import com.sentinel.intruderguard.ui.theme.AlertRedMuted
import com.sentinel.intruderguard.ui.theme.AmberWarn
import com.sentinel.intruderguard.ui.theme.AmberWarnMuted
import com.sentinel.intruderguard.ui.theme.CyberBorder
import com.sentinel.intruderguard.ui.theme.CyberCyan
import com.sentinel.intruderguard.ui.theme.CyberCyanMuted
import com.sentinel.intruderguard.ui.theme.CyberSurface
import com.sentinel.intruderguard.ui.theme.CyberSurfaceElevated
import com.sentinel.intruderguard.ui.theme.NeonGreen
import com.sentinel.intruderguard.ui.theme.NeonGreenMuted
import com.sentinel.intruderguard.ui.theme.TextMuted
import com.sentinel.intruderguard.ui.theme.TextPrimary
import com.sentinel.intruderguard.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun CyberCard(
    modifier: Modifier = Modifier,
    borderColor: Color = CyberBorder,
    containerColor: Color = CyberSurface,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val clickModifier = if (onClick != null) {
        modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)
    } else {
        modifier
    }

    Card(
        modifier = clickModifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CaptureStatusPill(status: CaptureStatus, modifier: Modifier = Modifier) {
    val (accent, bg) = when (status) {
        CaptureStatus.CAPTURED_ENCRYPTED -> NeonGreen to NeonGreenMuted
        CaptureStatus.BLOCKED_BY_BACKGROUND_POLICY -> AmberWarn to AmberWarnMuted
        CaptureStatus.PERMISSION_DENIED,
        CaptureStatus.CAMERA_DISABLED_BY_POLICY,
        CaptureStatus.CAPTURE_FAILED -> AlertRed to AlertRedMuted
        CaptureStatus.NO_FRONT_CAMERA,
        CaptureStatus.NOT_ATTEMPTED -> CyberCyan to CyberCyanMuted
    }
    StatusPill(text = status.label.uppercase(), accentColor = accent, containerColor = bg, modifier = modifier)
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
        if (actionText != null && onActionClick != null) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelMedium,
                color = CyberCyan,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun CapabilityStatusRow(
    title: String,
    detail: String,
    isHealthy: Boolean,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CyberSurfaceElevated)
            .border(1.dp, if (isHealthy) NeonGreen.copy(alpha = 0.25f) else AmberWarn.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (isHealthy) NeonGreenMuted else AmberWarnMuted),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isHealthy) NeonGreen else AmberWarn,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Icon(
            imageVector = if (isHealthy) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = if (isHealthy) NeonGreen else AmberWarn,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun EncryptedEvidenceImage(
    photoFilePath: String?,
    loadBitmap: suspend (String?) -> Bitmap?,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = photoFilePath) {
        value = loadBitmap(photoFilePath)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CyberSurfaceElevated)
            .border(1.dp, CyberBorder, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = "Encrypted intruder evidence",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = NeonGreen,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text("AES-256", style = MaterialTheme.typography.labelMedium, color = NeonGreen)
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.NoPhotography,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (photoFilePath == null) "No Photo" else "Decrypting…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
fun IntrusionTimelineChart(
    incidents: List<SecurityIncident>,
    modifier: Modifier = Modifier
) {
    val buckets = buildLastSevenDayBuckets(incidents)
    val maxCount = (buckets.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)

    CyberCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("7-Day Intrusion Telemetry", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("Daily security trigger events", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            StatusPill(
                text = "${incidents.size} TOTAL",
                accentColor = CyberCyan,
                containerColor = CyberCyanMuted
            )
        }
        Spacer(Modifier.height(16.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            val barCount = buckets.size
            val slotWidth = size.width / barCount
            val barWidth = slotWidth * 0.48f
            val chartBottom = size.height - 8.dp.toPx()
            val chartTop = 10.dp.toPx()
            val usableHeight = (chartBottom - chartTop).coerceAtLeast(1f)

            // Baseline grid line
            drawLine(
                color = CyberBorder,
                start = Offset(0f, chartBottom),
                end = Offset(size.width, chartBottom),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = CyberBorder.copy(alpha = 0.5f),
                start = Offset(0f, chartTop + usableHeight / 2f),
                end = Offset(size.width, chartTop + usableHeight / 2f),
                strokeWidth = 1.dp.toPx()
            )

            buckets.forEachIndexed { index, (_, count) ->
                val x = index * slotWidth + (slotWidth - barWidth) / 2f
                val ratio = count.toFloat() / maxCount.toFloat()
                val barHeight = if (count > 0) (usableHeight * ratio).coerceAtLeast(10.dp.toPx()) else 4.dp.toPx()
                val topY = chartBottom - barHeight

                val brush = if (count > 0) {
                    Brush.verticalGradient(listOf(AlertRed, CyberCyan))
                } else {
                    Brush.verticalGradient(listOf(CyberBorder, CyberBorder))
                }

                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(x, topY),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            buckets.forEach { (label, count) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (count > 0) AlertRed else TextMuted,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

private fun buildLastSevenDayBuckets(incidents: List<SecurityIncident>): List<Pair<String, Int>> {
    val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    val days = (6 downTo 0).map { offset ->
        val dayCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
        val start = dayCal.timeInMillis
        val end = start + 86_400_000L
        val count = incidents.count { it.occurredAtEpochMillis in start until end }
        dayFormat.format(Date(start)).uppercase(Locale.getDefault()) to count
    }
    return days
}

fun formatIncidentTimestamp(epochMillis: Long): String {
    if (epochMillis <= 0L) return "Never"
    val formatter = SimpleDateFormat("MMM dd, yyyy • HH:mm:ss", Locale.getDefault())
    return formatter.format(Date(epochMillis))
}
