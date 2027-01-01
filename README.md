# JioTVPlus-Mobile

An independent, phone-first Android streaming client inspired by the JioTV+ experience, built in **Kotlin** and **Jetpack Compose** with **AndroidX Media3**.

> **Status: active modular Android implementation (backend-blocked for live service access).** The phone-first UI, core networking/storage layers, catalogue/EPG/search/favourites/settings repositories, authentication lifecycle, Media3 player architecture, URL host-policy validator, and JVM unit tests are implemented and CI-verified. Live JioTV+ backend authorization, independent-client OTP/App Check acceptance, and Widevine DRM licence acquisition remain unverified and are never bypassed.

## Implemented Features

- **AMOLED dark phone-first UI** (`core/ui/theme/StreamTheme.kt`, `core/ui/components/CommonComponents.kt`) with 5-tab navigation (`Home`, `Live TV`, `Search`, `My List`, `Settings`).
- **Live TV catalogue** (`feature/catalogue`): defensive `kotlinx.serialization` DTO parsing, `RemoteCatalogueRepository`, category filtering, loading/empty/error/retry states, and opt-in sanitized `DemoCatalogueFixtures` (explicitly labeled as non-live preview data).
- **Electronic Programme Guide** (`feature/epg`): time-zone-aware `java.time` calculations (desugared for API 23+), current/upcoming slot detection, progress indicator, and modal channel schedule sheet.
- **Search & discovery** (`feature/search`): channel/programme search, category and free-only filters, and deduplicated recent search history.
- **Favourites & settings** (`feature/favourites`, `feature/settings`): reactive `StateFlow` persistence via `SharedPreferences` (Demo Preview toggle, 24-hour clock, Wi-Fi-only HD cap).
- **Authentication architecture** (`feature/auth`): phone normalization/masking, OTP request/verify state machine, session expiry, sign-out, and Android Keystore-backed `EncryptedSharedPreferences` token storage (`core/storage/SecureTokenStore.kt`). Fails closed when no authorized backend is configured.
- **Media3 player architecture** (`feature/player`): `PlayerAdapter` & `PlayerAdapterFactory` wired directly into `MainViewModel` with `AuthorizedStreamResolver` (defaults to `FAIL_CLOSED`), `PlayerStateMachine`, `Media3PlayerAdapter` (HLS/DASH/Progressive, track selection, Wi-Fi bitrate cap, `isConnected` tied strictly to `STATE_READY`, lifecycle cleanup in `closePlayer()` and `onCleared()`), `PlaybackUrlPolicy` (empty-by-default authorized host allowlist), `PlaybackRedirectValidator` (validates every redirect hop including HTTPS-to-HTTPS cross-host redirects, downgrades, malformed locations, loops, and hop limits), and `PlayerScreen` that renders `PlayerView`/controls only when actually connected.

## Architecture

Pure Kotlin + Jetpack Compose + AndroidX Media3 (no Rust, Cargo, JNI, or NDK).

- `app/src/main/java/com/sarim/jiotvplus/mobile/AppContainer.kt` — manual dependency container.
- `app/src/main/java/com/sarim/jiotvplus/mobile/MainViewModel.kt` — predictable `StateFlow` UI state & player lifecycle ownership.
- `app/src/main/java/com/sarim/jiotvplus/mobile/core/{network,storage,ui}` — transport abstraction, host policy, encrypted/plain storage, AMOLED theme & shared components.
- `app/src/main/java/com/sarim/jiotvplus/mobile/feature/{auth,catalogue,epg,search,favourites,player,settings}` — typed contracts, DTOs, repositories, state machines & Media3 adapter.
- `app/src/main/java/com/sarim/jiotvplus/mobile/ui/screens/` — modular Compose screens (`Home`, `LiveAndEpg`, `Search`, `SavedAndSettings`, `Player`).

## Documentation

- [`docs/implementation-status.md`](docs/implementation-status.md) — living status ledger (CI-verified, mocked, blocked, remaining work).
- [`docs/evidence-reconciliation.md`](docs/evidence-reconciliation.md) — reconciled findings across all static docs, repackaging indicators, contradictions, and safe independent scope.
- [`docs/JIOTVPLUS_COMPLETE_APK_ANALYSIS.txt`](docs/JIOTVPLUS_COMPLETE_APK_ANALYSIS.txt) — complete JADX + apktool static analysis report for the supplied APK.
- [`docs/base-apk-audit.md`](docs/base-apk-audit.md) — consolidated original APK identity and static findings.
- [`docs/reverse-engineering.md`](docs/reverse-engineering.md) — evidence ledger and analysis boundaries.
- [`docs/authentication-flow.md`](docs/authentication-flow.md) — OTP, token exchange, session, and App Check evidence.
- [`docs/catalogue-and-epg-flow.md`](docs/catalogue-and-epg-flow.md) — catalogue, search, guide, and Remote Config evidence.
- [`docs/playback-flow.md`](docs/playback-flow.md) — playback request, Media3 player, and DRM evidence boundaries.
- [`docs/mobile-implementation-architecture.md`](docs/mobile-implementation-architecture.md) — staged phone-first architecture plan.

## Build & Tests

Requirements: JDK 17, Android SDK Platform 35, Build Tools 35.0.0, Gradle 8.9.

```bash
gradle :app:testDebugUnitTest :app:assembleDebug --stacktrace
```

GitHub Actions (`.github/workflows/android.yml`) runs unit tests and the debug build on pushes and pull requests, uploading both `unit-test-reports` and `JioTVPlus-Mobile-debug`.

## Legal and Security Boundaries

This is an independent, unofficial compatibility project. It does not contain the original APK, extracted proprietary assets, signing keys, tokens, credentials, or copied source code. `usesCleartextTraffic` is `false`, `network_security_config.xml` enforces HTTPS-only system trust anchors, and `PlaybackUrlPolicy` defaults to an empty authorized-host allowlist. Do not bypass authentication, App Check, subscriptions, or DRM.
