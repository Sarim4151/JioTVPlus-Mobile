# Implementation Status — JioTVPlus-Mobile

Branch: `analysis/deep-apk-flow` · Version: `0.2.0` (`versionCode 2`)

This ledger tracks actual implementation status without overclaiming unverified runtime capabilities.

## Feature Matrix

| Area | Status | Notes |
| --- | --- | --- |
| Static APK audit & evidence reconciliation | **Implemented and verified** | `docs/evidence-reconciliation.md` reconciles all 6 docs with `JIOTVPLUS_COMPLETE_APK_ANALYSIS.txt` |
| Gradle build, HTTPS security config & CI | **Implemented and CI-verified** | `usesCleartextTraffic="false"`, `network_security_config.xml`, no Rust/Cargo/JNI/NDK infrastructure |
| AMOLED dark theme & shared UI components | **Implemented and CI-verified** | `core/ui/theme/StreamTheme.kt`, `core/ui/components/CommonComponents.kt` |
| Core networking (`ApiTransport`, `HostPolicy`) | **Implemented and CI-verified** | Defaults to `UnconfiguredApiTransport`; never fabricates responses |
| Encrypted token storage (`EncryptedSharedPreferences`) | **Implemented but not runtime-verified** | Wired in `StreamMobileApplication`; no device/emulator test performed |
| Live TV catalogue DTO parser & repositories | **Implemented and CI-verified** | Defensive `kotlinx.serialization` parsing, loading/empty/error/retry UI |
| Sanitized demo preview fixtures | **Mocked for development** | Opt-in via Settings → Demo Preview Mode; never used as authorized playback streams |
| Electronic Programme Guide (EPG) | **Implemented and CI-verified** | Time-zone-aware `java.time` calculations (desugared for API 23+), modal guide sheet |
| Search & discovery + history | **Implemented and CI-verified** | Channel/programme search, category & free-only filters, deduplicated history |
| Favourites (`My List`) & Settings | **Implemented and CI-verified** | Reactive `StateFlow` persistence via `SharedPreferences` |
| Authentication lifecycle & OTP UI | **Blocked by unavailable backend authorization** | Fails closed with `SERVICE_UNAVAILABLE` until authorized |
| `PlaybackUrlPolicy` & `PlaybackRedirectValidator` | **Implemented (pending CI verification)** | Empty-by-default allowlist; validates initial URL and every redirect hop (cross-host HTTPS, downgrades, malformed `Location`, loops, max 5 hops) |
| `PlayerAdapterFactory` & `Media3PlayerAdapter` | **Implemented (pending CI / not runtime-verified)** | Wired into `MainViewModel` behind `AuthorizedStreamResolver.FAIL_CLOSED`; `isPlayerConnected` reflects `STATE_READY` only; observes audio/subtitle tracks; `RedirectValidatingHttpDataSource` disables automatic redirects; released on `closePlayer()` and `onCleared()` |
| `PlayerScreen` fullscreen UI | **Implemented and CI-verified** | Mounts `PlayerView` and controls only when `isPlayerConnected == true`; honest authorization/failure states |
| Live backend catalogue/EPG/playback | **Blocked by unavailable backend authorization** | Official API hosts, App Check, and platform header acceptance are unverified at runtime |
| Widevine DRM licence acquisition | **Blocked by unavailable backend authorization** | Independent-client DRM licence authorization is unverified and never bypassed |

## Build & Test Commands

```bash
gradle :app:testDebugUnitTest :app:assembleDebug --stacktrace
```

All builds and JVM unit tests run automatically in GitHub Actions (`.github/workflows/android.yml`). No emulator, ADB, scrcpy, or Mobilerun testing is performed.
