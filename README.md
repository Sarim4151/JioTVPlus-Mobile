# JioTVPlus-Mobile

An unofficial, phone-first Android reconstruction and modernization project based on structural analysis of an APK supplied by the project owner.

> **Status: reconstruction scaffold.** The repository does not yet contain a complete replacement for the original application, its private backend, account system, DRM configuration, or production playback flows.

## Goals

- Replace TV-first navigation with a polished, responsive Android phone interface.
- Preserve legitimate sign-in and playback only where the original service and account authorize it.
- Use AndroidX Media3 for playback rather than reimplementing codecs or DRM.
- Keep platform services and app logic in Kotlin; introduce other languages only if profiling proves a concrete need.
- Build reproducibly with GitHub Actions.

## Repository layout

- `app/` — Android application (Kotlin + Jetpack Compose).
- `app/.../feature/auth` — UI-safe authentication states and repository contract.
- `app/.../feature/catalogue` — channel, home, search, and EPG domain contracts.
- `app/.../feature/player` — playback authorization and player-state contracts.
- `.github/workflows/android.yml` — CI build and APK artifact upload.
- `docs/reverse-engineering.md` — evidence ledger and analysis boundaries.
- `docs/base-apk-audit.md` — consolidated original APK identity, static findings, confidence limits and exhaustive-audit checklist.
- `docs/JIOTVPLUS_COMPLETE_APK_ANALYSIS.txt` — complete JADX + apktool static analysis report for the supplied APK.
- `docs/evidence-reconciliation.md` — reconciled findings across all static docs, repackaging indicators, contradictions, and safe independent scope.
- `docs/implementation-status.md` — living status ledger (CI-verified, mocked, blocked, remaining work).
- `docs/authentication-flow.md` — OTP, token exchange, session and App Check evidence.
- `docs/catalogue-and-epg-flow.md` — catalogue, search, guide and Remote Config evidence.
- `docs/playback-flow.md` — playback request, Media3 player and DRM evidence boundaries.
- `docs/mobile-implementation-architecture.md` — staged phone-first implementation plan and security boundaries.

## Build

Requirements: JDK 17, Android SDK, Android SDK Platform 35, and Android Build Tools 35.0.0.

```bash
gradle :app:assembleDebug
```

## Legal and security boundaries

This is an independent, unofficial compatibility project. It does not include the supplied APK, extracted proprietary assets, signing keys, tokens, credentials, or copied proprietary source. Do not commit private service endpoints, DRM secrets, user data, or authentication material. Only use accounts and content you are authorized to access. Do not bypass access controls or DRM.

## Current evidence

The inspected APK contains five DEX files and strings identifying the JioTV+ package namespace, Jetpack Compose, AndroidX Media3 1.9.4, Retrofit, Ktor/OkHttp, Room, and an Android Leanback feature declaration. Static analysis traced phone-marked OTP request construction, catalogue/EPG request families, playback authorization, and Media3 source construction. It did not establish phone-classified catalogue/playback authorization or the complete DRM licence flow. See the flow documents for evidence and limitations.

The current Kotlin contracts are transport-independent foundations only. They do not make network requests or claim that Jio's service accepts this app.

## CI

Every push and pull request runs the Android debug build and uploads the APK as a workflow artifact. CI is a build check, not a guarantee that sign-in, service access, DRM, or live playback works.
