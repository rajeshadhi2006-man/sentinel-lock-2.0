package com.sentinel.intruderguard.ui.navigation

import android.content.Intent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sentinel.intruderguard.ui.screens.CapturedImagesScreen
import com.sentinel.intruderguard.ui.screens.DeviceAdminSetupScreen
import com.sentinel.intruderguard.ui.screens.HomeDashboardScreen
import com.sentinel.intruderguard.ui.screens.IncidentDetailsScreen
import com.sentinel.intruderguard.ui.screens.IntrusionHistoryScreen
import com.sentinel.intruderguard.ui.screens.OnboardingScreen
import com.sentinel.intruderguard.ui.screens.PermissionSetupScreen
import com.sentinel.intruderguard.ui.screens.PrivacySecurityScreen
import com.sentinel.intruderguard.ui.screens.SettingsScreen
import com.sentinel.intruderguard.ui.screens.SplashScreen
import com.sentinel.intruderguard.ui.viewmodel.SentinelViewModel

@Composable
fun SentinelNavGraph(
    viewModel: SentinelViewModel,
    activateAdminIntent: Intent,
    initialIncidentId: String?,
    onClearInitialIncident: () -> Unit
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(initialIncidentId) {
        if (!initialIncidentId.isNullOrBlank()) {
            navController.navigate(Screen.HomeDashboard.route) {
                popUpTo(0) { inclusive = true }
            }
            navController.navigate(Screen.IncidentDetails.createRoute(initialIncidentId))
            onClearInitialIncident()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route,
        enterTransition = { fadeIn() },
        exitTransition = { fadeOut() }
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(
                onboardingCompleted = uiState.settings.onboardingCompleted,
                onNavigateNext = { target ->
                    val route = if (target == "home") Screen.HomeDashboard.route else Screen.Onboarding.route
                    navController.navigate(route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                onFinishOnboarding = {
                    viewModel.completeOnboarding()
                    navController.navigate(Screen.PermissionSetup.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.PermissionSetup.route) {
            PermissionSetupScreen(
                capabilityReport = uiState.capabilityReport,
                onRefreshCapabilities = viewModel::refreshCapabilities,
                onContinueToDeviceAdmin = {
                    navController.navigate(Screen.DeviceAdminSetup.route)
                },
                onBack = if (navController.previousBackStackEntry != null) {
                    { navController.popBackStack() }
                } else null
            )
        }

        composable(Screen.DeviceAdminSetup.route) {
            DeviceAdminSetupScreen(
                capabilityReport = uiState.capabilityReport,
                activateAdminIntent = activateAdminIntent,
                onRefreshCapabilities = viewModel::refreshCapabilities,
                onDeactivateAdmin = viewModel::deactivateDeviceAdmin,
                onContinueToDashboard = {
                    navController.navigate(Screen.HomeDashboard.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onBack = if (navController.previousBackStackEntry != null) {
                    { navController.popBackStack() }
                } else null
            )
        }

        composable(Screen.HomeDashboard.route) {
            val context = androidx.compose.ui.platform.LocalContext.current
            HomeDashboardScreen(
                uiState = uiState,
                onToggleMonitoring = viewModel::setMonitoringEnabled,
                onToggleLiveSentry = { arm -> viewModel.toggleLiveSentry(context, arm) },
                onOpenPermissions = { navController.navigate(Screen.PermissionSetup.route) },
                onOpenDeviceAdmin = { navController.navigate(Screen.DeviceAdminSetup.route) },
                onOpenHistory = { navController.navigate(Screen.IntrusionHistory.route) },
                onOpenGallery = { navController.navigate(Screen.CapturedImages.route) },
                onOpenSettings = { navController.navigate(Screen.Settings.route) },
                onOpenIncident = { id -> navController.navigate(Screen.IncidentDetails.createRoute(id)) },
                onRunForegroundDiagnostic = { viewModel.runForegroundCameraDiagnostic(lifecycleOwner) },
                onDismissBanner = viewModel::clearStatusBanner,
                loadBitmap = viewModel::loadDecryptedBitmap
            )
        }

        composable(Screen.IntrusionHistory.route) {
            IntrusionHistoryScreen(
                incidents = uiState.incidents,
                onOpenIncident = { id -> navController.navigate(Screen.IncidentDetails.createRoute(id)) },
                onMarkAllReviewed = viewModel::markAllReviewed,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.IncidentDetails.route,
            arguments = listOf(navArgument("incidentId") { type = NavType.StringType })
        ) { backStackEntry ->
            val incidentId = backStackEntry.arguments?.getString("incidentId").orEmpty()
            val incident by viewModel.observeIncident(incidentId).collectAsStateWithLifecycle(initialValue = null)
            IncidentDetailsScreen(
                incident = incident,
                cloudBusy = uiState.cloudBusy,
                statusBanner = uiState.statusBanner,
                onDismissBanner = viewModel::clearStatusBanner,
                onUploadToSupabase = { viewModel.uploadIncidentToSupabase(incidentId) },
                onMarkStatus = { status -> viewModel.markIncidentStatus(incidentId, status) },
                onDeleteIncident = { viewModel.deleteIncident(incidentId) },
                onBack = { navController.popBackStack() },
                loadBitmap = viewModel::loadDecryptedBitmap
            )
        }

        composable(Screen.CapturedImages.route) {
            CapturedImagesScreen(
                uiState = uiState,
                onOpenIncident = { id -> navController.navigate(Screen.IncidentDetails.createRoute(id)) },
                onDeleteIncident = viewModel::deleteIncident,
                onBack = { navController.popBackStack() },
                loadBitmap = viewModel::loadDecryptedBitmap
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                settings = uiState.settings,
                capabilityReport = uiState.capabilityReport,
                cloudBusy = uiState.cloudBusy,
                cloudConnectionReport = uiState.cloudConnectionReport,
                statusBanner = uiState.statusBanner,
                onDismissBanner = viewModel::clearStatusBanner,
                onToggleMonitoring = viewModel::setMonitoringEnabled,
                onThresholdChange = viewModel::setFailedAttemptThreshold,
                onToggleNotifications = viewModel::setNotificationsEnabled,
                onToggleNotifyOnFailure = viewModel::setNotifyOnCaptureFailure,
                onRetentionDaysChange = viewModel::setRetentionDays,
                onToggleCloudBackupConsent = viewModel::setCloudBackupConsent,
                onTestSupabaseConnection = viewModel::testSupabaseConnection,
                onSyncPendingToSupabase = viewModel::syncPendingToSupabase,
                onPurgeExpiredNow = viewModel::purgeExpiredNow,
                onWipeAllData = viewModel::deleteAllIncidents,
                onOpenPermissions = { navController.navigate(Screen.PermissionSetup.route) },
                onOpenDeviceAdmin = { navController.navigate(Screen.DeviceAdminSetup.route) },
                onOpenPrivacySecurity = { navController.navigate(Screen.PrivacySecurity.route) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Screen.PrivacySecurity.route) {
            PrivacySecurityScreen(
                capabilityReport = uiState.capabilityReport,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
