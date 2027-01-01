# JioTVPlus-Mobile

An unofficial, phone-first Android reconstruction and modernization project based on structural analysis of an APK supplied by the project owner.

> **Status: reconstruction scaffold.** This repository does not yet contain a complete replacement for the original application, its private backend, account system, DRM configuration, or production playback flows.

## Goals

- Replace TV-first navigation with a polished, responsive Android phone interface.
- Preserve legitimate sign-in and playback only where the original service and account authorize it.
- Use AndroidX Media3 for playback rather than reimplementing codecs or DRM.
- Add a small Rust/JNI module only for measured CPU-heavy, non-platform work.
- Build reproducibly with GitHub Actions.

## Repository layout

- `app/` — Android application (Kotlin + Jetpack Compose).
- `native/core/` — Rust library exposed through JNI.
- `.github/workflows/android.yml` — CI build and APK artifact upload.
- `docs/reverse-engineering.md` — evidence ledger and analysis boundaries.

## Build

Requirements: JDK 17, Android SDK, Android SDK Platform 35, Android Build Tools 35.0.0, and Android NDK 27.2.12479018.

Android-only debug build:

```bash
./gradlew :app:assembleDebug
```

Build with the Rust native library (arm64-v8a):

```bash
cargo install cargo-ndk
cargo ndk -t arm64-v8a -o app/src/main/jniLibs build --manifest-path native/core/Cargo.toml
./gradlew :app:assembleDebug
```

The app has a safe Kotlin fallback when the Rust library is not packaged.

## Legal and security boundaries

This is an independent, unofficial compatibility project. It does not include the supplied APK, extracted proprietary assets, signing keys, tokens, credentials, or copied proprietary source. Do not commit private service endpoints, DRM secrets, user data, or authentication material. Only use accounts and content you are authorized to access. Do not bypass access controls or DRM.

## Current evidence

The inspected APK contains five DEX files and strings identifying the JioTV+ package namespace, Jetpack Compose, AndroidX Media3 1.9.4, Retrofit, Ktor/OkHttp, Room, and an Android Leanback feature declaration. These are static indicators, not proof that all original features can be reproduced. See [reverse-engineering notes](docs/reverse-engineering.md).

## CI

Every push and pull request runs the Android debug build and uploads the APK as a workflow artifact. CI is a build check, not a guarantee that sign-in, service access, DRM, or live playback works.
