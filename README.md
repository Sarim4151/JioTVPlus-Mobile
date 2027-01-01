# JioTVPlus-Mobile

An unofficial, phone-first Android reconstruction and modernization project based on structural and static method-level analysis of an APK supplied by the project owner.

> **Status: reconstruction scaffold.** This repository does not yet contain a complete replacement for the original application, its private backend, account system, DRM configuration, or production playback flows.

## Goals

- Replace TV-first navigation with a polished, responsive Android phone interface.
- Preserve legitimate sign-in and playback only where the original service and account authorize them.
- Use AndroidX Media3 for playback rather than reimplementing codecs or DRM.
- Keep the application Kotlin-only with Jetpack Compose; do not introduce Rust, NDK, JNI, or another language for this project.
- Build reproducibly with GitHub Actions.

## Repository layout

- app/ — Android application (Kotlin + Jetpack Compose).
- .github/workflows/android.yml — CI build and APK artifact upload.
- docs/reverse-engineering.md — evidence ledger and analysis boundaries.
- docs/authentication-flow.md — static OTP, token-exchange, and refresh call paths.
- docs/catalogue-and-epg-flow.md — screen, catalogue, favourites, and EPG call paths.
- docs/playback-flow.md — playback request, Media3 source, and DRM handoff findings.

## Build

Requirements: JDK 17, Android SDK, Android SDK Platform 35, and Android Build Tools 35.0.0.

    gradle :app:assembleDebug

## Legal and security boundaries

This is an independent, unofficial compatibility project. It does not include the supplied APK, extracted proprietary assets, signing keys, tokens, credentials, or copied proprietary source. Do not commit service host values, credential-like request values, DRM secrets, user data, or authentication material. Only use accounts and content you are authorized to access. Do not bypass access controls or DRM.

## Current evidence

The inspected APK contains five DEX files and app-owned method references for OTP authentication, token exchange/refresh, screen/catalogue/EPG requests, playback requests, and a Media3 DRM-aware HLS/DASH player path. These are static findings—not proof that the service accepts a phone client or that a phone can receive a valid playback licence. See the [reverse-engineering notes](docs/reverse-engineering.md).

## CI

Every push and pull request runs the Android debug build and uploads the APK as a workflow artifact. CI is a build check, not a guarantee that sign-in, service access, DRM, or live playback works.
