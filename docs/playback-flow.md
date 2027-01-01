# Playback and DRM flow — static APK findings

## Scope and evidence

This document records selected DEX method references from the supplied JioTV+ 6.0.10 APK (classes5.dex). It identifies the playback request path, Media3 source construction, and DRM handoff. It does not include licence URLs, credentials, licence headers, device identifiers, keys, or any DRM-bypass instructions. No live playback or licence request was performed.

## Request path

1. The app player/state holder LJ1/U5 method D0(...) constructs an app-owned PlaybackRequest.
2. It calls LJ1/p2 -> y(..., PlaybackRequest, ...).
3. The network method builds a Ktor POST request using the configured API-version V2 path and returns PlaybackResponse.
4. The caller checks the response code and reads response data, including deeplink/provider/algorithm fields where applicable.
5. The playback manager and player UI consume the response to construct a Media3 media source.

The PlaybackRequest model includes manufacturer, model, OS version, serial number, bitrate/profile information, and HEVC/4K capability flags. Device identity is part of the original request contract; do not spoof or fabricate it.

## Response data observed

The nested PlaybackResponse.Data model includes fields for:

- HLS/M3U8 and DASH/MPD stream variants.
- Playback token and content identifiers/type.
- Key/licence URL field, Widevine authorisation metadata, and other DRM-related fields.
- FairPlay certificate field names in the model surface.
- Provider/vendor, language, maturity rating, duration and programme metadata.
- Pre/mid/post-roll and VMAP/VOD-stitch ad metadata.

A model field being present does not mean every response populates it or that a licence is available to every account/device.

## Media3 and DRM handoff

The static call references establish these paths:

- The player code uses AndroidX Media3/ExoPlayer.
- HLS sources are created through HlsMediaSource.Factory.
- DASH sources are created through DashMediaSource.Factory.
- The advanced DASH path in Ly2/k -> b(...) builds a MediaItem.DrmConfiguration, obtains the licence URI from the playback response's key-URL field, sets multi-session behaviour and licence-request headers, builds a DefaultDrmSessionManager, and supplies it to the DASH media-source factory.
- The same method reads the response's Widevine-authorisation metadata. The code also contains a separate default DRM-session-manager provider path.
- LJ1/X6 constructs an ExoPlayer with a bandwidth meter; the Compose player entry uses Media3 PlayerView and attaches the player.
- The Activity/player lifecycle path resumes playback on Activity resume and pauses it on Activity stop.

This is evidence of a service-controlled DRM handoff. It is not evidence that a phone is provisioned, that a licence server accepts the phone, or that the user's account can play a particular stream.

## Ads and playback telemetry

The rendered-first-frame listener reads content/provider/vendor/language/maturity metadata and schedules playback-related work. The code references Jio ad SDK classes and pre/mid/post-roll plus VMAP metadata. A clean-room player should model ad/loading/error states without assuming access to the original ad service.

## Device and lifecycle implications

- The original player request includes device capability and identity fields.
- The Activity uses TV-oriented key handling elsewhere in the app; the playback manager itself is Media3-based.
- Playback should be paused/resumed using lifecycle-aware Kotlin code and Android audio-focus rules. Do not blindly copy the original Activity calls without handling focus, interruptions, background playback policy, and player release.
- Keep player construction separate from UI so HLS, DASH, DRM, and non-DRM sources can be tested independently when valid test streams are available.

## What remains unknown

- Whether the service issues a playback response for the user's phone/device class.
- Whether the returned MPD/HLS URL and licence service are available to a phone.
- Device provisioning, Widevine security-level requirements, licence policy, HD/4K restrictions, and device registration rules.
- Which playback response fields are mandatory for each provider/content type.
- Runtime buffering, error, retry, seek, catch-up, and ad-insertion behaviour.

**Implementation decision:** use Media3 for the independent player, but integrate only authorised stream and DRM responses. Never extract/reuse the original APK's embedded credential-like values, spoof device identity, replay another session, or bypass DRM/licence checks.
