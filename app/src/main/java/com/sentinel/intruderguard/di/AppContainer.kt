package com.sentinel.intruderguard.di

import android.content.Context
import com.sentinel.intruderguard.data.local.db.SentinelDatabase
import com.sentinel.intruderguard.data.local.prefs.SecurityPreferencesStore
import com.sentinel.intruderguard.data.remote.CloudEvidenceClient
import com.sentinel.intruderguard.data.remote.SupabaseClient
import com.sentinel.intruderguard.data.repository.IncidentRepositoryImpl
import com.sentinel.intruderguard.data.repository.SettingsRepositoryImpl
import com.sentinel.intruderguard.data.security.EvidenceFileStore
import com.sentinel.intruderguard.data.security.KeystoreCryptoManager
import com.sentinel.intruderguard.domain.repository.IncidentRepository
import com.sentinel.intruderguard.domain.repository.SettingsRepository
import com.sentinel.intruderguard.domain.usecase.HandleFailedUnlockUseCase
import com.sentinel.intruderguard.domain.usecase.HandleSuccessfulUnlockUseCase
import com.sentinel.intruderguard.domain.usecase.PurgeExpiredEvidenceUseCase
import com.sentinel.intruderguard.domain.usecase.SyncIncidentsToSupabaseUseCase
import com.sentinel.intruderguard.platform.admin.DeviceAdminHelper
import com.sentinel.intruderguard.platform.camera.CameraEligibilityChecker
import com.sentinel.intruderguard.platform.camera.FrontCameraCaptureEngine
import com.sentinel.intruderguard.platform.camera.IntruderCaptureCoordinator
import com.sentinel.intruderguard.platform.notification.SecurityNotificationManager
import com.sentinel.intruderguard.platform.worker.SecurityWorkScheduler

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val database by lazy { SentinelDatabase.getInstance(appContext) }
    private val cryptoManager by lazy { KeystoreCryptoManager() }
    val evidenceFileStore by lazy { EvidenceFileStore(appContext, cryptoManager) }
    private val preferencesStore by lazy { SecurityPreferencesStore(appContext) }

    val incidentRepository: IncidentRepository by lazy {
        IncidentRepositoryImpl(database.incidentDao(), evidenceFileStore)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(preferencesStore)
    }

    val deviceAdminHelper by lazy { DeviceAdminHelper(appContext) }
    val securityNotificationManager by lazy { SecurityNotificationManager(appContext) }

    val cameraEligibilityChecker by lazy {
        CameraEligibilityChecker(
            context = appContext,
            deviceAdminHelper = deviceAdminHelper,
            notificationManager = securityNotificationManager
        )
    }

    val frontCameraCaptureEngine by lazy {
        FrontCameraCaptureEngine(appContext, evidenceFileStore)
    }

    val workScheduler by lazy { SecurityWorkScheduler(appContext) }

    val cloudEvidenceClient: CloudEvidenceClient by lazy { SupabaseClient() }

    val syncIncidentsToSupabaseUseCase by lazy {
        SyncIncidentsToSupabaseUseCase(
            incidentRepository = incidentRepository,
            settingsRepository = settingsRepository,
            cloudClient = cloudEvidenceClient
        )
    }

    val intruderCaptureCoordinator by lazy {
        IntruderCaptureCoordinator(
            context = appContext,
            eligibilityChecker = cameraEligibilityChecker,
            frontCameraCaptureEngine = frontCameraCaptureEngine,
            incidentRepository = incidentRepository,
            settingsRepository = settingsRepository,
            workScheduler = workScheduler
        )
    }

    val handleFailedUnlockUseCase by lazy {
        HandleFailedUnlockUseCase(incidentRepository, settingsRepository)
    }

    val handleSuccessfulUnlockUseCase by lazy {
        HandleSuccessfulUnlockUseCase(incidentRepository, settingsRepository)
    }

    val purgeExpiredEvidenceUseCase by lazy {
        PurgeExpiredEvidenceUseCase(incidentRepository, settingsRepository)
    }
}
