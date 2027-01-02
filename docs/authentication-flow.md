# Authentication and session flow

## Evidence scope

This document records static call-site evidence from the supplied APK (package `com.jio.media.jiotvplus`, version 6.0.10 / 6010). The DEX is obfuscated. Method names such as `LJ1/p2.g0` are APK-internal identifiers, not stable public APIs. Request paths, host values, API keys, token values, signatures, and user data are intentionally omitted.

The current pass used a small DEX parser to read class/method tables, code items, invoke references, and selected string constants. It is not a full source decompilation or runtime trace.

## Confirmed flow components

1. **App integrity initialization**
   - `JioTvPlusApplication.onCreate()` calls `AppCheckInitializer.initialize(...)`.
   - `AppCheckInitializer.initialize(...)` references Firebase App Check and the Play Integrity provider factory. A debug provider factory is also present in the method's string references.
   - This is app attestation/integrity plumbing, not user login.

2. **OTP send**
   - Obfuscated HTTP client class `LJ1/p2` builds Ktor requests.
   - Method `g0` constructs a POST request and deserializes a `SendOtpResponse`.
   - The request's device-type value is explicitly `phone`, with Android as the OS value.
   - Coroutine worker `LJ1/k2.invokeSuspend` calls `LJ1/p2.g0`.

3. **OTP verification**
   - `LJ1/p2.k0` constructs a POST request, builds a `VerifyOtpRequest` including nested device information, and deserializes `VerifyOtpResponse`.
   - The request also uses the `phone` device-type value.
   - Coroutine worker `LJ1/R5.invokeSuspend` calls `LJ1/p2.k0`.
   - The response model declares session/user attributes and credential-like fields. Their values must be treated as secrets and must never be logged or copied into this repository.

4. **Token exchange and refresh**
   - `LJ1/p2.h` performs a separate token-exchange POST and expects `JioTvPlusExchangeTokenResponse`, which declares access-token and refresh-token fields.
   - `LJ1/p2.X` performs an SSO refresh request using `SsoRefreshRequest` and expects `SsoTokenRefreshResponse`.
   - `LJ1/p2.W` is another refresh-token request implementation. Its exact relationship to the SSO refresh path requires more call-chain work.
   - The presence of these methods establishes code paths in the APK, not that every path is used for every account or that the service will accept a modified client.

5. **Session restoration**
   - `JioTvPlusApplication` contains a method that reads a serialized `VerifyOtpResponse` from app preferences and extracts user/session identity fields for analytics context.
   - `LJ1/U5` contains preference-backed session handling, including keys for stored SSO/session data and subscriber/user metadata.
   - Do not reproduce this by storing credentials in plaintext. Use Android Keystore-backed encryption and avoid logging token/cookie values.

## Flow sketch

```mermaid
flowchart TD
  A[Application startup] --> B[Firebase App Check initialization]
  B --> C[Remote Config initialization]
  C --> D[User starts sign-in]
  D --> E[Send OTP: phone device marker]
  E --> F[Verify OTP: phone device marker]
  F --> G[VerifyOtpResponse]
  G --> H[Separate token exchange]
  H --> I[Access and refresh session data]
  I --> J[Persisted session state]
  J --> K[Later token refresh path]
```

## Compatibility interpretation

- **Positive evidence:** the supplied APK has explicit phone-marked OTP send and verify request construction. This is stronger than merely finding OTP model names.
- **Not established:** that the original backend accepts a phone device for catalogue access, playback authorization, Widevine licensing, or all account entitlements.
- Several other request builders contain TV-oriented platform/device values. Treat sign-in device classification and playback device authorization as separate gates.
- Do not spoof a TV identifier, copy credentials from another device, bypass App Check, or bypass account/DRM restrictions.
- The project must use the user's own official sign-in flow and only the tokens returned to that session.

## Still to verify

- Exact caller chain from successful OTP verification through token exchange and persisted session state.
- Refresh-token selection, expiry handling, retry behaviour, and logout/revocation.
- Whether phone OTP credentials are accepted by the catalogue and playback services.
- Whether App Check provider setup is mandatory for all relevant backend requests.
- Runtime behaviour using an account and device that the service officially authorizes.

## Implementation guidance

Keep authentication behind a repository interface with explicit states: signed out, OTP requested, OTP verification pending, authenticated, refresh pending, expired, and recoverable failure. Store secrets only in encrypted app-private storage, redact them from diagnostics, and never synthesize entitlement or device identity fields.
