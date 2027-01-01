# Implementation Status — JioTVPlus-Mobile

Branch: `analysis/deep-apk-flow` · Version: `0.2.0` (`versionCode 2`)

This ledger tracks real implementation status without overclaiming unverified capabilities.

## Feature Matrix

| Area | Status | Notes |
| --- | --- | --- |
| Static APK audit & evidence reconciliation | **Implemented and verified** | `docs/evidence-reconciliation.md` reconciles all 6 docs with `JIOTVPLUS_COMPLETE_APK_ANALYSIS.txt` |
| Gradle build, HTTPS security config & CI | **Implemented and CI-verified** | `usesCleartextTraffic="false"`, `network_security_config.xml`, GitHub Actions runs `:app:testDebugUnitTest :app:assembleDebug` and uploads APK + test reports |
| AMOLED dark theme & shared UI components | **Implemented and CI-verified** | `core/ui/theme/StreamTheme.kt`, `core/ui/components/CommonComponents.kt` |
| Core networking (`ApiTransport`, `HostPolicy`) | **Implemented and CI-verified** | HTTPS-only allowlist unit-tested; defaults to `UnconfiguredApiTransport` |
| Encrypted token storage (`EncryptedSharedPreferences`) | **Implemented but not runtime-verified** | Compiles and wired in `StreamMobileApplication`; no device/emulator test performed |
| Live TV catalogue DTO parser & repositories | **Implemented and CI-verified** | Defensive `kotlinx.serialization` parsing, loading/empty/error/retry UI |
| Sanitized demo preview fixtures | **Mocked for development** | Opt-in via Settings → Demo Preview Mode; visibly labeled as non-live preview data |
| Electronic Programme Guide (EPG) | **Implemented and CI-verified** | Time-zone-aware `java.time` calculations (desugared for API 23+), current/upcoming modal sheet |
| Search & discovery + history | **Implemented and CI-verified** | Channel/programme search, category & free-only filters, deduplicated recent history |
| Favourites (`My List`) | **Implemented and CI-verified** | Reactive `StateFlow`, persisted via `SharedPreferences` |
| Settings screen | **Implemented and CI-verified** | Demo Preview toggle, 24h EPG clock, Wi-Fi-only HD cap |
| Authentication lifecycle & OTP UI | **Blocked by unavailable backend authorization** | Repository/state machine/UI implemented and unit-tested; fails closed with `SERVICE_UNAVAILABLE` until authorized |
| Media3 player state machine & adapter | **Implemented but not runtime-verified** | `PlayerStateMachine`, `Media3PlayerAdapter` (HLS/DASH/Progressive, track selection, Wi-Fi cap, lifecycle release) |
| Live backend catalogue/EPG/playback | **Blocked by unavailable backend authorization** | Official API hosts, App Check, and platform header acceptance are unverified at runtime |
| Widevine DRM licence acquisition | **Blocked by unavailable backend authorization** | Static analysis shows Widevine/Vualto/Nagra paths; independent-client licence authorization is unverified and never bypassed |

## Build & Test Commands

```bash
gradle :app:testDebugUnitTest :app:assembleDebug --stacktrace
```

All builds and JVM unit tests run automatically in GitHub Actions (`.github/workflows/android.yml`). No emulator, ADB, scrcpy, or Mobilerun testing is performed.

## Remaining Work

1. Confirm whether the service backend explicitly authorizes independent phone clients (API contract, App Check, platform classification, and Widevine DRM).
2. Add live HTTP transport implementation only after backend authorization and endpoint schemas are verified.
3. Expand Media3 `PlayerScreen` gesture controls (brightness/volume/seek) and track-selector bottom sheet UI when authorized test streams are available.
4. Add screenshot/UI polish verification on a real device outside CI when desired by the project owner.
