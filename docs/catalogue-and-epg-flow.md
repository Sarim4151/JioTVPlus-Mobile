# Catalogue, channel and EPG flow

## Evidence scope

Static method-reference and selected string-constant analysis of the supplied JioTV+ 6.0.10 APK. The API client is obfuscated (`LJ1/p2`) and uses Ktor request builders. This document deliberately omits literal service URLs, request paths, API keys, signatures, tokens, and user-specific values.

## Confirmed data/API surface

The obfuscated client contains request builders whose response types and call sites identify these feature groups:

- Dynamic app configuration and in-app configuration.
- Home/screen payloads and recommendation rails.
- Channel-home and live-channel data.
- Channel list responses.
- Search and autocomplete, including starcast-related search.
- Content metadata and category pages.
- EPG filter data, TV-guide filter data, and classic TV-guide categories.
- User favourites, watchlist, reminders, and resume-watching state.
- Active subscriptions and device-status/removal flows.
- Parental-control preference and OTP flows.

The client uses Ktor's `HttpRequestBuilder`, `HttpStatement`, and typed response deserialization. The app also includes Retrofit symbols in bundled code, but the app-owned request methods traced in this pass use Ktor. Do not assume Retrofit is the active JioTV+ service client.

## Useful model evidence

App-owned models include `ScreenModel`, `ChannelListResponse`, `Channel`, `ContentMetadataResponse`, `SearchAutocompleteResponse`, `EpgResponse`, `EpgFilterResponse`, `TvGuideFilterResponse`, `ClassicTvGuideCategoriesResponse`, and `ActiveSubscriptions`.

The `Channel` model includes premium/open-to-non-Jio indicators, restrictions, playback type, pause state/message, and current/next programme metadata. These are meaningful entitlement and availability signals. A reconstruction must preserve them rather than rendering every channel as playable.

The `JioTvPlusConfig` model includes EPG, search, parental-control, subscriber/non-subscriber, rail, and Widevine-related configuration groups. Model presence alone does not prove that each group is fetched or applied in every runtime path.

## Remote configuration

- `JioTvPlusApplication.onCreate()` calls `RemoteConfigManager.initialize(...)` and `fetchAndActivate(...)`.
- `MainActivity.onResume()` also calls `fetchAndActivate(...)`.
- `RemoteConfigManager` calls Firebase Remote Config APIs, registers a real-time config update listener, and has a local-default fallback path.
- `parseAtvConfig()` deserializes an ATV configuration payload into rail/page configuration models.

This shows that screen layout and feature behaviour can be remotely configured. It does not authorize the reconstruction to depend on private Firebase configuration or assume the original project's Firebase project is reusable.

## Device/platform caveat

The APK contains TV-oriented configuration and request markers in addition to the phone marker used by the OTP flow. The app's remote configuration and request construction are therefore device-sensitive. The fact that the manifest marks Leanback as optional only removes a hard install-time feature requirement; it does not prove mobile catalogue compatibility.

## Flow sketch

```mermaid
flowchart TD
  A[Session and device context] --> B[Ktor API client]
  B --> C[Remote configuration]
  B --> D[Home and screen payloads]
  B --> E[Channel catalogue]
  B --> F[Search and metadata]
  B --> G[EPG and TV guide]
  B --> H[Favourites, watchlist and reminders]
  B --> I[Subscriptions and device status]
  C --> J[Page and rail configuration]
  D --> K[Phone UI mapping]
  E --> K
  F --> K
  G --> K
  H --> K
  I --> L[Entitlement-aware UI]
```

## Implementation guidance

Build a typed repository layer with separate data sources for home, channels, search, metadata, EPG, favourites/watchlist, and subscriptions. Treat server-provided availability, premium, restriction, and programme state as authoritative. Cache only data the account is permitted to access; surface stale/offline states clearly. Keep mock data visibly labelled and never substitute fabricated live-channel or EPG data for an unavailable service response.

## Still to verify

- Which screen requests run on cold start versus after authentication.
- Exact EPG request-to-screen mapping and time-zone/programme-window rules.
- Pagination, caching, retry, and stale-data behaviour.
- Whether the backend returns catalogue/EPG data to a phone-classified device.
- How remote configuration selects TV versus phone layouts and feature gates.
