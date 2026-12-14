package com.sentinel.intruderguard.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sentinel.intruderguard.domain.model.SecuritySettings
import com.sentinel.intruderguard.domain.model.UnlockAttemptState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sentinelDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sentinel_security_prefs"
)

class SecurityPreferencesStore(private val context: Context) {

    private object Keys {
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val FAILED_THRESHOLD = intPreferencesKey("failed_attempt_threshold")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFY_ON_CAPTURE_FAILURE = booleanPreferencesKey("notify_on_capture_failure")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val CLOUD_BACKUP_CONSENT = booleanPreferencesKey("cloud_backup_consent")
        val LIVE_SENTRY_ENABLED = booleanPreferencesKey("live_sentry_enabled")

        val CONSECUTIVE_FAILURES = intPreferencesKey("consecutive_failures")
        val LAST_FAILED_AT = longPreferencesKey("last_failed_at")
        val LAST_SUCCEEDED_AT = longPreferencesKey("last_succeeded_at")
    }

    val settingsFlow: Flow<SecuritySettings> = context.sentinelDataStore.data.map { prefs ->
        SecuritySettings(
            monitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: true,
            failedAttemptThreshold = (prefs[Keys.FAILED_THRESHOLD] ?: 3).coerceIn(1, 10),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            notifyOnCaptureFailure = prefs[Keys.NOTIFY_ON_CAPTURE_FAILURE] ?: true,
            retentionDays = prefs[Keys.RETENTION_DAYS] ?: 30,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            cloudBackupConsentEnabled = prefs[Keys.CLOUD_BACKUP_CONSENT] ?: false,
            liveSentryEnabled = prefs[Keys.LIVE_SENTRY_ENABLED] ?: true
        )
    }

    val unlockAttemptStateFlow: Flow<UnlockAttemptState> = context.sentinelDataStore.data.map { prefs ->
        UnlockAttemptState(
            consecutiveFailures = prefs[Keys.CONSECUTIVE_FAILURES] ?: 0,
            lastFailedAtEpochMillis = prefs[Keys.LAST_FAILED_AT] ?: 0L,
            lastSucceededAtEpochMillis = prefs[Keys.LAST_SUCCEEDED_AT] ?: 0L
        )
    }

    suspend fun getSettings(): SecuritySettings = settingsFlow.first()

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.sentinelDataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    suspend fun setFailedAttemptThreshold(threshold: Int) {
        context.sentinelDataStore.edit {
            it[Keys.FAILED_THRESHOLD] = threshold.coerceIn(1, 10)
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.sentinelDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setNotifyOnCaptureFailure(enabled: Boolean) {
        context.sentinelDataStore.edit { it[Keys.NOTIFY_ON_CAPTURE_FAILURE] = enabled }
    }

    suspend fun setRetentionDays(days: Int) {
        context.sentinelDataStore.edit { it[Keys.RETENTION_DAYS] = days.coerceAtLeast(1) }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.sentinelDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setCloudBackupConsentEnabled(enabled: Boolean) {
        context.sentinelDataStore.edit { it[Keys.CLOUD_BACKUP_CONSENT] = enabled }
    }

    suspend fun setLiveSentryEnabled(enabled: Boolean) {
        context.sentinelDataStore.edit { it[Keys.LIVE_SENTRY_ENABLED] = enabled }
    }

    suspend fun getUnlockAttemptState(): UnlockAttemptState = unlockAttemptStateFlow.first()

    suspend fun recordFailedAttempt(timestampMillis: Long, systemReportedFailures: Int? = null): Int {
        var updatedCount = 0
        context.sentinelDataStore.edit { prefs ->
            val current = prefs[Keys.CONSECUTIVE_FAILURES] ?: 0
            val incremented = current + 1
            // Align with system counter when DevicePolicyManager reports a higher active count
            updatedCount = if (systemReportedFailures != null && systemReportedFailures > incremented) {
                systemReportedFailures
            } else {
                incremented
            }
            prefs[Keys.CONSECUTIVE_FAILURES] = updatedCount
            prefs[Keys.LAST_FAILED_AT] = timestampMillis
        }
        return updatedCount
    }

    suspend fun resetFailedAttempts(timestampMillis: Long) {
        context.sentinelDataStore.edit { prefs ->
            prefs[Keys.CONSECUTIVE_FAILURES] = 0
            prefs[Keys.LAST_SUCCEEDED_AT] = timestampMillis
        }
    }
}
