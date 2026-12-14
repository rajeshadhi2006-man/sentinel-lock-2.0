package com.sentinel.intruderguard.platform.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sentinel.intruderguard.MainActivity
import com.sentinel.intruderguard.R
import com.sentinel.intruderguard.domain.model.CaptureStatus
import com.sentinel.intruderguard.domain.model.SecurityIncident
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SecurityNotificationManager(private val context: Context) {

    fun ensureChannelsCreated() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val alertChannel = NotificationChannel(
            CHANNEL_ALERTS_ID,
            context.getString(R.string.channel_alerts_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_alerts_desc)
            enableLights(true)
            enableVibration(true)
        }

        val serviceChannel = NotificationChannel(
            CHANNEL_SERVICE_ID,
            context.getString(R.string.channel_status_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_status_desc)
            setShowBadge(false)
        }

        manager.createNotificationChannel(alertChannel)
        manager.createNotificationChannel(serviceChannel)
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notifyOwnerOfPendingIncidents(incidents: List<SecurityIncident>) {
        if (incidents.isEmpty() || !hasNotificationPermission()) return
        ensureChannelsCreated()

        val formatter = SimpleDateFormat("MMM dd, yyyy • HH:mm:ss", Locale.getDefault())
        val notificationManager = NotificationManagerCompat.from(context)

        incidents.forEach { incident ->
            val timeText = formatter.format(Date(incident.occurredAtEpochMillis))
            val captureLine = when (incident.captureStatus) {
                CaptureStatus.CAPTURED_ENCRYPTED ->
                    "Encrypted front-camera evidence captured."
                CaptureStatus.BLOCKED_BY_BACKGROUND_POLICY ->
                    "Camera capture blocked by Android ${Build.VERSION.RELEASE} background policy."
                CaptureStatus.PERMISSION_DENIED ->
                    "Camera permission was not granted at incident time."
                CaptureStatus.NO_FRONT_CAMERA ->
                    "No front-facing camera hardware detected."
                CaptureStatus.CAMERA_DISABLED_BY_POLICY ->
                    "Camera is disabled by device policy."
                CaptureStatus.CAPTURE_FAILED ->
                    "Camera capture failed: ${incident.captureDetail}"
                CaptureStatus.NOT_ATTEMPTED ->
                    "Camera capture was not attempted."
            }

            val detailIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_INCIDENT_ID, incident.id)
            }

            val pendingIntent = PendingIntent.getActivity(
                context,
                incident.id.hashCode(),
                detailIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val actionLabel = if (incident.captureStatus.isSuccess) {
                "View Incident & Photo"
            } else {
                "Inspect Incident"
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle("Security Alert: ${incident.failedAttemptCount} Failed Unlock Attempts")
                .setContentText("$timeText — ${incident.captureStatus.label}")
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        "Time: $timeText\n" +
                            "Failed attempts: ${incident.failedAttemptCount}\n" +
                            "Status: ${incident.captureStatus.label}\n" +
                            captureLine
                    )
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .addAction(0, actionLabel, pendingIntent)
                .build()

            try {
                notificationManager.notify(incident.id.hashCode(), notification)
            } catch (_: SecurityException) {
                // Permission revoked concurrently; fail safely.
            }
        }
    }

    fun buildCameraServiceNotification(statusText: String): Notification {
        ensureChannelsCreated()
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disarmIntent = com.sentinel.intruderguard.platform.camera.IntruderCameraService.createDisarmSentryIntent(context)
        val disarmPendingIntent = PendingIntent.getService(
            context,
            101,
            disarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_SERVICE_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("SentinelLock Sentry Armed")
            .setContentText(statusText)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .addAction(0, "Disarm", disarmPendingIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ALERTS_ID = "sentinel_security_alerts"
        const val CHANNEL_SERVICE_ID = "sentinel_camera_service"
        const val SERVICE_NOTIFICATION_ID = 4102
        const val EXTRA_INCIDENT_ID = "extra_incident_id"
    }
}
