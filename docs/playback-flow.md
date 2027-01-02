# Playback and DRM flow

## Evidence scope

This document records app-owned DEX call references in the supplied JioTV+ 6.0.10 APK. The original app is obfuscated. Literal stream URLs, licence URLs, auth headers, cookies, API keys, and tokens are intentionally excluded.

## Confirmed playback request path

- The Ktor client class `LJ1/p2` has a playback request method (`y`) that accepts a `PlaybackRequest` and deserializes a `PlaybackResponse`.
- The request includes device/session context. The model declares bitrate profile and device capability/identity fields such as manufacturer, model, OS version, and serial number.
- The playback response model declares content metadata and multiple stream representations, including HLS/M3U8 and DASH/MPD data, as well as ad-break, credit, frame-rate, and related metadata.
- A separate client method handles trailer playback.
- This proves that the APK contains a playback authorization request path. It does not prove that the service returns a usable stream for a phone or for every subscription.

## Confirmed Media3 player construction

The app-owned player code contains these call paths:

- `LJ1/X6.a` consumes a `PlaybackResponse` and constructs an ExoPlayer with a bandwidth meter.
- `composables.r5.<init>` constructs ExoPlayer, configures an HTTP data-source factory and cache data source, infers content type, creates a Progressive, HLS, or DASH media source, attaches it to the player, prepares it, and configures a PlayerView.
- `LJ1/N1.b` builds a custom load control and track selector, including buffer-duration and maximum video size/bitrate settings.
- Player listener implementations report loading, playing, track, video-size, and playback-error state.
- `MainActivity.onResume()` calls Media3 `setPlayWhenReady(true)` and `play()`; `MainActivity.onStop()` calls `setPlayWhenReady(false)` and `pause()`.
- Player teardown paths release the player and clear/detach the video surface.

## DRM evidence: what is and is not proven

Confirmed:
- The APK includes Media3 DRM library code.
- Playback/configuration models contain Widevine-related fields.
- App-owned method `LJ1/X6.m` calls Android `MediaDrm.isCryptoSchemeSupported(...)`, constructs a `MediaDrm` instance, reads a property, and releases it. This is evidence of a DRM capability/device probe.

Not confirmed in this pass:
- An app-owned call that builds a Media3 `MediaItem.DrmConfiguration` or `DefaultDrmSessionManager`.
- The licence acquisition request path, licence headers, provisioning exchange, robustness requirements, or server-side entitlement decision.
- That a Widevine URL in a model is populated or consumed by the player for a real account.
- That a phone-classified device can obtain a licence for any particular channel or VOD asset.

Do not infer a working Widevine integration merely from Media3 DRM classes or Widevine model fields. Do not bypass DRM, device checks, subscription restrictions, or licence controls.

## Playback flow sketch

```mermaid
flowchart TD
  A[User selects content] --> B[Playback authorization request]
  B --> C[PlaybackResponse]
  C --> D[Inspect entitlement and response status]
  D --> E[Select HLS, DASH or progressive source]
  E --> F[Media3 ExoPlayer]
  F --> G[PlayerView and playback state]
  F --> H[Player listeners and errors]
  I[Device DRM capability probe] -. does not prove licence .-> F
  J[Widevine-related response/config fields] -. licence path not yet traced .-> F
```

## Implementation guidance

Do not implement playback by guessing a stream URL or copying a URL from another device. First verify an officially authorized playback response for the current account/device, then map its supported media type and any documented DRM configuration into Media3. Keep request/session material out of logs. Handle lifecycle, audio focus, surface detachment, player release, buffering, retryable errors, and entitlement errors separately.

## Still to verify

- Full call chain from channel/content selection to playback authorization.
- Which response fields are actually consumed to choose a stream.
- Whether DRM configuration is applied indirectly or through a helper not yet resolved.
- Licence and provisioning flow under an authorized account, without bypassing controls.
- Whether the backend authorizes a phone device for live TV and VOD playback.
