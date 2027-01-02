# Implementation Status — JioTVPlus-Mobile

Branch: `analysis/deep-apk-flow` · Version: `0.2.0` (`versionCode 2`)

This ledger tracks actual implementation status without overclaiming unverified runtime capabilities.

## Feature Matrix

| Area | Status | Notes |
| --- | --- | --- |
| Static APK audit & evidence reconciliation | **Implemented and verified** | `docs/evidence-reconciliation.md` reconciles all 6 docs with `JIOTVPLUS_COMPLETE_APK_ANALYSIS.txt` |
| Gradle build, HTTPS security config & CI | **Implemented and CI-verified (`911afd6`)** | `usesCleartextTraffic="false"`, `network_security_config.xml`, no Rust/Cargo/JNI/NDK |
| AMOLED dark theme & shared UI components | **Implemented and CI-verified (`911afd6`)** | `core/ui/theme/StreamTheme.kt`, `core/ui/components/CommonComponents.kt` |
| Core networking (`ApiTransport`, `HostPolicy`) | **Implemented and CI-verified (`911afd6`)** | Defaults to `UnconfiguredApiTransport`; never fabricates responses |
| Encrypted token storage (`EncryptedSharedPreferences`) | **Implemented but not runtime-verified** | Wired in `StreamMobileApplication`; no device/emulator test performed |
| Live TV catalogue DTO parser & repositories | **Implemented and CI-verified (`911afd6`)** | Defensive `kotlinx.serialization` parsing, loading/empty/error/retry UI |
| Sanitized demo preview fixtures | **Mocked for development** | Opt-in via Settings → Demo Preview Mode; never used as authorized playback streams |
| Electronic Programme Guide (EPG) | **Implemented and CI-verified (`911afd6`)** | Time-zone-aware `java.time` calculations (desugared for API 23+), modal guide sheet |
| Search & discovery + history | **Implemented and CI-verified (`911afd6`)** | Channel/programme search, category & free-only filters, deduplicated history |
| Favourites (`My List`) & Settings | **Implemented and CI-verified (`911afd6`)** | Reactive `StateFlow` persistence via `SharedPreferences` |
| Authentication lifecycle & OTP UI | **Blocked by unavailable backend authorization** | Fails closed with `SERVICE_UNAVAILABLE` until authorized |
| `PlaybackUrlPolicy` & `PlaybackRedirectValidator` | **Implemented and CI-verified (`911afd6`)** | Empty-by-default allowlist; validates every redirect hop (cross-host HTTPS, downgrades, malformed `Location`, loops, max 5 hops) |
| `ValidatingHttpClient` (range, headers, redirects) | **Implemented and CI-verified (`031aa37`)** | Validates `206` `Content-Range` start/end (not past requested end)/total/overflow/`Content-Length` consistency; HTTP `200` unknown `Content-Length` returns `LENGTH_UNSET` with bounded stream reads; closes rejected responses; `java.net.ServerSocket` tests in `UrlConnectionMediaHttpExecutorTest` |
| `PlayerAdapterFactory` & `Media3PlayerAdapter` | **Implemented and CI-verified (`031aa37`) / runtime unverified** | Wired into `MainViewModel` behind `AuthorizedStreamResolver.FAIL_CLOSED`; exception-safe `prepare()` and `release()`, `isTrackSupported` & bounds checks for `TrackSelectionOverride`, safe `RedirectValidatingHttpDataSource` cleanup (direct tests pending CI); physical-device playback remains unverified |
| `PlayerScreen` fullscreen UI | **Implemented and CI-verified (`911afd6`) / runtime unverified** | Mounts `PlayerView` and controls only when `isPlayerConnected == true`; honest authorization/failure states |
| Live backend catalogue/EPG/playback | **Blocked by unavailable backend authorization** | Official API hosts, App Check, and platform header acceptance are unverified at runtime |
| Widevine DRM licence acquisition | **Blocked by unavailable backend authorization** | Independent-client DRM licence authorization is unverified and never bypassed |

## Build & Test Commands

```bash
gradle :app:testDebugUnitTest :app:assembleDebug --stacktrace
```

All builds and JVM unit tests run automatically in GitHub Actions (`.github/workflows/android.yml`). No emulator, ADB, scrcpy, or Mobilerun testing is performed.
