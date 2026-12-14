package com.sentinel.intruderguard.ui.navigation

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Onboarding : Screen("onboarding")
    data object PermissionSetup : Screen("permission_setup")
    data object DeviceAdminSetup : Screen("device_admin_setup")
    data object HomeDashboard : Screen("home_dashboard")
    data object IntrusionHistory : Screen("intrusion_history")
    data object IncidentDetails : Screen("incident_details/{incidentId}") {
        fun createRoute(incidentId: String): String = "incident_details/$incidentId"
    }
    data object CapturedImages : Screen("captured_images")
    data object Settings : Screen("settings")
    data object PrivacySecurity : Screen("privacy_security")
}
