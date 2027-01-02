# Mobile implementation architecture

## Purpose

Turn the current Compose scaffold into a phone-first client without assuming that private JioTV+ services, credentials, Firebase configuration, or DRM licensing are reusable. This architecture is a boundary for later implementation, not a claim that service access works.

## Delivery order

1. **Domain contracts (this stage):** stable app-owned models and repository interfaces for authentication, catalogue/EPG, and playback.
2. **Phone UI state:** ViewModels expose loading, content, empty, recoverable error, and signed-out states. UI never talks to HTTP or Media3 directly.
3. **Official sign-in integration:** implement only after the service's supported mobile authentication configuration and account flow are verified. Keep OTP, token exchange, refresh, logout, and App Check responsibilities separate.
4. **Catalogue integration:** implement read-only home/channel/search/EPG repositories after phone-classified responses are confirmed. Server entitlement and availability fields remain authoritative.
5. **Playback integration:** request playback authorization first; map only the returned authorized source and documented DRM configuration into Media3. Handle entitlement, DRM, network, and decoder failures distinctly.
6. **Device validation:** install and test on a supported physical phone. CI compilation alone is not runtime validation.

## Package boundaries

- `core/model`: stable domain types shared by screens and repositories.
- `feature/auth`: authentication state and repository contract.
- `feature/catalogue`: home, channel, search, and EPG repository contracts.
- `feature/player`: authorized playback request/result contracts and player state.
- `data/*`: future implementations of the contracts. Keep transport DTOs private to data sources and map them into domain models.

The first pass may keep these packages in the existing `app` module. A multi-module split is not justified until the codebase grows.

## Non-negotiable behaviour

- Never invent API URLs, request signatures, headers, device identifiers, stream URLs, licence URLs, or Firebase project configuration.
- Never bypass App Check, login, subscription, parental-control, device, or DRM restrictions.
- Do not treat an OTP success as proof of catalogue or playback entitlement.
- Do not treat a returned stream manifest as proof that a DRM licence can be acquired.
- Preserve premium, restriction, pause, and availability information in domain models. A UI must not make restricted content appear playable.
- Keep credentials and session material out of logs, crash reports, analytics, and UI state.
- Do not ship fake channels or fake EPG data as if they were live service results. Any preview fixtures must be visibly labelled as demo data.

## State and error design

Repositories return typed domain results or throw only documented transport exceptions handled at the data boundary. UI-facing state should distinguish:
- loading;
- content available;
- empty result;
- signed out / authentication required;
- access denied / entitlement restriction;
- retryable network or service failure;
- unsupported device or DRM capability;
- playback failure.

Avoid collapsing these into a generic "something went wrong" state.

## Current evidence and unknowns

Static APK analysis found phone-marked OTP send and verify request construction, catalogue and EPG request families, a playback authorization request, and Media3 HLS/DASH/progressive player construction. It did **not** establish that the backend authorizes this reconstruction on phones, that the original Firebase/App Check setup is available, or that the DRM licence flow is understood. See the three flow documents for the evidence and limits.

## Definition of done for this foundation

- Domain contracts compile without private service details.
- No fake endpoint, token, entitlement, manifest, or licence behaviour is added.
- The existing app shell remains buildable.
- Later service integration can be added behind these interfaces without coupling Compose screens to transport or player internals.
