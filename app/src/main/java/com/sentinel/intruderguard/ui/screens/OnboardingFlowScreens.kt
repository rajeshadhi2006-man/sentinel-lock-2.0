package com.sentinel.intruderguard.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sentinel.intruderguard.domain.model.CapabilityReport
import com.sentinel.intruderguard.ui.components.CapabilityStatusRow
import com.sentinel.intruderguard.ui.components.CyberCard
import com.sentinel.intruderguard.ui.components.StatusPill
import com.sentinel.intruderguard.ui.theme.AlertRed
import com.sentinel.intruderguard.ui.theme.AlertRedMuted
import com.sentinel.intruderguard.ui.theme.AmberWarn
import com.sentinel.intruderguard.ui.theme.AmberWarnMuted
import com.sentinel.intruderguard.ui.theme.CyberBorder
import com.sentinel.intruderguard.ui.theme.CyberCyan
import com.sentinel.intruderguard.ui.theme.CyberCyanMuted
import com.sentinel.intruderguard.ui.theme.NeonGreen
import com.sentinel.intruderguard.ui.theme.NeonGreenMuted
import com.sentinel.intruderguard.ui.theme.TextPrimary
import com.sentinel.intruderguard.ui.theme.TextSecondary
import com.sentinel.intruderguard.ui.theme.VoidBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onboardingCompleted: Boolean,
    onNavigateNext: (destinationRoute: String) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shield_scale"
    )

    LaunchedEffect(onboardingCompleted) {
        delay(1200)
        onNavigateNext(if (onboardingCompleted) "home" else "onboarding")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(CyberCyanMuted.copy(alpha = 0.45f), VoidBackground)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .scale(pulseScale)
                    .clip(CircleShape)
                    .background(NeonGreenMuted)
                    .border(2.dp, NeonGreen, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "SentinelLock Shield",
                    tint = NeonGreen,
                    modifier = Modifier.size(56.dp)
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "SENTINELLOCK",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )
            Spacer(Modifier.height(8.dp))
            StatusPill(
                text = "LOCAL-FIRST DEVICE SECURITY",
                accentColor = CyberCyan,
                containerColor = CyberCyanMuted
            )
        }
    }
}

private data class OnboardingPageData(
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector
)

@Composable
fun OnboardingScreen(
    onFinishOnboarding: () -> Unit
) {
    val pages = listOf(
        OnboardingPageData(
            title = "Failed Unlock Detection",
            subtitle = "Uses Android's official DeviceAdminReceiver watch-login callback to count consecutive failed PIN, password, or pattern unlocks—without ever reading or storing your credentials.",
            badge = "STEP 1 • WATCH-LOGIN",
            icon = Icons.Default.AdminPanelSettings
        ),
        OnboardingPageData(
            title = "Compliant Evidence Capture",
            subtitle = "When permitted by your Android version and foreground state, CameraX captures a front-camera frame and encrypts it with AES-256-GCM inside the Android Keystore. If Android 11–16 restricts background camera access, SentinelLock logs the exact policy reason.",
            badge = "STEP 2 • TRANSPARENT CAMERA",
            icon = Icons.Default.CameraFront
        ),
        OnboardingPageData(
            title = "Post-Unlock Owner Alerts",
            subtitle = "After your next successful unlock, SentinelLock immediately notifies you with the exact timestamp, attempt count, and capture status. Evidence stays encrypted locally unless you explicitly opt into Supabase cloud backup.",
            badge = "STEP 3 • CONSENT-FIRST PRIVACY",
            icon = Icons.Default.NotificationsActive
        )
    )

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBackground)
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                text = "ARCHITECTURE BRIEF",
                accentColor = CyberCyan,
                containerColor = CyberCyanMuted
            )
            TextButton(onClick = onFinishOnboarding) {
                Text("Skip", color = TextSecondary)
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { index ->
            val page = pages[index]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .clip(CircleShape)
                        .background(CyberCyanMuted)
                        .border(1.5.dp, CyberCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = page.icon,
                        contentDescription = null,
                        tint = NeonGreen,
                        modifier = Modifier.size(52.dp)
                    )
                }
                Spacer(Modifier.height(28.dp))
                StatusPill(
                    text = page.badge,
                    accentColor = NeonGreen,
                    containerColor = NeonGreenMuted
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = page.subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(pages.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(if (active) 24.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (active) NeonGreen else CyberBorder)
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    if (pagerState.currentPage < pages.lastIndex) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else {
                        onFinishOnboarding()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonGreen,
                    contentColor = VoidBackground
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = if (pagerState.currentPage < pages.lastIndex) "Next" else "Configure Permissions",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionSetupScreen(
    capabilityReport: CapabilityReport?,
    onRefreshCapabilities: () -> Unit,
    onContinueToDeviceAdmin: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onRefreshCapabilities()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefreshCapabilities() }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefreshCapabilities() }

    Scaffold(
        containerColor = VoidBackground,
        topBar = {
            TopAppBar(
                title = { Text("Permission Setup", color = TextPrimary) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Every permission is strictly scoped to local security monitoring. No internet or shared-storage permissions are requested.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )

            // Camera Permission Card
            val hasCamera = capabilityReport?.hasCameraPermission == true
            CyberCard(borderColor = if (hasCamera) NeonGreen.copy(alpha = 0.4f) else CyberBorder) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CameraFront, contentDescription = null, tint = CyberCyan)
                        Spacer(Modifier.width(10.dp))
                        Text("Front Camera Access", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    StatusPill(
                        text = if (hasCamera) "GRANTED" else "REQUIRED",
                        accentColor = if (hasCamera) NeonGreen else AmberWarn,
                        containerColor = if (hasCamera) NeonGreenMuted else AmberWarnMuted
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Why needed: Allows CameraX to capture a front-camera frame when OS background rules permit or during foreground verification. Captured photos are encrypted immediately via Android Keystore.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                if (!hasCamera) {
                    Button(
                        onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = VoidBackground),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Grant Camera Permission", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Notification Permission Card
            val hasNotif = capabilityReport?.hasNotificationPermission == true
            CyberCard(borderColor = if (hasNotif) NeonGreen.copy(alpha = 0.4f) else CyberBorder) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = CyberCyan)
                        Spacer(Modifier.width(10.dp))
                        Text("Security Notifications", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    StatusPill(
                        text = if (hasNotif) "GRANTED" else "RECOMMENDED",
                        accentColor = if (hasNotif) NeonGreen else AlertRed,
                        containerColor = if (hasNotif) NeonGreenMuted else AlertRedMuted
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Why needed: Alerts you immediately after your next successful unlock whenever 3+ failed unlock attempts occurred—even if background camera capture was blocked by Android.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                if (!hasNotif && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Button(
                        onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = VoidBackground),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Grant Notification Permission", fontWeight = FontWeight.Bold)
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open System App Settings", color = TextSecondary)
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = onContinueToDeviceAdmin,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = VoidBackground),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Continue to Device Admin Setup", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceAdminSetupScreen(
    capabilityReport: CapabilityReport?,
    activateAdminIntent: Intent,
    onRefreshCapabilities: () -> Unit,
    onDeactivateAdmin: () -> Unit,
    onContinueToDashboard: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onRefreshCapabilities()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val adminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { onRefreshCapabilities() }

    val isAdminActive = capabilityReport?.isDeviceAdminActive == true

    Scaffold(
        containerColor = VoidBackground,
        topBar = {
            TopAppBar(
                title = { Text("Device Administrator", color = TextPrimary) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CyberCard(borderColor = if (isAdminActive) NeonGreen else AmberWarn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Watch-Login Policy", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    StatusPill(
                        text = if (isAdminActive) "ACTIVE" else "INACTIVE",
                        accentColor = if (isAdminActive) NeonGreen else AlertRed,
                        containerColor = if (isAdminActive) NeonGreenMuted else AlertRedMuted
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "SentinelLock requests ONLY the `<watch-login />` Device Admin policy. It cannot wipe your device, lock your screen, or read your PIN/password.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(14.dp))
                if (!isAdminActive) {
                    Button(
                        onClick = { adminLauncher.launch(activateAdminIntent) },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = VoidBackground),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Activate Device Administrator", fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedButton(
                        onClick = onDeactivateAdmin,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Deactivate Device Administrator", color = AlertRed)
                    }
                }
            }

            if (capabilityReport != null) {
                CapabilityStatusRow(
                    title = "OS Version: ${capabilityReport.androidVersionName} (API ${capabilityReport.apiLevel})",
                    detail = capabilityReport.backgroundLimitationReason,
                    isHealthy = capabilityReport.backgroundCameraAllowedByOs,
                    icon = Icons.Default.Policy
                )
                CapabilityStatusRow(
                    title = "Front Camera Hardware",
                    detail = if (capabilityReport.hasFrontCameraHardware) "Front-facing sensor detected" else "No front camera detected",
                    isHealthy = capabilityReport.hasFrontCameraHardware,
                    icon = Icons.Default.CameraFront
                )
            }

            CyberCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = CyberCyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Important Limitations & Uninstall Guide", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "• Biometric-only failures (fingerprint/face) do not trigger DeviceAdminReceiver.onPasswordFailed() on standard Android devices; PIN, pattern, and password failures do.\n" +
                        "• To uninstall SentinelLock later, first tap 'Deactivate Device Administrator' above or go to System Settings > Security > Device admin apps.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            Button(
                onClick = onContinueToDashboard,
                colors = ButtonDefaults.buttonColors(containerColor = CyberCyan, contentColor = VoidBackground),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Open Security Dashboard", fontWeight = FontWeight.Bold)
            }
        }
    }
}
