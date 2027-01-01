# Evidence Reconciliation — JioTVPlus-Mobile

This document reconciles the six earlier static-analysis markdown documents (`docs/base-apk-audit.md`, `docs/reverse-engineering.md`, `docs/authentication-flow.md`, `docs/catalogue-and-epg-flow.md`, `docs/playback-flow.md`, `docs/mobile-implementation-architecture.md`) against the full JADX + apktool static report ([`JIOTVPLUS_COMPLETE_APK_ANALYSIS.txt`](JIOTVPLUS_COMPLETE_APK_ANALYSIS.txt)).

> **Critical boundary:** **Zero** runtime execution, network capture, live licence acquisition, or device testing has been performed. Every technical finding below is **static analysis only** and must not be represented as runtime-verified behaviour.

---

## 1. Baseline APK Identity

| Attribute | Value (Static) |
| --- | --- |
| Package name | `com.jio.media.jiotvplus` |
| App label / flavor | `Jiotv+: LiveTV & OTT` (`composeApp_ATV_PRODRelease`) |
| Version / versionCode | `6.0.10` / `6010` |
| SHA-256 | `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384` *(replaces malformed 66-char hash noted in `base-apk-audit.md`)* |
| Size / ZIP entries | `31,825,781` bytes / `1,294` entries |
| SDK levels | `minSdk 23`, `targetSdk 35`, `compileSdk 37` (Java 17) |
| ABIs / native libs | `arm64-v8a`, `armeabi-v7a` — only `libandroidx.graphics.path.so` (0 custom JNI/Rust/NDK libs) |
| DEX layout | 5 DEX files (`classes.dex`–`classes4.dex`: `dex\n035`; `classes5.dex`: `dex\n038`), 42,734 classes, 248,371 methods |

---

## 2. Findings Supported by Multiple Static Sources

All seven documents consistently report (statically):

- Kotlin Multiplatform (`2.2.0`) + Compose Multiplatform (`1.8.2`), Material 3, AndroidX Activity/Lifecycle/Navigation, and **Media3/ExoPlayer `1.9.4`**.
- **Ktor Client** (`io.ktor` in `classes5.dex`) as the active HTTP layer used by traced API client methods, plus `kotlinx.serialization` and Gson (Remote Config models). Retrofit symbols exist in the APK but were not used by traced `C0401p2` methods.
- Room (`2.8.4`) for analyticslib databases, DataStore (`1.0.0`), WorkManager (`2.9.0`), Dagger/Hilt (`2.56.1`), and Firebase (Analytics, Crashlytics, Remote Config, App Check + Play Integrity).
- Manifest flags: optional Leanback declaration, `usesCleartextTraffic=true`, missing `networkSecurityConfig`, `allowBackup=false`, `largeHeap=true`, exported `MainActivity` and `GlobalSearchVoiceReceiver`, and STB provider query `com.jio.stbpushservice.SubscriberIdProvider2`.
- High-level request families for OTP authentication, configuration, catalogue/live channels, EPG, search, user lists, and playback authorization, plus a Media3 HLS/DASH/Progressive player pipeline.

---

## 3. Findings Supported Only by `JIOTVPLUS_COMPLETE_APK_ANALYSIS.txt`

The earlier lightweight static pass lacked JADX/apktool output. The following were observed **only** in the complete report:

- **AOSP debug/test-key signature** (`META-INF/CERT.RSA`: `CN=Android`, `EMAILADDRESS=android@android.com`, `SHA1withRSA`, serial `936eacbe07f201df`).
- **Mixed DEX versions** (`dex\n035` in `classes`–`classes4`, `dex\n038` in `classes5`).
- **Injected `A2.*` helper classes** and the `J1.X6.a()` player hook.
- **Full 41-method endpoint table** and `AppBuildConfig` host list.
- **Widevine DRM callbacks**: `DefaultDrmSessionManager.Builder`, `C.WIDEVINE_UUID`, `FrameworkMediaDrm.DEFAULT_PROVIDER`, `algo==3` (Vualto `p125y2.r`), `algo==15` (Nagra `p125y2.q`), and default `DefaultDrmSessionManagerProvider`.
- **SPKI certificate pinning** (`p028e2.c`), domain allowlist regex (`n2.d`), STB AIDL Binder (`com.media.jio.sso.stb`), and 96 MB `SimpleCache` (`trailer_precache`).
- **`p061l0/p.j` platform-mapping defect**: maps everything except `android_tablet` (including `ANDROID_PHONE`) to `"androidtv"`, while `AppBuildConfig.platformHeader` is hardcoded `"smartandroidtv"` (`ATV_PROD` flavor).
- **Exact build metadata** (`version-control-info.textproto` commit `b7bd73cd10e65c2010ffb8d687d2f7c312aea3c2`, Gradle `8.13`, AGP `8.8.1`).
- Leftover `TestingCorousel.kt` (`Wc.java`), plaintext `SharedPreferences("jiotv_plus_prefs")`, `AnalyticsLib.enableLogging(true)`, and `profileable shell=true`.

---

## 4. Potentially Injected or Modified APK Components

Do **not** treat these components as representative of the unmodified official production APK:

1. **Test-key signing** — `META-INF/CERT.RSA` uses the public AOSP test key rather than a vendor release certificate.
2. **Mixed DEX format** — `classes5.dex` (application code) uses `dex\n038` while the other four DEX files use `dex\n035`, consistent with post-build patching or re-dexing.
3. **Unobfuscated `A2.*` classes** — `A2.QualityBoost`, `A2.GestureController`, `A2.GestureHudHide`, and `A2.ResizeReset` sit alongside R8-obfuscated classes in package `A2`.
4. **Player injection hook** — `J1.X6.a()` (`PlayerManager.android.kt:170`) calls `A2.QualityBoost.boostMeter(...)` (forcing `initialBitrateEstimate = 15,000,000` bps) and `A2.QualityBoost.boostPlayer(exoPlayer)` (setting max video size/bitrate to `Integer.MAX_VALUE`).

---

## 5. Contradictions Between Earlier Docs and Complete Report

| Topic | Earlier 6 Markdown Docs | `JIOTVPLUS_COMPLETE_APK_ANALYSIS.txt` | Resolution |
| --- | --- | --- | --- |
| **APK SHA-256** | `base-apk-audit.md` noted a malformed 66-char hash | 64-char SHA-256 `01f4e6c0...` | Use the valid 64-char SHA-256 |
| **Widevine / DRM** | Stated `DefaultDrmSessionManager.Builder` and licence acquisition were unconfirmed | Statically confirms builder, Widevine UUID, Vualto (`algo==3`), Nagra (`algo==15`), default provider | Update status to **statically observed, runtime-unverified** |
| **Signing / repackaging** | Stated signing and modification checks were not performed | Documents all 4 repackaging indicators above | Treat supplied APK as **potentially modified** |
| **Phone classification** | Highlighted phone device marker in OTP send/verify as positive evidence | Documents hardcoded `"smartandroidtv"` header and `p061l0/p.j` mapping phones to `"androidtv"` | Do **not** assume backend accepts phone headers |
| **Decompiler coverage** | Noted JADX/apktool were unavailable | Used JADX (26,184 units, 493 errors) + apktool 3.0.3 | Keep 493 JADX error units flagged as incomplete |

---

## 6. Unverified API Endpoints and Response Structures

All observed hosts match `^https://[a-z0-9.-]+\.(media\.jio\.com|jiomedia\.net|cdn\.jio\.com)(/.*)?$`. No hardcoded keys or secret constants are reproduced here.

- **Config**: `/config/v1`, `/config/v1/inappconfig` (`content-jiotvplus.media.jio.com`)
- **Auth / OTP / Token**: `/apis/v3.2/stbotplogin/sendotp`, `/verifyotp`, `/userservice/apis/v1/loginotp/exchangetoken`, `/tokenservice/apis/v2/refreshtoken`, `/idamservice/apis/v1/refreshtoken`
- **Catalogue / EPG / Search**: `{apiBase}/screen/v2/*`, `/metadata/v2/livechannels*`, `/search/v1|v3/*`, `{userBase}/recommendation/v2|v3/*`
- **User / Account**: `/user/v2/{favorite,watchlist,reminder,resumewatch,subscription,freetrial,checkdevicestatus,addon/removedevice,preferences}`
- **Playback**: `POST /playback/v2/{id}`, `/playback/v2/trailer/{id}`

**Unverified at runtime:** live `/config/v1` payload, active `apiBasePath`/`userSpecifcApiBasePath`/`wvProxyUrl` values, exact JSON error envelopes, pagination tokens, cache TTLs, and required secret/header material.

---

## 7. Authentication, Token Lifecycle & Backend Authorization Limits

- OTP send/verify (`g0`/`k0`), token exchange (`h`), access-token refresh (`W`), and SSO refresh (`X`) exist statically. STB AIDL Binder (`com.media.jio.sso.stb`) is TV-only and irrelevant to independent mobile clients.
- `AppCheckInitializer` installs `PlayIntegrityAppCheckProviderFactory` (debug uses reflective `DebugAppCheckProviderFactory`). **This app must not bypass, spoof, or disable App Check or Play Integrity.**
- **Unverified limitations:** token TTLs, exact status codes driving refresh, whether `x-platform` accepts mobile values vs `smartandroidtv`, whether App Check is mandatory on every endpoint, and `DeviceStatusData.playbackAllowed` / `isJioNetwork` enforcement on non-Jio networks.

---

## 8. Playback & DRM Uncertainties

- Media3 `1.9.4` supports HLS, DASH, and Progressive media sources. Static code shows `C.WIDEVINE_UUID` with Vualto (`algo==3`), Nagra (`algo==15`), and default multi-session DRM providers, plus a 3-retry / 1s retry policy (`C2922f`).
- **Unverified:** full meaning of `algo` values (`3, 4, 5, 6, 8, 15`), per-channel L1 vs L3 and HDCP requirements, whether `algo 5/8` forcing `devicetype="tv"` rejects phones, and whether live Widevine licence acquisition authorizes an independent client.
- **Boundary:** Never bypass DRM or assume presence of Media3/Widevine classes implies playback authorization.

---

## 9. What Can Safely Be Implemented Independently

1. Pure Kotlin + Jetpack Compose + Material 3 phone-first app (no Rust, JNI, or NDK).
2. Clean modular architecture: `core/{model,network,storage,ui}`, `feature/{auth,catalogue,epg,search,favourites,player,settings}`.
3. Hardened defaults: `usesCleartextTraffic="false"`, strict `networkSecurityConfig`, encrypted token-storage abstraction, zero hardcoded credentials or proprietary assets.
4. Typed DTOs, API transport abstractions, repository interfaces, ViewModels, predictable UI state, and clearly labeled sanitized mock fixtures for development and unit tests.
5. AndroidX Media3 player architecture (lifecycle, orientation, controls, track selection hooks, network/error states) consuming abstract authorized playback models.
6. Comprehensive JVM unit tests and GitHub Actions CI (`testDebugUnitTest` + `assembleDebug` + artifacts).
