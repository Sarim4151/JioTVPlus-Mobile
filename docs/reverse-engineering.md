# APK analysis notes

## Input and handling

The supplied APK was inspected locally as an archive, through its binary Android manifest, and by reading DEX string/type/class tables. It is intentionally not committed to this public repository.

- SHA-256: `01f4e6c06b60a5226839c6c39ff1a757786061292370be20cd78e6817820c22384`
- Package: `com.jio.media.jiotvplus`
- Version name: `6.0.10`
- Version code: `6010`
- minSdk: 23
- targetSdk: 35

## Confirmed manifest findings

- The application class is `com.jio.jioplay.jiotvplustwo.JioTvPlusApplication`.
- The launcher activity is `com.jio.jioplay.jiotvplustwo.MainActivity`; it is exported and uses launchMode value 2 (`singleTask`).
- The manifest declares `android.software.leanback` with `required=false`.
- Touchscreen and several other hardware features are also optional declarations.
- The app requests Internet, network/Wi-Fi state, wake lock, audio recording, advertising ID, and additional platform/service permissions.
- The manifest contains a provider authority named `com.jio.stbpushservice.SubscriberIdProvider2`.
- This confirms that Leanback is not a hard install requirement in this APK. It does not establish that every TV-oriented screen or backend flow works on phones.

## Confirmed DEX structure

The APK contains five DEX files. The app-owned namespace is present in `classes5.dex`; the first four DEX files are dominated by other code.

The app-owned namespace includes:

- Root/application classes: `MainActivity`, `JioTvPlusApplication`, `Channel`, `ChannelListResponse`, `Product`, `Profile`, `ProfileSelectionConfig`, and `UITemplate`.
- Configuration: `EnvironmentConfig`, `AppBuildConfig`, `RemoteConfigManager`, `RemoteConfigKeys`, `PageConfig`, `RailConfig`, and `RailLayoutConfig`.
- Authentication/session model names: `SendOtpResponse`, `VerifyOtpRequest`, `VerifyOtpResponse`, `RefreshTokenData`, `RefreshTokenResponse`, and SSO request/response models.
- Playback/content model names: `PlaybackRequest`, `PlaybackResponse`, `ContentMetadataResponse`, `ScreenModel`, `UserContentDataResponse`, `TrailerResponse`, `VideoProfile`, and channel/current-program models.
- Live TV guide models: `EpgResponse`, `EpgProgramModel`, `EpgFilterResponse`, `TvGuideFilterResponse`, and related filter models.
- Device-security models: `DeviceStatusResponse`, `DeviceStatusData`, and `RemoveDeviceResponse`.
- There are 783 app-owned classes in the `composables` package and 484 in the `models` package, including generated serializer and nested classes. Many composable class names are obfuscated.

These are class/type declarations, not a decompiled call graph. A class named `PlaybackRequest` or `VerifyOtpResponse` does not reveal the actual request URL, headers, token handling, DRM handshake, or runtime behaviour.

## Dependency indicators

- Jetpack Compose symbols are present.
- AndroidX Media3 / ExoPlayer 1.9.4 strings are present.
- Retrofit and Ktor/OkHttp symbols are present.
- Room and DataStore symbols are present.
- The only native libraries observed in the APK are AndroidX graphics path libraries for ARM ABIs; no custom Rust library was found.

## Next reverse-engineering work

1. Decompile DEX into a private analysis workspace and map app-owned classes, navigation routes, repositories, player setup, DRM handoff, auth/token refresh, and API models.
2. Trace call sites from the named auth, playback, EPG, configuration, and device-security models to distinguish active flows from unused models.
3. Separate app-owned code from bundled third-party libraries.
4. Document API behaviour without publishing tokens, private keys, user data, or sensitive service configuration.
5. Build a clean-room implementation of the phone UI and only documented/authorized service integrations.

## Explicit unknowns

- Backend endpoints and whether mobile requests are accepted.
- Authentication flow and account entitlements at runtime.
- DRM provisioning/licensing and device security requirements.
- Channel catalogue, EPG and playback URL availability.
- Whether all TV-only flows can legally and technically run on phones.
- Whether the source APK is the same build as any previously modified APK; the package/version are confirmed here, but no comparison to another APK has been performed.
## Additional DEX string-table evidence (2027-01-01)

A second local pass over the five DEX string tables found additional app-owned model and field names. This is still static string evidence, not method-level execution tracing:

- Authentication/session names include OTP send/verify request and response types, refresh-token data/response types, SSO refresh/device-info names, and Firebase authentication-token field labels.
- Playback response type strings include nested HLS/M3U8 and DASH/MPD data models, frame-rate metadata, ad-break metadata, credits, and Widevine URL configuration model names.
- Configuration model strings include EPG, search, ads, parental-control configuration, subscriber/non-subscriber configuration, and Widevine URL configuration.
- Channel model signatures include current/next-program fields and content/deep-link metadata.

These names show that the APK's data model surface anticipates these concepts. They do **not** prove that a particular endpoint is called, that a response is accepted on Android phones, that a playback URL is issued to a given account, or that a Widevine licence can be obtained. No endpoint, token, credential, licence URL, or user-specific data is recorded here.

## Current analysis boundary

The workspace has no JADX, apktool, baksmali, or equivalent full DEX decompiler installed. A lightweight parser has since been used to resolve selected code-item invoke references and string constants. It provides limited method-level call-site evidence but does not reconstruct complete Kotlin source, control flow, runtime values, or every indirect call. See the method-level section below and the dedicated flow notes.
## Method-reference tracing (2027-01-01)

A lightweight DEX code-item scan was used to resolve selected invoke instructions from the app-owned `MainActivity` and `JioTvPlusApplication` methods. This is stronger than string-table evidence, but it is not a full decompilation and does not reconstruct every branch or runtime value.

Confirmed call references:

- `JioTvPlusApplication.onCreate()` calls the app's `AppCheckInitializer.initialize()`, `RemoteConfigManager.initialize(...)`, and `RemoteConfigManager.fetchAndActivate(...)`. It also reads `EnvironmentConfig` values and configures analytics/Crashlytics components.
- `MainActivity.onResume()` calls `RemoteConfigManager.fetchAndActivate(...)` and invokes Media3 `Player.setPlayWhenReady(...)` and `Player.play()` through the app's player-related state holder.
- `MainActivity.onStop()` invokes Media3 `Player.setPlayWhenReady(...)` and `Player.pause()` through the same general player lifecycle path.
- `MainActivity.onCreate()` installs a `CookieManager`, creates a Compose view, and routes its launch intent to an app-owned intent handler. `onNewIntent()` routes subsequent intents through that handler too.
- `MainActivity` also contains `dispatchKeyEvent(...)` handling, which is consistent with the original app retaining TV/remote-key support. This alone does not establish phone UX behaviour.

Implementation consequence: the original app has an application-startup remote-config path and an Activity-level Media3 lifecycle path. Our reconstruction should keep remote configuration optional and lifecycle-safe, but must not assume access to the original private services. The app's player should pause/resume according to Android lifecycle and audio-focus policy, not simply mirror the original calls.

Still not established: the concrete auth/OTP network call path, refresh-token request path, catalogue/EPG request path, playback-request path, DRM licence exchange, and whether the original backend accepts this phone app's device identity. Those require deeper method-level analysis and, where necessary, authorised runtime evidence.
## Model field inventory (2027-01-01)

Field tables were read from DEX class-data/field-id tables. The following names are confirmed model fields, not proof that all fields are populated in every session:

- `VerifyOtpRequest`: identifier, OTP, device-info, remember-user, and upgrade-auth fields. `VerifyOtpResponse` includes session attributes and fields named `jToken`, `lbCookie`, `ssoLevel`, and `ssoToken`. Treat these as credentials/session material; never log, copy into this repository, or expose real values.
- `SsoRefreshRequest` contains device information; `SsoTokenRefreshResponse` has fields named `authToken`, `ssoToken`, `lbCookie`, and `ssoLevel`. This supports the existence of a refresh data model, but not a verified refresh endpoint or flow.
- `PlaybackRequest` has fields for bitrate profile, HEVC/4K capability flags, manufacturer, model, OS version, and serial number. `PlaybackResponse` contains a nested data model and response/playback codes. Device identity is therefore part of the declared request schema; do not spoof identifiers or bypass device checks.
- `Channel` includes premium/open-to-non-Jio flags, restrictions, provider metadata, playback type, pause state/message, and current/next programme metadata. These fields are consistent with service-side entitlement and availability distinctions; preserve them rather than treating all channels as freely playable.
- `AppBuildConfig` and `EnvironmentConfig` expose getters for auth, config, token-service, user-service, parental-OTP, recommendation, and legacy API base categories, as well as API-version, platform-header, feature-code, and dynamic-base settings. Actual values are intentionally not copied into this public document.

These findings make auth, device identity, channel entitlement, and playback separate integration concerns. The clean-room app must not manufacture credentials, ignore premium/restriction flags, or bypass service-side device or DRM decisions. Only use official account flows and responses actually issued to the user.


## Method-level call-site analysis (2027-01-02)

The earlier string/type-only analysis boundary has been extended with a lightweight DEX code-item scan. The workspace still does not have JADX/apktool, so this is not a full decompilation. The scan resolved selected invoke instructions and method references in app-owned code; obfuscated identifiers are recorded where needed for reproducibility.

Confirmed findings:

- The app-owned network client is the obfuscated class `LJ1/p2`. Its traced methods use Ktor request builders/statements and typed response deserialization. The app-owned request paths traced in this pass are Ktor-based; Retrofit symbols also exist in the APK but were not the request builder used by these traced methods.
- OTP send (`LJ1/p2.g0`) and OTP verify (`LJ1/p2.k0`) construct POST requests and use the explicit device-type value `phone`. Their response types are `SendOtpResponse` and `VerifyOtpResponse`. The call sites include coroutine workers `LJ1/k2` and `LJ1/R5`, respectively.
- A separate token exchange method (`LJ1/p2.h`) expects `JioTvPlusExchangeTokenResponse`; SSO refresh (`LJ1/p2.X`) expects `SsoTokenRefreshResponse`. A second refresh-style method (`LJ1/p2.W`) is present; its relationship to the SSO refresh method remains to be mapped.
- The same client has request methods whose response types identify channel lists, screen payloads, EPG/TV-guide filters, metadata, subscriptions, and playback. Several request builders contain TV-oriented device/platform markers. Therefore phone OTP construction must not be treated as proof of phone playback authorization.
- The playback request method (`LJ1/p2.y`) accepts `PlaybackRequest` and expects `PlaybackResponse`. App-owned player code consumes the response and builds Media3 players. The player code constructs progressive, HLS, and DASH media sources and prepares them for playback.
- `LJ1/X6.m` probes Android DRM capability using `MediaDrm.isCryptoSchemeSupported`, creates a `MediaDrm` instance, reads a property, and releases it. This is a capability probe, not proof of a licence exchange.
- No app-owned invocation of Media3 `MediaItem.DrmConfiguration.Builder` or `DefaultDrmSessionManager.Builder` was identified in this pass. A helper, reflection path, or code path not covered by this lightweight scan remains possible; licence configuration/acquisition is therefore **unverified**, not declared absent.
- `JioTvPlusApplication.onCreate()` initializes Firebase App Check and Remote Config. The App Check initializer references the Play Integrity provider factory and a debug provider factory. Remote Config has fetch/activate, real-time update, and local-default fallback paths.
- `MainActivity.onResume()` and `onStop()` call Media3 play/pause methods through the app's player state. The Activity also handles TV/remote key events and launch intents.

Security handling: request paths, backend host values, API keys, signatures, tokens, cookies, and user data are deliberately omitted from this public repository. The supplied APK contains credential-like static constants and session fields; do not copy them into source, docs, logs, or prompts.

The detailed evidence ledger is split into [authentication](authentication-flow.md), [catalogue and EPG](catalogue-and-epg-flow.md), and [playback](playback-flow.md) notes. Each document distinguishes confirmed call-site evidence from unresolved compatibility questions.
