# APK analysis notes

## Input and handling

The supplied APK was inspected locally as an archive, through its binary Android manifest, and by reading DEX class tables and selected method code items. It is intentionally not committed to this public repository.

- SHA-256: 01f4e6c06b60a5226839c6c39ff1a757786061292370be20cd78e6817820c22384
- Package: com.jio.media.jiotvplus
- Version name: 6.0.10
- Version code: 6010
- minSdk: 23
- targetSdk: 35

## Confirmed manifest findings

- Application class: com.jio.jioplay.jiotvplustwo.JioTvPlusApplication.
- Launcher activity: com.jio.jioplay.jiotvplustwo.MainActivity, exported, launchMode value 2 (singleTask).
- android.software.leanback is declared with required=false.
- Touchscreen and several other hardware features are optional declarations.
- The app requests Internet, network/Wi-Fi state, wake lock, audio recording, advertising ID, and additional platform/service permissions.
- The manifest contains provider authority com.jio.stbpushservice.SubscriberIdProvider2.

Leanback is not a hard install requirement in this APK. This does not establish that every TV-oriented screen, backend request, account entitlement, or DRM flow works on phones.

## DEX structure and model inventory

The APK contains five DEX files. The app-owned com.jio.jioplay.jiotvplustwo namespace is present in classes5.dex; many application classes outside that namespace use obfuscated short package names.

Named app-owned classes include:

- Root/application: MainActivity, JioTvPlusApplication, Channel, ChannelListResponse, Product, Profile, ProfileSelectionConfig, UITemplate.
- Configuration: EnvironmentConfig, AppBuildConfig, RemoteConfigManager, RemoteConfigKeys, PageConfig, RailConfig, RailLayoutConfig.
- Authentication/session: OTP send/verify models, refresh-token models, SSO refresh/device-info models, exchange-token models.
- Playback/content: PlaybackRequest, PlaybackResponse, ContentMetadataResponse, ScreenModel, UserContentDataResponse, TrailerResponse, VideoProfile.
- Live TV guide: EpgResponse, EpgProgramModel, EpgFilterResponse, TvGuideFilterResponse, and related filters.
- Device security: DeviceStatusResponse, DeviceStatusData, RemoveDeviceResponse.

The APK includes Jetpack Compose, AndroidX Media3/ExoPlayer 1.9.4, Ktor/OkHttp, Retrofit, Room and DataStore indicators. Retrofit appears in the dependency surface, but the selected JioTV+ auth/playback request methods inspected here use Ktor.

## Method-level findings

A lightweight DEX code-item scanner resolved selected invoke instructions, method descriptors, and string references. It is not a full decompilation: local variable names, all branches, complete control flow, and runtime values are not reconstructed. Obfuscated descriptors are retained as evidence anchors.

### Application startup and Activity lifecycle

- JioTvPlusApplication.onCreate() calls AppCheckInitializer.initialize(), RemoteConfigManager.initialize(...), and RemoteConfigManager.fetchAndActivate(...); it also reads environment configuration and configures analytics/Crashlytics.
- MainActivity.onCreate() installs a CookieManager, creates the Compose view, and passes the launch intent to an app-owned handler. onNewIntent() passes later intents through that handler.
- MainActivity.dispatchKeyEvent() handles key/remote events.
- MainActivity.onResume() fetches Remote Config and calls Media3 Player resume/play operations through the app's player state holder.
- MainActivity.onStop() calls Media3 pause operations through the player state holder.

### Authentication

- OTP send: LJ1/p2 -> g0(...), using the configured auth base and returning SendOtpResponse.
- OTP verify: LJ1/p2 -> k0(...), constructing VerifyOtpRequest and returning VerifyOtpResponse.
- The login coroutine LJ1/R5 -> invokeSuspend(...) consumes the verify response, reads session identity fields, calls the exchange wrapper LJ1/p2 -> i(...), and consumes auth/refresh token fields from JioTvPlusExchangeTokenResponse.
- Token refresh: LJ1/p2 -> W(...) uses the token-service base and returns RefreshTokenResponse.
- SSO refresh: LJ1/p2 -> X(...) builds a device-info-bearing SsoRefreshRequest and returns SsoTokenRefreshResponse.

See authentication-flow.md. No credential-like values or service host values are recorded.

### Catalogue and EPG

Selected Ktor methods in LJ1/p2 return ScreenModel, CategoryModel, EpgFilterResponse, and ClassicTvGuideCategoriesResponse for screen/category, EPG/program, guide-filter, favourites, and recommendation operations. See catalogue-and-epg-flow.md. Additional route-like strings remain unlinked to a concrete request method and are not treated as confirmed active endpoints.

### Playback and DRM

- LJ1/U5 -> D0(...) constructs PlaybackRequest and calls LJ1/p2 -> y(...).
- LJ1/p2 -> y(...) builds a Ktor POST and deserializes PlaybackResponse.
- Ly2/k -> b(...) contains HLS/DASH source construction and a Media3 DRM handoff. It reads the response's key-URL and Widevine-authorisation fields, configures a Media3 DRM session manager and licence-request headers, and builds a DASH source.
- LJ1/X6 constructs ExoPlayer with a bandwidth meter. The Compose player entry uses PlayerView.

See playback-flow.md. This proves the app contains a DRM-aware playback path, not that the service provisions or authorises a phone.

## Device/platform compatibility signal

The APK's app configuration contains a production ATV platform setting, and MainActivity contains the literal ANDROID_TV. At the same time, the login OTP request methods include a phone device-type value and phone-oriented fields. This mixed signal is not enough to claim phone compatibility. Backend acceptance, account entitlement, device registration and DRM provisioning remain unverified.

## Security and handling boundary

- The APK contains credential-like static values in request construction. They are intentionally not reproduced.
- Never commit tokens, cookies, API-key values, device identifiers, subscriber IDs, user data, licence URLs, DRM secrets, or the supplied APK.
- Do not spoof device identity, bypass OTP/account restrictions, reuse another user's session, or bypass DRM.
- Only implement service integration where the user/account/device is authorised and the service contract permits it.

## Remaining unknowns

1. Whether the auth and catalogue backends accept a genuine phone client.
2. Which device identity, entitlement, device-limit, and security checks are enforced server-side.
3. Whether a user's account receives valid playback URLs and DRM licences on a phone.
4. Current live API schemas, error behaviour, pagination, cache semantics, token expiry, logout and revocation.
5. Which route-like DEX strings are dead/legacy versus active at runtime.

Static DEX evidence cannot answer those questions. They require authorised runtime testing or official service documentation.

## Repository implementation status

The current repository is a Kotlin/Compose UI scaffold. The Live, Search and My List destinations remain placeholders; there is no implemented JioTV+ sign-in, catalogue, EPG or production playback integration. A successful CI debug build confirms compilation/packaging only, not service access or playback.
