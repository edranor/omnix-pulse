# Omnix Pulse (`omnix-pulse`)

**Read-Only Mobile Companion Monitor for Omnix Storefront & Omnix BackOffice**

`omnix-pulse` is a lightweight Kotlin & Compose Multiplatform mobile application (Android & iOS) built for checking live Storefront activity, customer demand, order alerts, and BackOffice synchronization parity on the go (such as at coin fairs and bourses).

---

## Architecture & Security Model

- **Strict Read-Only Least Privilege (`omnix_pk_...`):**
  - Polls only `GET /api/v1/pulse/health` using a dedicated read-only **Pulse API Key** (`omnix_pk_...`) provisioned/rotated from **Omnix BackOffice -> Settings -> Pair Omnix Pulse App**.
  - Both `PulseApiClient` and `PulseConfigRepository` explicitly reject administrative Storefront keys (`omnix_sk_...`), preventing privileged credentials from ever being stored on a phone.
- **Zero-Play-Services & Multiplatform Stack (`shared/`, `androidApp/`, `iosApp/`):**
  - Compose Multiplatform UI (Material 3 light/dark `PulseTheme`), Ktor Client (`okhttp` on Android, `darwin` on iOS), `kotlinx.serialization`, and `com.google.zxing:core` for QR barcode decoding.

---

## Features

- **QR & Deep-Link Pairing (`PulsePairingDialog.kt`, `QrScanner`, `DeepLinkBridge.kt`):**
  - Supports both deep-link URIs (`omnixpulse://pair?v=1&name=...&url=...&token=...`) and JSON pairing payloads (`{"v":1,"name":"...","url":"...","token":"..."}`).
  - **Android (`QrScanner.android.kt`):** Built-in `camera2` + `TextureView` + `ImageReader` + ZXing QR scanner (including inverted-luminance fallback for dark-mode QR displays on monitor screens), plus `omnixpulse://pair` Android intent handling.
  - **iOS (`QrScanner.ios.kt`, `iosApp/iOSApp.swift`):** Built-in `AVCaptureSession` + `AVCaptureMetadataOutput` in-app QR scanner, plus `omnixpulse://` deep-link handling via `.onOpenURL` (`Info.plist`) and manual/clipboard payload entry.
  - Supports saving **multiple storefronts**, switching active stores from the pairing dialog, running live latency `Test Ping` checks, and choosing foreground poll intervals (`10s`, `15s` default, `30s`, `60s`).
- **3-Tier Operational Dashboard (`PulseDashboardScreen.kt`):**
  - **Header & Status Pills:** Storefront status (`ONLINE` / `DEGRADED` / `OFFLINE`), HTTP response latency (`ms`), and BackOffice parity pill (`BO SYNC` / `BO PENDING` / `BO OFFLINE` / `BO DRIFT` / `BO ERROR`).
  - **Expandable Master BackOffice Sync Card (`BackofficeSyncCard`):** Compares Storefront vs BackOffice counts (active/reserved/sold listings, orders, customers, offline holding queues, daemon poll mode) and flags master DB backups older than 48 hours.
  - **Tier 1 — Action Queue:** 2×2 action tiles (`Awaiting Dispatch`, `Unread Enquiries`, `Invoice Requests`, `Pending Payment`) plus 24-hour email delivery failure warnings.
  - **Tier 2 — Live Shop & Catalog Pulse:** Active checkout locks (`LOCKED`), 30-minute active collector sessions, verified collectors count, 30-day order/item/revenue totals, available stock count & value, and collapsible **Zero-Result Buyer Searches** (top 6 missed collector queries to inform buying).
  - **Tier 3 — System & Hardware Integrity:** Collapsible infrastructure card showing stored photo count/MB, SMTP relay status, active payment gateways, and Storefront version.
- **Stateful Diff Alerts (`PulseDiffEngine.kt`):**
  - Compares consecutive health snapshots across 7 alert rules (New Sale Ready, New Buyer Enquiry, Invoice Requested, Buyer In Checkout, Email Delivery Failure, Storefront Health Degraded, and BackOffice Offline / Parity Drift / Sync Error / Reconnected) while debouncing transient single-poll network blips during auto-polling.

---

## Project Structure

- `/shared` — Compose Multiplatform shared code (`commonMain`: UI, `PulseViewModel`, `PulseApiClient`, `PulseDiffEngine`, `PulseConfigRepository`, `DeepLinkBridge`; `androidMain` & `iosMain`: `KeyValueStorage` via Android Keystore AES-256-GCM / iOS Keychain, `QrScanner`, Ktor engines). Targets `androidLibrary` (`minSdk 24`), `iosArm64`, and `iosSimulatorArm64`.
- `/androidApp` — Android application (`applicationId = "org.edranor.omnix_pulse"`, `MainActivity.kt`, camera permissions, `omnixpulse://pair` intent filter).
- `/iosApp` — Xcode SwiftUI host (`iOSApp.swift`, `ContentView.swift`, `Info.plist`).

---

## Building & Testing

```bash
# Build Android debug APK
./gradlew :androidApp:assembleDebug

# Install Android debug build on connected device / emulator
./gradlew :androidApp:installDebug

# Run shared Kotlin unit tests on JVM/Android host (PulseDiffEngineTest, PulseConfigRepositoryTest)
./gradlew :shared:testAndroidHostTest

# Run shared unit tests on iOS Simulator (macOS host)
./gradlew :shared:iosSimulatorArm64Test
```

- **iOS App:** Open `iosApp/iosApp.xcodeproj` in Xcode and run the `iosApp` scheme on a simulator or physical iPhone.

---

## Planned / Future Enhancements

- OS background refresh workers (Android `WorkManager`, iOS `BGAppRefreshTask`) and out-of-band push notifications (FCM / APNs) when the app is closed.

---

## License

Copyright © 2026 Robert Scott.

Omnix Pulse is licensed under the [Mozilla Public License 2.0](LICENSE) (`MPL-2.0`).
