# APK analysis notes

## Input and handling

The supplied APK was inspected locally as an archive and through printable DEX strings. It is intentionally not committed to this public repository. SHA-256 of the inspected input: `01f4e6c06b60a5226839c6c39ff1a757786061292370be20cd78e6817820c22384`.

## Confirmed static indicators

- Five DEX files: `classes.dex` through `classes5.dex`.
- JioTV+ namespace strings include `com.jio.jioplay.jiotvplustwo`.
- Jetpack Compose symbols are present.
- AndroidX Media3 / ExoPlayer 1.9.4 strings are present.
- Retrofit and Ktor/OkHttp symbols are present.
- Room and DataStore symbols are present.
- A binary manifest string indicates an Android Leanback feature declaration.

These findings show dependencies and code namespaces, not a complete functional map. The manifest has not yet been decoded with aapt/apktool, and the DEX files have not yet been decompiled into a verified call graph.

## Next reverse-engineering work

1. Decode the binary manifest and enumerate activities, services, receivers, providers, permissions, SDK levels and exported components.
2. Decompile DEX into a local, private analysis workspace; map app-owned classes, navigation routes, repositories, player setup, DRM handoff, auth/token refresh and API models.
3. Separate app-owned code from bundled third-party libraries.
4. Document API behaviour without publishing tokens, private keys, user data or sensitive service configuration.
5. Build a clean-room implementation of the phone UI and only documented/authorized service integrations.

## Explicit unknowns

- Backend endpoints and whether mobile requests are accepted.
- Authentication flow and account entitlements.
- DRM provisioning/licensing and device security requirements.
- Channel catalogue, EPG and playback URL availability.
- Whether all TV-only flows can legally and technically run on phones.
