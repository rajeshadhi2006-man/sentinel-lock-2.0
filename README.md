# SentinelLock — Intruder Detection & Mobile Security App

SentinelLock is a local-first Android security application built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, **CameraX**, **WorkManager**, **DeviceAdminReceiver**, and **Android Keystore (AES-256-GCM)**.

---

## 1. Honest Android Platform Capabilities & Limitations

SentinelLock does **not** bypass Android security boundaries, intercept PINs/patterns/passwords, or simulate fake camera captures.

| Feature | Android 8.0–10 (API 26–29) | Android 11–13 (API 30–33) | Android 14–16 (API 34–36) |
| :--- | :--- | :--- | :--- |
| **Failed PIN/Pattern/Password Detection (`DeviceAdminReceiver.onPasswordFailed`)** | Supported with `<watch-login />` | Supported with `<watch-login />` | Supported with `<watch-login />` |
| **Biometric-Only Failures (Fingerprint / Face)** | Not delivered to `DeviceAdminReceiver` on standard devices | Not delivered to `DeviceAdminReceiver` | Not delivered to `DeviceAdminReceiver` |
| **Background Front-Camera Capture from `DeviceAdminReceiver`** | Eligible via foreground service if permitted by OEM | Restricted by OS `while-in-use` camera rules unless started from foreground UI / Device Owner | Strictly blocked by OS (`SecurityException` / `ForegroundServiceStartNotAllowedException`) unless app has a visible Activity or Device Owner exemption |
| **Foreground CameraX Capture & Encryption** | Full CameraX + AES-256-GCM Keystore | Full CameraX + AES-256-GCM Keystore | Full CameraX + AES-256-GCM Keystore |
| **Post-Unlock Owner Notifications (`onPasswordSucceeded` / `USER_PRESENT` / WorkManager)** | Supported | Supported (`POST_NOTIFICATIONS` auto-granted) | Supported (`POST_NOTIFICATIONS` runtime permission required) |

### Compliant Alternative on Android 11–16
When Android blocks starting a `camera` foreground service from a locked background receiver:
1. SentinelLock **immediately logs** the failed-unlock incident in Room with `CaptureStatus.BLOCKED_BY_BACKGROUND_POLICY` and the exact OS restriction message.
2. SentinelLock schedules a `WorkManager` deferred check (`DeferredIncidentNotificationWorker`) and listens for `onPasswordSucceeded()` / `ACTION_USER_PRESENT`.
3. Immediately upon the owner's next successful unlock, SentinelLock delivers a high-priority notification displaying the incident timestamp, failed attempt count, and exact capture status.
4. Inside the dashboard, **Run Foreground CameraX Diagnostic** tests real CameraX capture + Keystore AES-256-GCM encryption while the app is legally in the foreground.

---

## 2. Project Architecture (Clean Architecture + MVVM)

- `domain/` — Immutable models (`SecurityIncident`, `CaptureStatus`, `IncidentStatus`, `SecuritySettings`, `CapabilityReport`), repository interfaces, and pure Kotlin use cases (`HandleFailedUnlockUseCase`, `HandleSuccessfulUnlockUseCase`, `PurgeExpiredEvidenceUseCase`).
- `data/`
  - `local/db/` — Room database (`SentinelDatabase`, `IncidentEntity`, `IncidentDao`)
  - `local/prefs/` — Jetpack DataStore (`SecurityPreferencesStore`)
  - `security/` — `KeystoreCryptoManager` (`AndroidKeyStore`, `AES/GCM/NoPadding`, 256-bit) & `EvidenceFileStore` (`filesDir/evidence/*.enc`)
  - `repository/` — `IncidentRepositoryImpl`, `SettingsRepositoryImpl`
- `platform/`
  - `admin/` — `IntruderDeviceAdminReceiver` (`<watch-login />`), `DeviceAdminHelper`
  - `camera/` — `CameraEligibilityChecker`, `FrontCameraCaptureEngine` (CameraX `ImageCapture`), `IntruderCameraService` (`foregroundServiceType="camera"`), `IntruderCaptureCoordinator`
  - `notification/` — `SecurityNotificationManager`
  - `receiver/` — `UnlockAndBootReceiver` (`BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, dynamic `ACTION_USER_PRESENT`)
  - `worker/` — `DeferredIncidentNotificationWorker`, `EvidenceRetentionWorker`, `SecurityWorkScheduler`
- `ui/` — Cybersecurity Material 3 theme (`#030712`, `#00FF66`, `#00F3FF`, `#F43F5E`) and all 10 screens (`Splash`, `Onboarding`, `PermissionSetup`, `DeviceAdminSetup`, `HomeDashboard`, `IntrusionHistory`, `IncidentDetails`, `CapturedImages`, `Settings`, `PrivacySecurity`).

---

## 3. Building & Testing

### Prerequisites
- Android Studio (JDK 17+ / JBR 21)
- Android SDK Platform 36 (`compileSdk = 36`, `targetSdk = 35`, `minSdk = 26`)

### Run Unit Tests
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat testDebugUnitTest
```

### Build Debug APK
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
```
- **Debug APK Build** (`.\gradlew.bat assembleDebug`)
Output APK: `app/build/outputs/apk/debug/app-debug.apk`

---

## 4. Supabase Cloud Backup Setup (Opt-In)

SentinelLock is pre-configured in [app/build.gradle.kts](app/build.gradle.kts) (overridable via `local.properties`) to connect to:
- **URL**: `https://legtvvnkwvzjxyazkebl.supabase.co`
- **Storage Bucket**: `intruder-evidence`
- **Table**: `security_incidents`

### Provisioning Your Supabase Project
1. Open your Supabase SQL Editor and run [`supabase_setup.sql`](supabase_setup.sql). This creates the `intruder-evidence` storage bucket, the `public.security_incidents` table, and Row Level Security policies.
2. In the app, open **Settings → Supabase Cloud Evidence Backup**:
   - Tap **Test Connection** to verify both the Storage bucket and `security_incidents` table are reachable.
   - Toggle **Supabase Cloud Evidence Backup** ON to give explicit consent for uploading captured intruder JPEGs and incident metadata via `WorkManager` when online, or tap **Upload Photo & Log to Supabase** inside any **Incident Details** screen.

### Manual Verification Matrix on Device / Emulator
1. **3 Consecutive Failed Attempts**: Lock device with a PIN/pattern/password, enter wrong credentials 3 times, then unlock. Verify Room incident creation and post-unlock notification.
2. **Counter Reset**: Fail twice (< threshold 3), then unlock successfully. Verify `consecutiveFailures` resets to `0` and no false incident is created.
3. **Camera Permission Denial**: Revoke `CAMERA` permission, trigger diagnostic or 3 failed unlocks. Verify `CaptureStatus.PERMISSION_DENIED` and notification delivery.
4. **Camera Unavailable**: Test on an AVD/device with front camera disabled or missing (`NO_FRONT_CAMERA`).
5. **Device Admin Disabled**: Deactivate Device Admin in app or System Settings. Verify UI flags `Attention Required` and `Device Admin INACTIVE`.
6. **Process Termination & Reboot**: Force-stop app or reboot emulator (`adb reboot`), then perform 3 failed unlocks and unlock. `IntruderDeviceAdminReceiver` and `UnlockAndBootReceiver` restore monitoring and WorkManager retention jobs.
