# Supplied JioTV+ APK — consolidated static audit

Status: **expanded whole-archive static audit completed; full source-level decompilation and runtime validation remain out of scope**.

This document records a whole-archive pass over the owner-supplied JioTV+ 6.0.10 base.apk. It combines archive inventory, binary AndroidManifest decoding, DEX header/class-table inventory, dependency/resource inventory, and previously traced app-owned call paths. The APK is proprietary and is deliberately not committed to this public repository.

## 1. Canonical source artifact

| Field | Observed value |
|---|---|
| Filename supplied | base.apk |
| Package | com.jio.media.jiotvplus |
| Version | 6.0.10 |
| versionCode | 6010 |
| minSdkVersion | 23 |
| targetSdkVersion | 35 |
| compileSdkVersion | 37 (manifest platform build version 37 / codename 17) |
| File size | 31,825,781 bytes |
| SHA-256 (recomputed from this upload) | 01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384 |
| ZIP entries | 1,294 |
| DEX files | 5 |
| App application class | com.jio.jioplay.jiotvplustwo.JioTvPlusApplication |
| Launcher activity | com.jio.jioplay.jiotvplustwo.MainActivity |

**Hash correction:** the previously stored digest in the audit ledger was malformed (66 hexadecimal characters, not a valid SHA-256 length). It is replaced by the 64-character digest above, calculated from the uploaded bytes. The file size and app version match the earlier recorded baseline. Use the new digest as the canonical identity from this point forward.

## 2. Scope, tools and confidence

This pass directly inspected the supplied APK bytes. It:
- Validated ZIP structure and enumerated all 1,294 archive entries.
- Decoded the binary Android manifest and enumerated declared permissions, features, components, intent filters, exported flags and application attributes.
- Read all five DEX headers and class-table inventories.
- Counted DEX string/type/prototype/field/method/class identifiers.
- Enumerated native libraries, resource and asset groups, selected XML resources and embedded dependency-version metadata.
- Reused earlier selected app-owned method/call-site traces for auth, service requests, Remote Config and Media3 playback.

It did **not** perform a full JADX/Smali source reconstruction, complete per-method control-flow/call-graph analysis, runtime instrumentation, traffic capture, certificate-chain verification, or physical-device execution. JADX, apktool, baksmali, androguard and Android SDK APK tools were unavailable in the working environment, and network access prevented installing a decoder. Therefore, the manifest and archive inventory are direct evidence; selected method paths are stronger than string-only evidence; untraced behaviour remains unknown.

## 3. Archive and DEX inventory

The APK is a valid ZIP archive with 1,294 entries and five DEX files:

| DEX | DEX version | Classes | Methods |
|---|---:|---:|---:|
| classes.dex | 035 | 19,038 | 65,476 |
| classes2.dex | 035 | 605 | 5,854 |
| classes3.dex | 035 | 8,132 | 64,559 |
| classes4.dex | 035 | 7,150 | 65,151 |
| classes5.dex | 038 | 7,809 | 47,331 |
| **Total** | — | **42,734** | **248,371** |

Across all DEX files the tables contain 247,756 string IDs, 52,087 type IDs, 60,692 prototype IDs and 126,600 field IDs. These totals include bundled framework and third-party code; they are not counts of Jio-authored code.

The main app namespace com.jio.jioplay.jiotvplustwo has 1,359 class definitions in classes5.dex. The same DEX also contains a substantial obfuscated LJ1 class family (566 classes under the J1 descriptor root), including the previously traced Ktor client and session/player helpers. DEX3/DEX4 contain Jio Ads SDK code, including 170 and 445 com.jio class definitions respectively. Class counts are based on DEX class tables, not reconstructed source files.

## 4. Manifest, device targeting and application settings

### SDK and screen targeting
- Minimum Android API is 23; target is 35; compile SDK metadata is 37.
- android.software.leanback is declared with required=false. Leanback is therefore not a hard install-time requirement.
- Touchscreen, fake-touch, microphone, Bluetooth, location/GPS, telephony, portrait screen, NFC, camera, sensors, Wi-Fi and Ethernet features are all declared optional.
- supports-screens enables any density and small, normal, large and xlarge screens.
- These declarations allow broad installation; they do not prove that TV navigation, catalogue authorization, or playback is fully supported on phones.

### Application attributes
- allowBackup=false.
- hardwareAccelerated=true.
- largeHeap=true (requests a larger heap class where the platform supports it; this is not a guarantee against memory pressure).
- supportsRtl=true.
- extractNativeLibs=false.
- usesCleartextTraffic=true.
- profileable shell=true.
- No android:networkSecurityConfig attribute was found on the application element.

**Security observation:** usesCleartextTraffic=true broadly permits cleartext HTTP at the manifest policy layer unless a more specific platform policy overrides it. This does not prove that the app actually sends credentials or media requests over HTTP. Verify every active transport before making any change; a clean-room app should default to HTTPS and disable cleartext.

### Permissions and optional features
The manifest requests Internet and network-state/Wi-Fi access, microphone recording, advertising ID and AdServices attribution/ID permissions, wake lock, boot-completed, foreground-service, install-referrer binding, and a custom permission used for the Jio STB subscriber-ID provider. RECORD_AUDIO is consistent with voice-search integration. The manifest does not request camera permission.

The manifest defines a custom dynamic receiver permission (protectionLevel=0x2) and requests it. The STB subscriber-ID provider is queried through a declared provider authority and a matching custom read permission. Do not reproduce or depend on that privileged TV-box integration in the phone app.

## 5. Components, intents and deep links

### App-owned entry points
- MainActivity is exported, uses launch mode value 2 (singleTask), and is the normal launcher.
- It also has a Leanback launcher/search intent filter.
- It exposes an app-specific Compose-home action.
- It accepts browsable VIEW deep links under the jiotvplus scheme and app scheme hosts for open-JioTV+, EPG, category, section and settings routes.
- GlobalSearchVoiceReceiver is exported and listens for the app's global-search action.

**Security/robustness implication:** the exported activity and receiver are externally invocable. Deep-link parsing must validate scheme, host, path, parameters, content identifiers and authentication state; never trust a URI to grant entitlement or start playback without the normal service authorization. The exported voice receiver must validate incoming intents and avoid accepting arbitrary payloads as trusted search commands.

### Other declared components
The manifest also includes Firebase component discovery, Firebase sessions, Firebase initialization, Firebase Analytics measurement components, AndroidX Startup, WorkManager services/receivers, Room invalidation, Compose resource provider, Google Play Services API activity, Jio Ads interstitial and in-app WebView activities, transport scheduling components and ProfileInstaller receivers. Most are non-exported or protected by platform permissions. WorkManager's job service is exported but protected by BIND_JOB_SERVICE; WorkManager diagnostics and ProfileInstaller receivers are exported behind DUMP.

No app-owned content provider is declared in the manifest. The queries section lists the authority of an external STB subscriber-ID provider, and the app requests the associated custom read permission. This indicates package-visibility/integration intent; it is not a provider hosted by this APK. This inventory is limited to manifest-declared components, not dynamically registered runtime components.

## 6. Resources, UI assets and local configuration

The archive contains 932 res/ entries, including:
- 253 drawable resources;
- 184 color resources;
- 175 layout resources;
- 105 any-density drawables;
- 62 xhdpi drawables;
- 38 animation resources and 32 animator resources;
- font, mipmap, interpolator, night-mode, v31, watch and sw600dp variants.

There are 148 assets, including a generated Compose Multiplatform resource tree with JioTV+ logos, channel/player/settings/EPG icons, splash and switch collages, and JioType font files. These are proprietary brand/UI assets and must not be copied into the independent reconstruction without permission.

res/xml/remote_config_defaults.xml contains local defaults for rail layout/config and verbose logging. res/xml/image_share_filepaths.xml declares a narrow image_provider/ files-path. Firebase keep resources and an SSE search icon JSON are also present. The defaults show a fallback configuration structure; they do not expose the active production Remote Config payload.

## 7. Native libraries and third-party SDKs

Only two native libraries are packaged:
- lib/arm64-v8a/libandroidx.graphics.path.so — ARM64 Android ELF.
- lib/armeabi-v7a/libandroidx.graphics.path.so — 32-bit ARM Android ELF.

Both are AndroidX graphics path libraries built for Android 21. No custom Rust/NDK service library was found. This supports the Kotlin/Java + AndroidX implementation direction; it does not mean every bundled SDK is pure Kotlin.

Observed SDK/framework families include Jetpack Compose and AndroidX, Media3/ExoPlayer, Ktor/OkHttp, Retrofit, Kotlin serialization/coroutines, Room, DataStore, WorkManager, Navigation, Coil, Dagger/Hilt, Firebase, Google Play Integrity, Jio Ads, and Supabase-related libraries/initializer metadata. Retrofit and Supabase are bundled/declared, but their presence alone does not establish that they are the active JioTV+ service transport.

Selected embedded version metadata includes:
- AndroidX Compose 1.8.2; Material 3 1.3.2.
- AndroidX Activity 1.10.1; Lifecycle 2.9.2; Navigation 2.9.1.
- Room 2.8.4; WorkManager 2.9.0; DataStore 1.0.0.
- Dagger/Hilt 2.56.1; Material Components 1.12.0.
- AndroidX graphics-path 1.0.1.
- Media3/ExoPlayer 1.9.4 from the earlier dependency scan.

The APK includes Firebase Analytics, Crashlytics, Sessions, Installations, Remote Config and App Check components. The manifest and DEX references show Play Integrity App Check integration. Advertising ID and AdServices attribution permissions indicate ad measurement/attribution surface; the presence of a permission is not proof of a particular data transfer. Review data collection and consent obligations before designing replacements.

## 8. Authentication and session

### Phone OTP path
- LJ1/p2.g0 constructs an OTP-send POST request and deserializes SendOtpResponse.
- The request construction contains an explicit phone device marker and Android OS information.
- Coroutine worker LJ1/k2.invokeSuspend calls the send method.
- LJ1/p2.k0 constructs the OTP verification request, including nested device information, and deserializes VerifyOtpResponse.
- The verification request also contains the phone device marker.
- Coroutine worker LJ1/R5.invokeSuspend calls the verify method.

**Conclusion:** phone-marked OTP request construction is directly evidenced. It is a positive mobile-compatibility signal for authentication entry only.

### Token/session lifecycle
- LJ1/p2.h exchanges a token and expects JioTvPlusExchangeTokenResponse, including access- and refresh-token fields.
- LJ1/p2.X constructs an SSO refresh request and expects SsoTokenRefreshResponse.
- A separate refresh-style method LJ1/p2.W exists; its exact relationship to the SSO refresh path was not fully mapped.
- JioTvPlusApplication reads a serialized VerifyOtpResponse from app preferences and extracts session/user identity fields for analytics context.
- LJ1/U5 contains preference-backed session handling and SSO/subscriber/user metadata.

### App Check / integrity
- JioTvPlusApplication.onCreate() invokes AppCheckInitializer.initialize().
- The app-owned initializer references Firebase App Check, a Play Integrity provider factory and a debug provider factory.
- Do not remove, spoof or work around App Check or account checks.

## 9. Catalogue, search, EPG and configuration

The Ktor request client LJ1/p2 contains request methods covering dynamic/in-app config, home/screen and channel-home data, live channel catalogue, search/autocomplete, starcast search, metadata/category data, EPG/TV-guide filters, favourites, watchlist, reminders, resume-watching, subscription status, device status/removal and parental controls.

Observed typed response/model families include ChannelListResponse, ScreenModel, ClassicTvGuideCategoriesResponse, TvGuideFilterResponse, EpgFilterResponse, ActiveSubscriptions, SearchAutocompleteResponse and StarcastSearchResponse.

The Channel model includes premium/open-to-non-Jio indicators, restrictions, playback type, pause state/message, and current/next programme metadata. These entitlement and restriction fields must be preserved in any replacement UI.

### Remote Config
- JioTvPlusApplication.onCreate() initializes Remote Config and calls fetch/activate.
- MainActivity.onResume() also triggers fetch/activate.
- RemoteConfigManager uses Firebase Remote Config, real-time update listeners and local defaults.
- parseAtvConfig() deserializes ATV config into rail/page config models.
- TV-specific markers such as Android TV/smart Android TV appear in request/config code. Their exact effect on backend authorization remains unverified.

**Conclusion:** catalogue/EPG/config request families are present. Phone OTP does not establish phone catalogue authorization. Phone catalogue access remains unverified.

## 10. Playback, Media3 and DRM

### Playback request and player
- LJ1/p2.y accepts a PlaybackRequest and expects a PlaybackResponse.
- LJ1/U5.D0 calls the playback request method.
- LJ1/X6.a consumes a PlaybackResponse and creates ExoPlayer with a bandwidth meter.
- composables.r5.<init> builds an ExoPlayer pipeline with HTTP and cache data sources, infers content type, creates Progressive/HLS/DASH MediaSources, attaches/prepares the player and configures PlayerView.
- LJ1/N1.b configures load control, buffer durations, track selector, maximum video size/bitrate and force-lowest-bitrate behaviour.
- Player listeners report loading/playing state, tracks, video size and playback errors.
- Teardown releases the player and clears/detaches the surface.
- MainActivity.onResume() calls Media3 play/setPlayWhenReady; onStop() pauses and clears play-when-ready.
- PlaybackResponse supports HLS/M3U8 and DASH/MPD plus ad-break, credit, FPS and related metadata.
- A separate trailer playback method exists.

**Conclusion:** the original app has a real Media3 playback pipeline and typed playback request/response boundary. Backend acceptance of phone-originated playback remains unknown.

### DRM evidence and uncertainty
- Media3 DRM library classes are bundled.
- JioTvPlusConfig has Widevine-related fields.
- LJ1/X6.m calls MediaDrm.isCryptoSchemeSupported(...), constructs MediaDrm, reads a property and releases it. This is a DRM capability probe.
- The earlier lightweight app-owned invocation scan did not find direct calls to Media3 MediaItem.DrmConfiguration.Builder or DefaultDrmSessionManager.Builder.

**Correct conclusion:** licence configuration/acquisition is **unverified**, not proven absent. Indirect/helper/reflection paths may exist. Do not infer working Widevine playback from Media3 DRM classes or Widevine config fields.

## 11. Security, privacy and implementation risks

1. **Cleartext policy:** manifest sets usesCleartextTraffic=true and has no application-level network security config attribute. Verify actual transport destinations and migrate any new client to HTTPS-only.
2. **Exported entry points:** MainActivity, voice-search receiver, WorkManager diagnostics and ProfileInstaller receivers are exported. The latter diagnostic receivers are protected by DUMP; validate all externally supplied deep-link/intent data in app-owned entry points.
3. **Device identity:** the app contains both phone and TV-oriented request/config markers. Do not spoof TV identity or infer backend entitlement from the OTP path.
4. **Session material:** access/refresh/SSO tokens and subscriber/user fields exist in models/preferences. Keep credentials out of logs, analytics, crash reports and UI state; use platform-backed secure storage for the reconstruction.
5. **App Check and Play Integrity:** preserve official integrity enforcement; do not bypass it.
6. **Entitlements and parental controls:** preserve server-provided premium, restriction, pause and parental-control state.
7. **Ads/analytics:** Firebase Analytics/Crashlytics/Sessions and Jio Ads are present, with advertising/attribution permissions. Review consent, data minimization and retention rather than blindly copying SDK integrations.
8. **Large heap:** largeHeap=true suggests memory-intensive workloads may be anticipated, but it is not a performance solution. A phone-first rewrite should measure image/video/cache memory and avoid retaining large bitmaps or players.
9. **WebView:** a Jio Ads in-app WebView activity is declared. Its JavaScript bridge, navigation allowlist and file access were not fully audited; treat those as pending review.
10. **No runtime proof:** static presence of a class, permission or model does not prove it is active in every flow or safe by itself.

## 12. Phone compatibility matrix

| Capability | Static evidence | What it proves | What remains unknown |
|---|---|---|---|
| Install targeting | Leanback and touchscreen are optional; all screen sizes supported | Manifest does not require TV hardware | Actual phone UI/UX quality and all runtime paths |
| OTP | Send/verify methods use phone device marker | Phone-shaped auth request construction | Current service acceptance, account policy, App Check outcome |
| Session | Token exchange and refresh models/methods exist | Session lifecycle code is present | Full expiry/logout/error transitions |
| Catalogue/search | Request methods and typed models exist | Client code has these feature families | Phone-classified backend authorization and returned data |
| EPG | Guide/filter models and requests exist | EPG client surface is present | Exact programme-window/time-zone behaviour on phones |
| Playback | Playback authorization and Media3 progressive/HLS/DASH construction | Player pipeline exists | Phone authorization, valid source, headers and playback success |
| DRM | Widevine config fields and MediaDrm capability probe | DRM capability is checked | Licence URL/configuration/provisioning and entitlement path |
| Ads | Jio Ads SDK and ad manager classes present | Ad integration code is bundled | Which ad flows are active and consent behaviour |

## 13. Clean-room reconstruction guidance

1. Keep the implementation Kotlin + Jetpack Compose + AndroidX Media3; no Rust/JNI bridge is required by this APK inventory.
2. Keep authentication, catalogue, EPG, subscriptions, playback authorization and DRM as separate boundaries.
3. Implement phone OTP only through an officially supported service configuration; preserve App Check.
4. Treat catalogue and playback access as unverified until an authorized phone request succeeds.
5. Preserve all premium, restriction, parental-control, availability and pause state from service responses.
6. Map only authorized playback responses to Media3; do not guess stream or licence URLs.
7. Validate all deep links and external intents.
8. Default to HTTPS-only and avoid copying proprietary endpoint constants or Firebase project settings.
9. Do not copy proprietary Jio logos, fonts, illustrations, app assets or source code into the independent app without permission.
10. Keep the UI honest: no fabricated channels, EPG, search results or playback.

## 14. Remaining limitations and next verification work

The following are not yet proven by this static pass:
- Full decompilation of every app-owned and obfuscated class and a complete interprocedural call graph.
- Complete request/response field mapping and serialization defaults for every service endpoint.
- Token expiry, logout, account switching, retry and offline transitions.
- Full mapping from user selection through playback authorization to consumed response fields.
- DRM licence acquisition, provisioning, security level, key/session lifecycle and failure handling.
- Runtime use of Supabase/Retrofit and all bundled SDKs.
- WebView bridge/navigation/file-access security.
- Certificate/signature verification and complete APK signing lineage.
- Real phone backend support, catalogue response, playback and DRM success.

A future deep-dive can resume from this exact SHA and the report without re-uploading the APK for ordinary coding. Re-upload is only needed to inspect a different APK/version or when exact binary-level evidence must be revisited. Never commit the APK, proprietary assets, credentials, tokens, private endpoints, signatures, cookies, licence URLs or user data to the public repository.

## 15. Previous evidence documents

This consolidated report supersedes the old partial audit ledger while preserving its selected call-site findings. Supporting documents:
- [Authentication flow](authentication-flow.md)
- [Catalogue and EPG flow](catalogue-and-epg-flow.md)
- [Playback and DRM flow](playback-flow.md)
- [Reverse-engineering notes](reverse-engineering.md)
- [Mobile implementation architecture](mobile-implementation-architecture.md)
