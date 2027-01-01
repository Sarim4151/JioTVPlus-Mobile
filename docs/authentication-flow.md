# Authentication and session flow — static APK findings

## Scope and evidence

This document records call-site evidence from the supplied JioTV+ 6.0.10 APK (classes5.dex). The analysis resolves selected DEX invoke instructions, method descriptors, string constants, and model references. It is not a full JADX decompilation or a live network trace. Obfuscated names are retained so each claim can be checked against the DEX.

No service host values, API-key values, tokens, cookies, user data, or licence material are reproduced here.

## Confirmed request path

The app-owned request layer is an obfuscated class, LJ1/p2, and its inspected request methods build requests with Ktor (HttpRequestBuilder, HttpStatement, HttpClientCall). Retrofit symbols exist in the APK, but the inspected JioTV+ auth and playback request methods use Ktor directly.

| Operation | DEX method | Confirmed evidence |
|---|---|---|
| Send login OTP | LJ1/p2 -> g0(...) | Builds a POST request using EnvironmentConfig.getAuthUrl(); contains the OTP-send route literal; deserializes SendOtpResponse. |
| Verify login OTP | LJ1/p2 -> k0(...) | Builds a POST request using EnvironmentConfig.getAuthUrl(); constructs VerifyOtpRequest and nested device-info models; deserializes VerifyOtpResponse. |
| Exchange SSO token | LJ1/p2 -> i(...) delegates to LJ1/p2 -> h(...) | Uses EnvironmentConfig.getUserServiceUrl(), sends a POST, and deserializes JioTvPlusExchangeTokenResponse. The response path checks for both an auth token and refresh token. |
| Refresh token | LJ1/p2 -> W(...) | Uses EnvironmentConfig.getTokenServiceUrl(), posts a refresh-token payload, and deserializes RefreshTokenResponse. |
| Refresh SSO session | LJ1/p2 -> X(...) | Builds an SSO refresh request with nested device information and deserializes SsoTokenRefreshResponse. It is separate from the refresh-token response path above. |

The route literals identify OTP send, OTP verify, login-token exchange, and refresh operations. Full URLs and credential-like header values are intentionally omitted.

## Login sequence and persisted state

The coroutine state machine LJ1/R5 -> invokeSuspend(...) is a caller-side login flow. Its invoke references show it:

1. Calls the OTP verification method.
2. Reads the verification result code, SSO token, and session attributes.
3. Reads user identity fields including common name, UID, subscriber ID, unique ID, and mobile.
4. Calls the token-exchange wrapper (LJ1/p2 -> i(...)), which delegates to the Ktor exchange request.
5. Reads the exchange response's auth token and refresh token.
6. Handles success and failure branches, including missing token data and non-success response codes.
7. Uses preference keys for persisted session state, including labels corresponding to SSO token, subscriber ID, user ID, phone number, user name, exchange response, and access token.

The application class also has a method that reads a stored OTP-verification response and extracts user identity fields for analytics/crash-reporting identity. Treat these values as credentials or personal data: never log or commit them.

## Device and platform identity: important mismatch

The inspected APK has mixed signals that must not be collapsed into a claim of mobile support:

- AppBuildConfig static initialisation contains app version 6.0.10, production environment and ATV platform configuration, plus getters for separate auth, user-service, token-service, configuration, legacy, recommendation, and parental-OTP base categories.
- MainActivity.onCreate() contains the literal ANDROID_TV; dispatchKeyEvent() has remote/key handling.
- The OTP send and verify request builders contain a phone device-type value and phone-oriented login fields, while also carrying device metadata and app/platform headers.
- The playback request schema separately carries manufacturer, model, OS version, serial number, and capability fields.

This shows that phone-labelled OTP request data exists inside a TV-oriented APK. It does not prove that Jio's backend accepts a phone client, that the account is entitled to use the service on a phone, or that the rest of the app uses the same device classification. The discrepancy needs authorised server-side/runtime confirmation.

## Security notes

- The APK contains credential-like static values used in request construction. They are not reproduced here and must not be copied into this reconstruction. Anything embedded in a distributed APK should be treated as extractable, not as a safe server secret.
- Session tokens, cookies, subscriber identifiers, device identifiers, and OTP data must never enter logs, analytics, source control, screenshots, or test fixtures.
- Do not spoof device identity, mint tokens, skip OTP, bypass account restrictions, or reuse another user's session.
- Implement only an authorised sign-in flow supported for the user's account and target device.

## What remains unknown

- Whether the observed auth service currently accepts the phone-labelled OTP flow from a genuine phone app.
- Whether the SSO refresh path and refresh-token path are both active in the same production account flow, and when each is selected.
- Current server policy for device registration, device limits, account plan, and phone entitlement.
- Whether any request requires additional server-issued values not visible in this static method-reference pass.
- Actual runtime response shapes, status codes, expiry behaviour, and logout/revocation semantics.

**Implementation decision:** keep authentication behind a replaceable Kotlin repository interface. Do not implement guessed endpoints or hardcode the original app's embedded values. First establish an officially supported account flow and test it with the user's own account and device.
