<div align="center">

# 🛡️ SentinelLock

**Privacy-First Android Intruder Detection, Hardware-Encrypted Evidence Vault & Opt-In Supabase Sync**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-00FF66?style=for-the-badge&logo=jetpackcompose&logoColor=030712)](https://developer.android.com/compose)
[![Android SDK](https://img.shields.io/badge/Min%20SDK%2026%20%7C%20Target%2035%20%7C%20Compile%2036-00F3FF?style=for-the-badge&logo=android&logoColor=030712)](https://developer.android.com)
[![Room](https://img.shields.io/badge/Room-2.7.2-10B981?style=for-the-badge)](https://developer.android.com/training/data-storage/room)
[![CameraX](https://img.shields.io/badge/CameraX-1.5.3-38BDF8?style=for-the-badge)](https://developer.android.com/media/camera/camerax)
[![Supabase](https://img.shields.io/badge/Supabase-Storage%20%2B%20PostgREST-3ECF8E?style=for-the-badge&logo=supabase&logoColor=030712)](https://supabase.com)

</div>

---

## Executive Overview

**SentinelLock** is a production-structured Android security application engineered with **Clean Architecture + MVVM** that detects consecutive failed lock-screen authentication attempts using Android's official `DeviceAdminReceiver` (`<watch-login />`) API, captures front-facing camera evidence via **CameraX** whenever Android platform policies permit, encrypts evidence locally using **256-bit AES-GCM hardware-backed Android Keystore keys**, and alerts the owner on their next successful unlock.

Unlike toy security apps that simulate captures or claim impossible lock-screen bypasses, SentinelLock enforces **strict platform honesty**:
- **Zero Credential Access**: Never reads, requests, intercepts, or stores any PIN, password, or pattern.
- **Zero Fake Captures**: Every incident records the exact OS capability state or exception (e.g., `CAPTURED_ENCRYPTED`, `BLOCKED_BY_BACKGROUND_POLICY`, `PERMISSION_DENIED`, `NO_FRONT_CAMERA`).
- **Private Encrypted Storage**: Captured JPEGs are never written to public `MediaStore` or shared storage; ciphertext blobs are isolated inside `filesDir/evidence/*.enc` and decrypted only in memory.
- **Consent-Gated Cloud Backup**: Optional upload of captured JPEGs and incident metadata to **Supabase Storage + PostgREST** occurs strictly after explicit user consent (`cloudBackupConsentEnabled`).

---

## System Architecture

```mermaid
flowchart TB
    subgraph OS["Android System & Hardware"]
        DPM["DevicePolicyManager / Keyguard"]
        CAM["Front Camera Sensor"]
        KS["Android Keystore Hardware"]
        NOTIF["NotificationManager"]
    end

    subgraph Platform["Platform Layer (platform/)"]
        DAR["IntruderDeviceAdminReceiver\n(watch-login)"]
        UBR["UnlockAndBootReceiver\n(BOOT_COMPLETED / USER_PRESENT)"]
        CEC["CameraEligibilityChecker"]
        ICC["IntruderCaptureCoordinator"]
        ICS["IntruderCameraService\n(foregroundServiceType=camera)"]
        FCE["FrontCameraCaptureEngine\n(CameraX ImageCapture)"]
        WM["WorkManager\nDeferredNotification / Retention / SupabaseSync"]
    end

    subgraph Domain["Domain Layer (domain/)"]
        HFU["HandleFailedUnlockUseCase"]
        HSU["HandleSuccessfulUnlockUseCase"]
        PEU["PurgeExpiredEvidenceUseCase"]
        SIU["SyncIncidentsToSupabaseUseCase"]
    end

    subgraph Data["Data & Security Layer (data/)"]
        DB[("SentinelDatabase v2\nRoom + MIGRATION_1_2")]
        DS[("SecurityPreferencesStore\nDataStore")]
        KCM["KeystoreCryptoManager\nAES/GCM/NoPadding (256-bit)"]
        EFS["EvidenceFileStore\nfilesDir/evidence/*.enc"]
        SUP["SupabaseClient\nStorage + PostgREST"]
    end

    subgraph UI["Presentation Layer (Jetpack Compose + Material 3)"]
        VM["SentinelViewModel"]
        SCREENS["10 Cybersecurity Screens\nDashboard • History • Vault • Settings"]
    end

    DPM -->|onPasswordFailed / onPasswordSucceeded| DAR
    DPM -->|USER_PRESENT / BOOT| UBR
    DAR --> HFU
    DAR --> HSU
    UBR --> HSU
    HFU --> DS
    HFU --> DB
    HFU --> ICC
    ICC --> CEC
    CEC -->|Eligible| ICS
    ICS --> FCE
    FCE --> CAM
    FCE --> EFS
    EFS --> KCM
    KCM --> KS
    ICC -->|Schedule Sync if Consented| WM
    WM --> SIU
    SIU --> EFS
    SIU -->|Opt-In HTTPS| SUP
    HSU --> NOTIF
    VM --> DB
    VM --> DS
    VM --> SCREENS
```

---

## Failed-Unlock & Post-Unlock Alert Lifecycle

```mermaid
sequenceDiagram
    autonumber
    actor Intruder
    participant Keyguard as Android Lock Screen
    participant Admin as IntruderDeviceAdminReceiver
    participant Domain as HandleFailedUnlockUseCase
    participant Coord as IntruderCaptureCoordinator
    participant Room as Room DB & Keystore
    participant Owner as Device Owner

    Intruder->>Keyguard: Enters wrong PIN / Pattern / Password (x3)
    Keyguard->>Admin: onPasswordFailed(context, intent, user)
    Admin->>Domain: Record failure & evaluate threshold (default 3)
    Domain->>Room: Persist SecurityIncident (PENDING_NOTIFICATION)
    Domain->>Coord: Trigger capture evaluation

    alt Foreground / Android 8-10 Eligible
        Coord->>Room: CameraX capture -> AES-256-GCM encrypt to *.enc
        Room-->>Room: Update CaptureStatus = CAPTURED_ENCRYPTED
    else Android 11-16 Background Policy Blocked / Permission Denied / No Camera
        Coord-->>Room: Update CaptureStatus = BLOCKED_BY_BACKGROUND_POLICY (or exact cause)
    end

    opt Cloud Backup Consent Enabled
        Coord->>Room: Enqueue WorkManager SupabaseSyncWorker
    end

    Owner->>Keyguard: Unlocks device successfully
    Keyguard->>Admin: onPasswordSucceeded / ACTION_USER_PRESENT
    Admin->>Owner: High-priority notification (timestamp, attempts, capture status)
    Owner->>Room: Opens Incident Details -> In-memory decryption & review
```

---

## Android Platform Capability & Compatibility Matrix

| Capability | Android 8.0–10 (`API 26–29`) | Android 11–13 (`API 30–33`) | Android 14–16 (`API 34–36`) |
| :--- | :--- | :--- | :--- |
| **PIN / Pattern / Password Failure Detection** | `DeviceAdminReceiver.onPasswordFailed` (`<watch-login />`) | `DeviceAdminReceiver.onPasswordFailed` (`<watch-login />`) | `DeviceAdminReceiver.onPasswordFailed` (`<watch-login />`) |
| **Biometric-Only Failures (Fingerprint / Face)** | Not exposed to `DeviceAdminReceiver` | Not exposed to `DeviceAdminReceiver` | Not exposed to `DeviceAdminReceiver` |
| **Background Camera FGS from `DeviceAdminReceiver`** | Eligible if permitted by OEM | Restricted by OS `while-in-use` permission rules unless active foreground UI / Device Owner | Strictly blocked by OS (`SecurityException` / `ForegroundServiceStartNotAllowedException`) without visible Activity or Device Owner exemption |
| **Foreground CameraX Diagnostic & Encryption** | Full CameraX + Android Keystore | Full CameraX + Android Keystore | Full CameraX + Android Keystore |
| **Post-Unlock Owner Alerts** | Supported | Supported | Supported (`POST_NOTIFICATIONS` runtime permission required) |

### Compliant Behavior Under Android 11–16 Background Restrictions
When Android prohibits launching `IntruderCameraService` (`android:foregroundServiceType="camera"`) from a background `BroadcastReceiver`:
1. `CameraEligibilityChecker` detects the restriction up front (and catches any OS `SecurityException` / `ForegroundServiceStartNotAllowedException` if thrown).
2. The incident is immediately persisted to Room with `CaptureStatus.BLOCKED_BY_BACKGROUND_POLICY` and the exact diagnostic explanation.
3. `DeferredIncidentNotificationWorker` + `onPasswordSucceeded()` + dynamic `ACTION_USER_PRESENT` ensure the owner still receives a detailed alert immediately after unlocking.
4. **Run Foreground CameraX Diagnostic** on the Home Dashboard exercises the genuine CameraX + Android Keystore AES-256-GCM pipeline legally while the app is visible.

---

## Cryptographic & Privacy Architecture

### Local Evidence Encryption (`KeystoreCryptoManager` & `EvidenceFileStore`)
- **Key Storage**: `AndroidKeyStore` symmetric key (`sentinel_evidence_aes_key_v1`), `256-bit`, `PURPOSE_ENCRYPT | PURPOSE_DECRYPT`, `BLOCK_MODE_GCM`, `ENCRYPTION_PADDING_NONE`, `setRandomizedEncryptionRequired(true)`.
- **Ciphertext Envelope**:
  ```text
  [ 1 byte: version (0x01) ][ 1 byte: IV length (12) ][ 12 bytes: GCM IV ][ N bytes: AES-GCM ciphertext + 128-bit auth tag ]
  ```
- **Path Isolation**: Stored exclusively in `context.filesDir/evidence/<incidentId>.enc`. `EvidenceFileStore` canonicalizes paths before read/delete to prevent directory traversal.
- **Zero Plaintext Disk Cache**: Images are decrypted strictly into `ByteArray` -> `Bitmap` in memory for Compose rendering.
- **Backup Hardening**: `android:allowBackup="false"`, `android:fullBackupContent="false"`, and `data_extraction_rules.xml` exclude files, databases, and DataStore preferences from cloud/device transfers.

---

## Cybersecurity UI & Design System

Built with a dark-first cybersecurity palette in Jetpack Compose (`Material 3`):
- **Void Background**: `#030712` | **Surface Card**: `#0B1120` | **Elevated Card**: `#111827`
- **Armed / Encrypted Accent**: `#00FF66` (Neon Green)
- **Telemetry / Diagnostic Accent**: `#00F3FF` (Cyber Cyan)
- **Security Alert Accent**: `#F43F5E` (Alert Crimson)

| # | Screen | Purpose |
| :--- | :--- | :--- |
| **1** | **Splash Screen** | Animated shield pulse + capability bootstrap routing |
| **2** | **Onboarding** | 3-page interactive architecture & platform-limitation brief |
| **3** | **Permission Setup** | Just-in-time rationale & runtime grants for `CAMERA` and `POST_NOTIFICATIONS` |
| **4** | **Device Admin Setup** | Watch-login policy activation (`ACTION_ADD_DEVICE_ADMIN`), OS capability matrix & uninstall steps |
| **5** | **Home Dashboard** | Armed status toggle, consecutive failure counter, KPIs, 7-day Canvas telemetry chart, latest incident, encrypted strip, Foreground CameraX diagnostic |
| **6** | **Intrusion History** | Filterable log (`All`, `Photo Captured`, `Blocked / No Photo`, `Unreviewed`) + bulk mark reviewed |
| **7** | **Incident Details** | Full telemetry, capture diagnostic log, Supabase sync log, in-memory decrypted photo viewer, on-demand cloud upload, review/delete |
| **8** | **Captured Images** | Encrypted Vault gallery (`AES-256` badge) decrypted strictly in memory |
| **9** | **Settings** | Monitoring toggle, threshold slider (`1–10`, default `3`), notification rules, retention policy (`7/14/30/90d`), Supabase opt-in backup & connection test, full local wipe |
| **10** | **Privacy & Security** | Zero-credential guarantee, consent-gated network policy, Keystore spec, live device capability snapshot |

---

## Supabase Cloud Backup Setup (Opt-In)

SentinelLock integrates directly with **Supabase Storage** and **PostgREST** using `HttpURLConnection` (`apikey` header for `sb_publishable_*` keys—no non-JWT `Authorization: Bearer` header).

### 1. Provision Your Supabase Project
Execute [`supabase_setup.sql`](supabase_setup.sql) in your Supabase SQL Editor to create:
- Private Storage bucket: `intruder-evidence`
- Table: `public.security_incidents`
- Row Level Security (`RLS`) policies for `security_incidents` and `storage.objects`

### 2. Configure Credentials (Optional Override)
Default project values are configured in [`app/build.gradle.kts`](app/build.gradle.kts) and can be overridden cleanly in `local.properties` (excluded from Git):
```properties
supabase.url=https://YOUR_PROJECT_REF.supabase.co
supabase.publishableKey=sb_publishable_YOUR_KEY
supabase.bucket=intruder-evidence
supabase.table=security_incidents
```

### 3. Enable in App
1. Open **Settings → Supabase Cloud Evidence Backup**.
2. Tap **Test Connection** to verify both the `intruder-evidence` bucket and `security_incidents` table.
3. Enable the **Supabase Cloud Evidence Backup** switch to authorize automatic background sync via `WorkManager` (`NetworkType.CONNECTED`), or tap **Upload Photo & Log to Supabase** inside any **Incident Details** screen.

---

## Repository Structure

```text
├── app/
│   ├── schemas/.../SentinelDatabase/
│   │   ├── 1.json                          # Room v1 schema
│   │   └── 2.json                          # Room v2 schema (cloud sync fields)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/sentinel/intruderguard/
│       │   │   ├── MainActivity.kt
│       │   │   ├── SentinelApplication.kt
│       │   │   ├── di/AppContainer.kt
│       │   │   ├── domain/
│       │   │   │   ├── model/SecurityModels.kt
│       │   │   │   ├── repository/Repositories.kt
│       │   │   │   └── usecase/
│       │   │   │       ├── SecurityUseCases.kt
│       │   │   │       └── CloudSyncUseCases.kt
│       │   │   ├── data/
│       │   │   │   ├── local/db/SentinelDatabase.kt
│       │   │   │   ├── local/prefs/SecurityPreferencesStore.kt
│       │   │   │   ├── remote/SupabaseClient.kt
│       │   │   │   ├── repository/RepositoryImpls.kt
│       │   │   │   └── security/
│       │   │   │       ├── KeystoreCryptoManager.kt
│       │   │   │       └── EvidenceFileStore.kt
│       │   │   ├── platform/
│       │   │   │   ├── admin/
│       │   │   │   ├── camera/
│       │   │   │   ├── notification/
│       │   │   │   ├── receiver/
│       │   │   │   └── worker/
│       │   │   └── ui/
│       │   │       ├── components/CyberComponents.kt
│       │   │       ├── navigation/
│       │   │       ├── screens/
│       │   │       ├── theme/
│       │   │       └── viewmodel/SentinelViewModel.kt
│       │   └── res/
│       └── test/java/com/sentinel/intruderguard/
│           ├── SecurityUseCasesTest.kt
│           └── SupabaseSyncTest.kt
├── gradle/libs.versions.toml
├── supabase_setup.sql
└── build.gradle.kts
```

---

## Build, Test & Verification

### Prerequisites
- Android Studio Ladybug / Meerkat+ (JDK 17+ / JBR 21)
- Android SDK Platform 36 (`compileSdk = 36`, `targetSdk = 35`, `minSdk = 26`)

### Run Unit Tests
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat testDebugUnitTest
```
Verified test suites (**6/6 passing**):
- `SecurityUseCasesTest`: 3-attempt incident trigger & unlock reset, disabled-monitoring guard, retention purge, AES-GCM encrypt/decrypt & path-traversal rejection.
- `SupabaseSyncTest`: `sb_publishable_*` `apikey`-only header validation, JPEG Storage upload + PostgREST upsert contract, and opt-in consent enforcement.

### Build Debug APK
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
```
Output artifact: `app/build/outputs/apk/debug/app-debug.apk`

### On-Device QA Checklist
1. **3 Consecutive Failed Unlocks**: Lock the device with PIN/Pattern/Password, fail 3 times, then unlock and verify Room logging and post-unlock notification delivery.
2. **Counter Reset**: Fail 2 times (`< threshold`), unlock successfully, and verify `consecutiveFailures` resets to `0`.
3. **Permission Denial**: Revoke `CAMERA`, trigger diagnostic or 3 failed unlocks, and verify `CaptureStatus.PERMISSION_DENIED` + alert notification.
4. **Missing Front Camera**: Test on a headless/camera-disabled AVD and verify `NO_FRONT_CAMERA`.
5. **Device Admin Deactivation**: Deactivate Device Admin and verify the dashboard flags `Attention Required`.
6. **Process Kill & Reboot**: Force-stop or `adb reboot`, trigger 3 failed unlocks, and verify `IntruderDeviceAdminReceiver` + `UnlockAndBootReceiver` recovery.
7. **Supabase Sync**: Run `supabase_setup.sql`, tap **Test Connection** in Settings, enable consent, and verify JPEG + metadata sync in your Supabase dashboard.
