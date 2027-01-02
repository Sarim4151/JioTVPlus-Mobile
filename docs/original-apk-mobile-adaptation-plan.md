# Original APK Mobile Adaptation Plan — JioTV+ 6.0.10

> **Stage:** Investigation & planning only (no APK, DEX, Smali, or original app code has been modified in this stage).
> **Repository:** `Sarim4151/JioTVPlus-Mobile` · **Branch:** `analysis/deep-apk-flow`
> **Historical analysis baseline commit:** `76a0036bc59a3fb2cbb524d1d98d2ee254dd75f5`
> **Latest CI-verified commit:** `be1d8e9a82cc86eacd7fae212936f9f33abc6146` — PR workflow run **`53271802946`** passed (unit tests and debug APK build succeeded).
> **PR #2:** Kept open, draft, and unmerged. `main` untouched.
> **Static vs Runtime separation:** All APK findings below are **static evidence only** (from `docs/` and direct `apktool` decode of `/sdcard/Download/Telegram/base.apk`, SHA-256 `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384`). **Zero** live authentication, backend authorization, Widevine DRM licensing, or physical-device streaming has been runtime-verified.

---

## Executive Summary & Core Recommendation

- **Recommended strategy:** **Approach B — Targeted Smali/DEX UI-only modification** (layered on Approach A's manifest/resource compatibility checks), **not** Approach C (full source rebuild).
- **Can the original streaming implementation realistically be retained?** **Conditionally yes — statically supported, runtime-unverified.** The original APK (`com.jio.media.jiotvplus` `6.0.10` / `versionCode 6010`) already contains a complete, self-contained KMP + Compose + Ktor + Media3 `1.9.4` + Widevine pipeline with **zero custom JNI/Rust/NDK libraries**. Retaining its untouched DEX code avoids rewriting authentication, App Check, catalogue, EPG, entitlement, and DRM subsystems. However, **this conclusion cannot be finalized until runtime behaviour is verified on target devices** and compared against an unmodified official APK if available.
- **Binary availability & direct verification update:** `/sdcard/Download/Telegram/base.apk` (`31,825,781` B, SHA-256 `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384`) was located locally and decoded strictly into a scratch directory outside the Git repository using `apktool` (never copied or committed). It matches the audited baseline byte-for-byte. No separate unmodified official Play Store APK or second phone build is present for diffing.

---

## 1. Recommended Architecture (Before / After)

Preserve the original DEX runtime subsystems unchanged and restrict adaptation strictly to **phone-oriented UI, navigation, orientation, and touch-interaction boundaries**. Keep the current Kotlin/Compose repository work intact as reusable reference/tooling until a final decision is made.

```mermaid
flowchart TD
    subgraph BEFORE["Before: Audited JioTV+ 6.0.10 (TV-oriented ATV_PROD)"]
        B_APP["JioTvPlusApplication.onCreate()"]
        B_AC["AppCheckInitializer (Play Integrity)"]
        B_RC["RemoteConfigManager + n2.d + p028e2.c"]
        B_ACT["MainActivity (singleTask)"]
        B_UI["J1.T0.f2766a Compose Tree (TV rails, D-pad keys, forced LANDSCAPE for ANDROID_TV)"]
        B_VM["J1.U5 Main ViewModel"]
        B_NET["J1.C0401p2 (41 Ktor methods) + C0412q2"]
        B_PLAY["J1.X6.a -> p125y2.C2927k -> ExoPlayer 1.9.4 + Widevine (algo 3 / 15 / default)"]
        B_INJ["Injected A2.* helpers (QualityBoost hook in J1.X6.a)"]
        B_APP --> B_AC
        B_APP --> B_RC
        B_ACT --> B_UI
        B_UI --> B_VM
        B_VM --> B_NET
        B_VM --> B_PLAY
        B_PLAY -. "present in audited build" .-> B_INJ
    end

    subgraph AFTER["After: Targeted Mobile Adaptation (Original Runtime Preserved)"]
        A_APP["JioTvPlusApplication.onCreate() — UNCHANGED"]
        A_AC["AppCheckInitializer — UNCHANGED"]
        A_RC["RemoteConfigManager + n2.d + p028e2.c — UNCHANGED"]
        A_ACT["MainActivity — UNSPECIFIED orientation / phone insets"]
        A_SEL{"Screen-width / layout selector"}
        A_PHONE["Phone Compose layout + touch controls + gestures (ADAPTED)"]
        A_TV["Existing TV navigation & D-pad (PRESERVED for large screens)"]
        A_VM["J1.U5 Main ViewModel — UNCHANGED"]
        A_NET["J1.C0401p2 (Ktor) — UNCHANGED"]
        A_PLAY["J1.X6.a -> p125y2.C2927k -> ExoPlayer 1.9.4 + Widevine — UNCHANGED"]
        A_APP --> A_AC
        A_APP --> A_RC
        A_ACT --> A_SEL
        A_SEL -- "narrow phone screen" --> A_PHONE
        A_SEL -- "large / TV screen" --> A_TV
        A_PHONE --> A_VM
        A_TV --> A_VM
        A_VM --> A_NET
        A_VM --> A_PLAY
    end
```

---

## 2. Original APK Identity & Verified Technical Baseline

| Property | Value (from `docs/`) |
| --- | --- |
| Package / label | `com.jio.media.jiotvplus` / `Jiotv+: LiveTV & OTT` |
| Flavor / version | `composeApp_ATV_PRODRelease` / `6.0.10` (`versionCode 6010`) |
| SHA-256 | `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384` |
| Size / entries | `31,825,781` B / `1,294` ZIP entries (no embedded `.apk`/`.jar`/`.zip`) |
| Build toolchain | KMP `2.2.0`, Compose Multiplatform `1.8.2`, Gradle `8.13`, AGP `8.8.1`, Java `17`, Git rev `b7bd73cd10e65c2010ffb8d687d2f7c312aea3c2` |
| SDKs / ABIs | `minSdk 23`, `targetSdk 35`, `compileSdk 37`; ABIs `arm64-v8a` & `armeabi-v7a` only |
| Native libraries | **Only** `libandroidx.graphics.path.so` (both ABIs) — **0 custom JNI/Rust/NDK libraries** |
| DEX layout | 5 DEX files (42,734 classes, 248,371 methods): `classes.dex`–`classes4.dex` (`dex\n035`), `classes5.dex` (`dex\n038` — mixed version) |
| Leanback feature | `<uses-feature android:name="android.software.leanback" android:required="false"/>` (all 15 `<uses-feature>` entries are `required="false"`) |

---

## 3. Exact Original Classes, Methods & Preservation Classification

Classification legend:
- **1 — Retain unchanged**
- **2 — UI adaptation only**
- **3 — Small compatibility modification**
- **4 — Unknown / requires additional evidence**

| Area | Exact Classes / Methods / Call Paths | Class | Rationale |
| :--- | :--- | :---: | :--- |
| Application init | `com.jio.jioplay.jiotvplustwo.JioTvPlusApplication.onCreate()` → `p061l0.D.f27269a`, Crashlytics, `RemoteConfigManager.initialize(false)`, `M0.b.f5470b = new C0233a(...)`, `n2.d`, `p115w2.b`, Coil 3, `AnalyticsLib` | **1** | Core runtime wiring; must not be rewritten |
| App Check & Play Integrity | `appcheck.AppCheckInitializer.initialize(this, false)` → `FirebaseApp.initializeApp` → `PlayIntegrityAppCheckProviderFactory.getInstance()` | **1** | Security boundary; never bypass or remove |
| Login & OTP auth | `J1.C0401p2.g0(...)` (`LJ1/k2.invokeSuspend`) `POST /stbotplogin/sendotp`; `C0401p2.k0(...)` (`LJ1/R5.invokeSuspend`) `POST /stbotplogin/verifyotp`; `C0401p2.h(...)` `POST /loginotp/exchangetoken`; `AbstractC0422r2.a(status, body)` | **1** | Existing Ktor auth stack; earlier trace shows explicit phone marker in `g0`/`k0` |
| Session persistence & token refresh | `p115w2.b` → `SharedPreferences("jiotv_plus_prefs")`; `C0401p2.W(...)` (`v2/refreshtoken`); `C0401p2.X(...)` (`refreshtoken`, SSO); STB-only `sso.a` → `com.media.jio.sso.stb` (`I2.c`) | **1** | Keep intact; do not alter token semantics. Note: plaintext prefs are a pre-existing vendor characteristic |
| Home, navigation & orientation | `MainActivity` (`singleTask`) hosting `J1.T0.f2766a`; `J1.U5` (main ViewModel); `J1.R9` (`R9.f2703e` deep-link bus, `p032f2.{a..g}`); `config.RemoteConfigManager.parseAtvConfig()`; `config.RailType` | **2** | Primary adaptation target: phone navigation, touch layouts, responsive portrait/landscape handling |
| Catalogue loading | `C0401p2`: `l` (`/screen/v2/carousal`), `n` (`/screen/v2/channelhome`), `J` (`/screen/v2/{screenId}`), `m` (`/screen/v2/category/{catId}`), `L`/`v`/`V` (`recommendation/v2|v3`), `C` (`/metadata/v2/livechannels`), `q`, `s`; `models.Channel` (43 nullable fields) | **1** | Retain data/API layer unchanged; only adapt Compose rail rendering |
| EPG & programme info | `C0401p2`: `/metadata/v2/livechannels/epg`, `t` (`/filters`), `M` (`/tvguidefilters`), `o` (`/filters/genre`); `epg.model.EpgProgramModel` | **1** (UI: **2**) | Retain EPG requests & models; adapt guide presentation for narrow screens |
| Search & discovery | `C0401p2`: `d0` (`/search/v1/auto`), `e0` (`/search/v1|v3/search`), `U` (`/search/v1/langgenre`), `f0` (`/search/v1/content`); `GlobalSearchVoiceReceiver` → `p032f2.e(query)` | **1** (UI: **2**) | Retain search API calls; add phone-friendly touch input |
| Channel selection | `J1.U5.S2(digit)` / `O2(+1/-1)` (400 ms throttle) → `J1.U5.D0` → `LJ1/p2.y` | **4** | Full UI-tap → `U5.D0` → stream-selection call chain is not completely mapped statically (493 JADX errors) |
| Playback authorization | `C0401p2.y(...)` `POST {userBase}/playback/v2/{id}` (`PlaybackRequest` → `PlaybackResponse`); `C0401p2.K(...)` (`trailer/{id}`) | **1** | Keep original playback authorization request intact; do not spoof device fields |
| HLS / DASH / Progressive & Media3 | `J1.X6.a(...)` (`PlayerManager.android.kt:170`) → `p125y2.C2927k.b(...)` → `HlsMediaSource` / `DashMediaSource` / `ProgressiveMediaSource`; `p028e2.d`/`b` (UA `"JioTV.Plus"`, SPKI pin `p028e2.c`); `composables.N1` preview player; `p125y2.n` (`SimpleCache` 96 MB); teardown `J1.D6` / `MainActivity.onStop()` → `X6.f3245a.c()` | **1** (controls: **2**) | Retain Media3 pipeline & SPKI pinning unchanged; adapt touch player overlay/controls only |
| DRM / Widevine | `p125y2.C2927k`, `C.WIDEVINE_UUID`, `FrameworkMediaDrm.DEFAULT_PROVIDER`, `DefaultDrmSessionManager.Builder`; `algo==3` (Vualto: `p125y2.t` + `p125y2.r`), `algo==15` (Nagra: `p125y2.q`), default (`DefaultDrmSessionManagerProvider`, `multiSession=true`), retry `p125y2.C2922f` | **1 / 4** | Statically present and must be retained untouched; runtime licence acceptance & full `algo` enum (`3,4,5,6,8,15`) remain unverified |
| Favourites & settings | `C0401p2`: `u`/`Y` (`favorite`), `Q`/`a` (`watchlist`), `G`/`b0`/`f0` (`reminder`), `H`/`j`/`e0` (`resumewatch`), `M` (`data/content/{type}/{id}`); deep link `open.settings` → `p032f2.g` | **1** (UI: **2**) | Keep API calls unchanged; adapt touch list/settings presentation |
| Subscription / entitlement / parental control | `C0401p2`: `P` (`subscription`), `a` (`freetrial`), `e` (`checkdevicestatus`), `Y` (`removedevice`), `D`/`b0` (`preferences`), `i0`/`l0` (`parentalcontrolsend|verify`), `I()` | **1** | Security/entitlement enforcement; never bypass or weaken |
| Screen / platform classification | `J1.C0233a` (diagonal `<7"` → `ANDROID_PHONE`, `>=7"` → `ANDROID_TABLET`); `p061l0/p.j` (maps non-tablet incl. `ANDROID_PHONE` → `"androidtv"`); `AppBuildConfig.platformHeader = "smartandroidtv"` | **3 / 4** | **Do not modify backend classification** to spoof devices; verify carefully whether UI-only layout selection avoids touching backend headers |

---

## 4. What Should NOT Be Reimplemented

Do **not** rewrite or replace:
- `J1.C0401p2` / `C0412q2` Ktor networking, `n2.d` domain allowlist, or `p028e2.c` SPKI pinning.
- OTP send/verify/token exchange/refresh (`g0`, `k0`, `h`, `W`, `X`) or `AppCheckInitializer` (Play Integrity).
- Catalogue, EPG, search, favourites, watchlist, reminder, resume-watch, subscription, or parental-control backend calls.
- `p125y2.C2927k` Media3 source selection, `p125y2.{r,q,t,C2922f}` Widevine DRM callbacks, or `p125y2.n` `SimpleCache`.

The existing Kotlin/Compose reconstruction code in `app/` remains preserved as reusable architecture/UI reference until the APK adaptation path is confirmed on a real APK binary.

---

## 5. Verification of Previous Mobile Adaptation Findings

| Prior Strategy Claim | Status Against Current `docs/` Evidence |
| --- | --- |
| Make Leanback optional (`required="false"`) | **Confirmed in decoded `AndroidManifest.xml:9`** — all 15 `<uses-feature>` entries are `android:required="false"`. `MainActivity` (`line 56`) handles `orientation|screenSize|screenLayout|smallestScreenSize|uiMode|density`. Must be preserved on any repackage. |
| Use existing phone-oriented `HomeScreen` when `smallestScreenWidthDp < 600` | **Partially confirmed in real smali:** `HomeScreen.kt` **does exist** inside `base.apk` (`smali_classes5/J1/Z7.smali:879` `HomeScreen.kt:74` and `smali_classes5/Y1/I.smali:230` `HomeScreen.kt:93`). However, `smallestScreenWidthDp` does **not** appear in `smali_classes5` (0 matches). Instead, `res/` has `sw600dp` / `w600dp-land` / `w320dp-land` resource qualifiers, and `smali_classes5/J1/a.smali` classifies `ANDROID_TV`, `ANDROID_TABLET`, and `ANDROID_PHONE` (lines `39, 209, 215, 270`). |
| Preserve existing TV navigation for larger screens | **Sound design principle** — conditional layout routing should keep D-pad/TV navigation (`S2`, `O2`, `J3`, `M3`) intact for large screens. |
| Do not modify backend/device classification (e.g., `J1.U5`) to force phone compatibility | **Confirmed.** `J1.U5` is the main ViewModel/state holder; backend platform mapping lives in `p061l0/p.j` and `AppBuildConfig.platformHeader`. Keep backend classification untouched. |

---

## 6. Comparison of the Three Adaptation Strategies

| Criterion | A. Minimal APK Adaptation | B. Targeted Smali/DEX Modification *(Recommended)* | C. Rebuild from Reconstructed Source |
| :--- | :--- | :--- | :--- |
| Preserves original auth, Ktor, Media3, Widevine, App Check | Yes | Yes | No (must reimplement or fail closed) |
| Phone UI & touch navigation quality | Limited (manifest/resources only; cannot fix Compose layout code) | **High** (modifies only Compose layout/navigation/orientation branches) | Highest in theory, blocked in practice |
| Maintenance & diff footprint | Very low | Low–medium (small, isolated smali patches) | Very high |
| Feasibility without original source/Gradle | High | **High** (once target `base.apk` is available) | **Not feasible** (R8-obfuscated, 493 JADX errors, missing Gradle/keys/secrets) |
| Risk to streaming/DRM | Lowest | Low (if auth/net/DRM classes remain untouched) | Extreme (backend & DRM unverified) |

**Recommendation:** Use **Approach B** (with Approach A's manifest/resource rules as the baseline) once the clean target APK is available. Do **not** attempt Approach C.

---

## 7. Integrity, Repackaging, Signing & Split-APK Considerations

The audited `base.apk` exhibits **4 confirmed static repackaging indicators** (`evidence-reconciliation.md:53-58`):
1. **AOSP debug/test-key signature** (`META-INF/CERT.RSA`: `CN=Android`, `SHA1withRSA`, serial `936eacbe07f201df`).
2. **Mixed DEX versions**: `classes.dex`–`classes4.dex` are `dex\n035`; `classes5.dex` (app code) is `dex\n038`.
3. **Unobfuscated injected helpers in `A2/`**: `A2.QualityBoost`, `A2.GestureController`, `A2.GestureHudHide`, `A2.ResizeReset`.
4. **Player injection hook**: `J1.X6.a()` calls `A2.QualityBoost.boostMeter(...)` (`15,000,000` bps initial estimate) and `A2.QualityBoost.boostPlayer(exoPlayer)` (`Integer.MAX_VALUE` video size/bitrate caps).

Implications:
- **Unknown provenance:** Without comparing against an unmodified official Play Store APK, we cannot prove whether additional changes exist inside `classes5.dex`.
- **Signing & update installs:** Re-signing with any key other than the installed APK's certificate prevents in-place updates over an existing install (requires clean uninstall/reinstall and loses app data).
- **Play Integrity / App Check:** Re-signing changes the APK certificate digest, which can cause Play Integrity / App Check / SPKI-adjacent backend checks to reject the client at runtime.
- **Splits & ABIs:** The audited `base.apk` is standalone (`0` embedded APKs/splits) with `arm64-v8a` and `armeabi-v7a` only (`libandroidx.graphics.path.so`). If a future official build ships split APKs (`split_config.arm64_v8a`, density/language splits), all required splits must be preserved and re-signed with the same key.
- **No secrets or APKs in Git:** Never commit the APK, extracted proprietary assets, signing keys, tokens, or hardcoded credentials.

---

## 8. Known Risks & Missing Evidence

- **Unmodified Play Store APK absent:** `/sdcard/Download/Telegram/base.apk` matches the audited SHA-256 (`01f4e6c0...`) and confirms `A2.{QualityBoost, GestureController, GestureHudHide, ResizeReset}` directly in smali, including `QualityBoost.boostMeter` (`0xe4e1c0` = `15,000,000` bps) and `boostPlayer` (`0x7fffffff` caps). No unmodified vendor APK is available to diff for other changes inside `classes5.dex`.
- **493 JADX decompilation errors:** Complex Compose lambdas/coroutines (including exact `U5.D0` paths) require targeted smali inspection.
- **Zero runtime verification:** Live `/config/v1`, OTP exchange, App Check enforcement, `x-platform` acceptance, `DeviceStatusData.playbackAllowed`/`isJioNetwork`, token TTLs, full `algo` enum, Widevine L1/L3/HDCP policy, and `A2.*` runtime effects are all unverified.
- **CI status:** Independent CI workflow run **`53271802946`** on commit `be1d8e9a82cc86eacd7fae212936f9f33abc6146` **passed** (unit tests including the Mockito `RedirectValidatingHttpDataSourceTest` fix and debug APK build succeeded).

---

## 9. Staged Implementation Sequence

1. **Stage 1 — Baseline binary verification (static complete):** `/sdcard/Download/Telegram/base.apk` verified byte-for-byte against SHA-256 `01f4e6c0...`; `AndroidManifest.xml`, `A2.*` helpers, `HomeScreen.kt` references, and `J1/a.smali` inspected via `apktool` in scratch. Diffing against an unmodified official Play Store APK remains unavailable.
2. **Stage 2 — Smali UI mapping (in progress — see [`docs/original-apk-phone-ui-map.md`](original-apk-phone-ui-map.md) and [`docs/original-apk-ui-patch-spec.md`](original-apk-ui-patch-spec.md)):** Traced `J1/L9.j`'s `v77` (`isTv`) through `H7.a` (`PlayerTabsContent.kt:237`) → `h6;->n:Z` (`PlayerTabsContent.kt:953`) and `P.a` (`CastDetailOverlay.kt:67`) → `LR1/U;->b:Z` (`CastDetailOverlay.kt:296`; `composables/G` confirmed pure recomposition boilerplate). `HomeScreen.kt:74` uses `DrawerState`. **No safe, isolated phone-only Smali patch is proven yet** — do not edit Smali until leaf layout calls are mapped.
3. **Stage 3 — Minimal UI/manifest patch set:** Keep `leanback` `required="false"`, apply narrow-screen phone layout/navigation/touch-gesture improvements, preserve D-pad TV navigation for large screens, and leave auth/catalogue/EPG/DRM bytecode untouched.
4. **Stage 4 — Reproducible patch tooling (no APK committed):** Store only clean, documented patch scripts/diffs (never proprietary APK bytes, assets, or signing keys) with deterministic build/verification checks.
5. **Stage 5 — Runtime boundary validation (outside automated CI):** Verify legitimate sign-in, catalogue, EPG, touch navigation, orientation, and authorized playback on the owner's authorized device/account without bypassing App Check, entitlements, or DRM.
