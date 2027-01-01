# Supplied JioTV+ APK — consolidated static audit ledger

Status: **partial evidence ledger; exhaustive re-audit pending recovery of the original APK bytes**.

This document consolidates all findings already established from the owner-supplied JioTV+ 6.0.10 APK. It is intended to prevent repeated APK uploads for ordinary project continuation. The original APK is deliberately not committed: it is a proprietary third-party application. The owner should retain one local copy and only re-upload it if the original bytes are needed for a deeper pass or a new comparison.

## 1. Source artifact identity

| Field | Recorded value |
|---|---|
| Original filename used during analysis | `base.apk` |
| Package | `com.jio.media.jiotvplus` |
| Version | 6.0.10 (versionCode 6010) |
| Minimum SDK | 23 |
| Target SDK | 35 |
| Recorded size | 31,825,781 bytes |
| SHA-256 | `01f4e6c06b60a5226839c6c39ff1a757786061292370be20cd78e6817820c22384` |
| DEX files | 5 |
| App-owned namespace seen in DEX | `com.jio.jioplay.jiotvplustwo` |
| Application class | `com.jio.jioplay.jiotvplustwo.JioTvPlusApplication` |
| Launcher activity | `com.jio.jioplay.jiotvplustwo.MainActivity` (`singleTask`) |

**Important:** the recorded SHA-256 and size identify the previously inspected artifact. They have not been re-verified in the current runtime because the APK bytes are not currently mounted or present in the project repository.

## 2. Analysis method and confidence

The previous session used ZIP/manifest inspection, DEX string/type/class/field/method extraction, and a lightweight custom DEX instruction/call-reference parser. It did **not** use a complete JADX decompilation, full control-flow reconstruction, runtime instrumentation, traffic capture, or device execution. The environment did not have JADX, apktool, baksmali, or androguard available; a JADX binary download attempt failed.

Therefore:
- Method-level call relationships below are stronger than string-only guesses.
- A missing call in the custom scan is not proof that a feature is absent; reflection, generated code, indirect helpers, and unscanned call paths may exist.
- No private service endpoint, API key, signature, token, cookie, licence URL, or user data is reproduced here.
- No authentication, entitlement, App Check, device classification, or DRM bypass is proposed.

## 3. Manifest and application structure

- Android Leanback is declared optional (`required=false`). This only removes an install-time TV-feature requirement; it does not prove that every TV flow works on phones.
- The app is Compose-based.
- The dependency surface includes AndroidX Media3/ExoPlayer 1.9.4, Ktor/OkHttp, Retrofit symbols, Room, DataStore, and other Android libraries.
- Traced app-owned network request methods use Ktor. Retrofit is bundled, but the traced service path should not be attributed to Retrofit without additional evidence.
- No custom Rust library was identified in the supplied APK. Native libraries observed previously were associated with AndroidX/graphics paths, not a verified Rust service layer.

## 4. Authentication and session

### Phone OTP path
- `LJ1/p2.g0` constructs an OTP-send POST request and deserializes a `SendOtpResponse`.
- The request construction contains an explicit phone device marker and Android OS information.
- Coroutine worker `LJ1/k2.invokeSuspend` calls the send method.
- `LJ1/p2.k0` constructs the OTP verification request, including nested device information, and deserializes `VerifyOtpResponse`.
- The verification request also contains the phone device marker.
- Coroutine worker `LJ1/R5.invokeSuspend` calls the verification method.

**Conclusion:** phone-marked OTP request construction is directly evidenced. This is a positive mobile-compatibility signal for the authentication entry path only.

### Token/session lifecycle
- `LJ1/p2.h` exchanges a token and expects `JioTvPlusExchangeTokenResponse`, including access- and refresh-token fields.
- `LJ1/p2.X` constructs an SSO refresh request and expects `SsoTokenRefreshResponse`.
- A separate refresh-style method `LJ1/p2.W` exists; its exact relationship to the SSO refresh path was not fully mapped.
- `JioTvPlusApplication` reads a serialized `VerifyOtpResponse` from app preferences and extracts session/user identity fields for analytics context.
- `LJ1/U5` contains preference-backed session handling and SSO/subscriber/user metadata.

### App Check / integrity
- `JioTvPlusApplication.onCreate()` invokes `AppCheckInitializer.initialize()`.
- The app-owned initializer references Firebase App Check, a Play Integrity provider factory, and a debug provider factory.
- Do not remove, spoof, or work around App Check or account checks.

## 5. Catalogue, search, EPG and configuration

The Ktor request client `LJ1/p2` contains request methods covering:
- Dynamic and in-app configuration.
- Home/screen and channel-home data.
- Live channel catalogue.
- Search and autocomplete.
- Starcast search.
- Metadata and category data.
- EPG / TV-guide filters and programme guide data.
- Favourites, watchlist, reminders and resume-watching.
- Subscription status and device status/removal.
- Parental controls.

Observed typed response/model families include `ChannelListResponse`, `ScreenModel`, `ClassicTvGuideCategoriesResponse`, `TvGuideFilterResponse`, `EpgFilterResponse`, `ActiveSubscriptions`, `SearchAutocompleteResponse`, and `StarcastSearchResponse`.

The Channel model includes premium/open-to-non-Jio indicators, restrictions, playback type, pause state/message, and current/next programme metadata. These entitlement and restriction fields must be preserved in any replacement UI.

### Remote Config
- `JioTvPlusApplication.onCreate()` initializes Remote Config and calls fetch/activate.
- `MainActivity.onResume()` also triggers fetch/activate.
- `RemoteConfigManager` uses Firebase Remote Config, real-time update listeners, and local defaults.
- `parseAtvConfig()` deserializes ATV configuration into rail/page config models.
- TV-specific markers such as Android TV/smart Android TV appear in request/config code. The exact effect of each marker on backend authorization remains to be tested.

**Conclusion:** catalogue/EPG/config request families are present in the original app. Phone OTP does not establish phone catalogue authorization. Phone catalogue access remains unverified.

## 6. Playback and Media3

- `LJ1/p2.y` accepts a `PlaybackRequest` and expects a `PlaybackResponse`.
- `LJ1/U5.D0` calls the playback request method.
- `LJ1/X6.a` consumes a `PlaybackResponse` and creates ExoPlayer with a bandwidth meter.
- `composables.r5.<init>` builds an ExoPlayer pipeline with HTTP data source and cache data source, infers content type, creates Progressive/HLS/DASH MediaSources, attaches/prepares the player, and configures PlayerView.
- `LJ1/N1.b` configures load control, buffer durations, track selector, maximum video size/bitrate and force-lowest-bitrate behaviour.
- Player listeners report loading/playing state, tracks, video size and playback errors.
- Player teardown releases the player and clears/detaches the surface.
- `MainActivity.onResume()` calls Media3 play/setPlayWhenReady; `onStop()` pauses and clears play-when-ready.
- PlaybackResponse model supports HLS/M3U8 and DASH/MPD representations and contains ad-break, credit, FPS and related metadata.
- A separate trailer playback method exists.

**Conclusion:** the original app has a real Media3 playback pipeline and a typed playback request/response boundary. Backend acceptance of phone-originated playback remains unknown.

## 7. DRM evidence and uncertainty

- Media3 DRM library classes are bundled.
- JioTvPlusConfig contains Widevine-related fields.
- App-owned method `LJ1/X6.m` calls Android `MediaDrm.isCryptoSchemeSupported(...)`, constructs `MediaDrm`, reads a property, and releases it. This is a DRM capability probe.
- The previous lightweight app-owned invocation scan did not find direct calls to Media3 `MediaItem.DrmConfiguration.Builder` or `DefaultDrmSessionManager.Builder`.

**Correct conclusion:** licence configuration/acquisition is **unverified**, not proven absent. An indirect/helper/reflection route may exist. Do not infer working Widevine playback from the presence of Media3 DRM classes or Widevine config fields.

## 8. Product implications for this reconstruction

1. Keep phone OTP and session handling as an explicit authentication domain.
2. Keep App Check and device integrity intact.
3. Treat catalogue, EPG, favourites, watchlist and subscription status as separately verified service capabilities.
4. Preserve channel entitlement/restriction metadata; never convert a premium/blocked item into a playable item.
5. Use Media3 for playback, but only after a valid playback response and service authorization are obtained.
6. Keep DRM/licence handling behind an explicit verified boundary; never bypass it.
7. Never spoof Android TV identity to force access.
8. Do not commit original APK bytes, proprietary assets, credentials, private endpoints or tokens to the public repository.
9. Keep the current UI honest: no fake channels, programmes, guide entries, search results or playback.

## 9. What is still required for a truly exhaustive audit

The existing pass is broad but not a whole-app exhaustive reverse engineering report. A one-time deeper pass should be completed when the exact original APK is available again. It should cover:

- Every manifest component, exported flag, intent filter, permission, provider, receiver, service, metadata item, network security setting, backup rule and SDK/feature declaration.
- All five DEX files: complete package/class inventory, method and field inventory, inheritance/interfaces, annotations, call graph and cross-DEX references.
- Full decompilation of every app-owned class (including obfuscated packages) into a local, non-published working directory.
- All API request/response model schemas and serialization rules, with secret values and private service identifiers redacted from the public report.
- Auth/session transitions, token refresh, logout, expiry, account switching and error handling.
- Catalogue/search/EPG/personalisation/subscription/parental-control flows and all device-type decisions.
- Playback request construction, response parsing, media source creation, headers, cookies, redirects, cache, track selection, lifecycle, ad handling, subtitles and error recovery.
- DRM scheme, security-level requirements, licence acquisition, provisioning, key/session lifecycle and error paths, without publishing secrets or enabling bypasses.
- All resources, Compose/navigation routes, themes, drawables, layouts, strings, animations, fonts and assets; identify which assets are proprietary and must not be copied.
- Third-party SDKs, versions, native libraries, ABIs, licences, analytics/crash reporting, integrity checks and privacy implications.
- Static risk review: exported components, deep links, WebViews, file access, cleartext traffic, backup, logging, WebView bridges, certificate handling and secret storage.
- A final evidence matrix with status labels: verified by code, strongly indicated, model-only evidence, runtime-only unknown, not found in scan.
- Build/compatibility matrix for Android phones vs Android TV, explicitly separating installability, OTP, catalogue, playback and DRM.

## 10. Evidence sources and repository history

This ledger consolidates earlier analysis recorded in:
- `docs/reverse-engineering.md`
- `docs/authentication-flow.md`
- `docs/catalogue-and-epg-flow.md`
- `docs/playback-flow.md`
- `docs/mobile-implementation-architecture.md`

The original APK hash is the durable identity key. If a later upload has the same SHA-256, it is the same artifact and the existing findings can be reused without repeating the initial audit. If the hash differs, treat it as a new APK/version and compare it against this baseline.
