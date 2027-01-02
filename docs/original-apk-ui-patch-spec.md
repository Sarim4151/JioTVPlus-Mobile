# Stage 3 — UI-Only Patch Specification (JioTV+ 6.0.10)

> **Status:** Specification only. **No** original APK, DEX, or Smali files have been modified or rebuilt.
> **Target binary (outside Git):** `com.jio.media.jiotvplus` `6.0.10` (`versionCode 6010`), SHA-256 `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384`.
> **Guiding rule:** Smallest reversible UI-only patch. Preserve the entire original streaming, auth, backend, security, Media3, and Widevine implementation untouched.
> **Evidence boundary:** All class/method references are **static analysis** from `apktool` decode. Zero live authentication, DRM licensing, or phone streaming has been runtime-verified.

---

## 1. Proposed Files / Classes / Methods

| Target | Smali Path | Current Behavior (Static) | Intended Phone Behavior | Proposed Minimal Smali Change | Confidence |
| --- | --- | --- | --- | --- | --- |
| Main screen host TV/phone flag | `smali_classes5/J1/L9.smali:34280–34296` | Computes boolean `v77 = containsIgnoreCase(J1.a.a(), "ANDROID_TV")` | Keep `v77 == true` for TV/D-pad; ensure `v77 == false` selects compact phone layout, touch spacing, and scrollable rails | **Minimal:** adjust only the `v77 == false` UI layout branch (spacing/sizing/navigation chrome) after inspecting downstream consumers of `v77` | Confirmed branch; layout tweaks require Stage 4 diff inspection |
| Home screen lambdas | `smali_classes5/J1/Z7.smali:879` (`HomeScreen.kt:74`), `smali_classes5/Y1/I.smali:230` (`HomeScreen.kt:93`) | Renders `HomeScreen` Compose lambdas | Touch-friendly phone card spacing, padding, and scroll ergonomics | **Minimal:** adjust only Compose `Dp` constants / arrangement parameters in the phone branch; do not touch ViewModel callbacks | Confirmed lambdas; exact Dp constants to be verified before editing |
| Player touch overlay *(optional)* | `smali_classes5/A2/GestureController.smali`, `smali_classes5/A2/GestureHudHide.smali` | Handles brightness/volume touch gestures & HUD auto-hide (already injected in audited build) | Keep touch HUD responsive and unobtrusive on narrow phone screens | **None unless runtime testing shows HUD clipping**; if touched, edit only layout/alpha/timeout constants | Confirmed present; provenance unverified |
| `MainActivity` orientation | `smali_classes5/com/jio/jioplay/jiotvplustwo/MainActivity.smali:2160–2192` | `ANDROID_TV` → `0` (`LANDSCAPE`); non-TV (`ANDROID_PHONE`/`ANDROID_TABLET`) → `-1` (`UNSPECIFIED`) | Phones use responsive portrait/landscape | **No change required** — non-TV devices already receive `SCREEN_ORIENTATION_UNSPECIFIED` (`-1`) | Confirmed |
| Manifest features | `AndroidManifest.xml:9–23` | All 15 `<uses-feature>` entries (incl. `android.software.leanback`) are `required="false"` | Phone-installable without TV hardware requirement | **No change required** — preserve verbatim | Confirmed |

---

## 2. TV / D-Pad Behavior That MUST Remain Unchanged

- `J1/U5.smali` remote-key handlers: `S2(digit)`, `O2(+1/-1)` (400 ms throttle), `J3()`, `M3(u5, 3)`.
- All `v77 == true` (`ANDROID_TV`) layout branches in `J1/L9.smali`.
- `LANDSCAPE` (`0`) lock when `LJ1/a;->b` matches `"ANDROID_TV"` in `MainActivity.smali:2160–2192`.
- Leanback launcher category (`AndroidManifest.xml:32,64`) and `GlobalSearchVoiceReceiver`.

---

## 3. Protected Invariants (MUST NOT Change Byte-for-Byte)

The following classes and behaviors must be **completely excluded** from any patch:

1. **Initialization & Security:** `JioTvPlusApplication.smali`, `appcheck/AppCheckInitializer.smali` (Play Integrity).
2. **Auth, OTP & Sessions:** `J1/C0401p2.smali` (`g0`, `k0`, `h`, `W`, `X`), `p115w2/b.smali`, `sso/a.smali`.
3. **Backend APIs & Pinning:** `J1/C0401p2.smali` (all 41 Ktor methods), `J1/C0412q2.smali`, `AbstractC0422r2.smali`, `n2/d.smali` (domain allowlist), `p028e2/c.smali` (SPKI SHA-256 pinning).
4. **Device Identity & Platform Headers:** `J1/a.smali`, `p061l0/p.j`, `AppBuildConfig.platformHeader` (no spoofing).
5. **Entitlement & Parental Control:** `C0401p2.{P, a, e, Y, D, b0, i0, l0, I}`.
6. **Playback, Media3 & Widevine DRM:** `J1/U5.smali` (`D0` → `p2.y`), `J1/X6.smali`, `p125y2/C2927k.smali`, `p125y2/{r, q, t, C2922f, n}.smali`.
7. **DEX Integrity:** Do not add Rust, JNI, NDK, or new `.so` libraries.

---

## 4. Rebuild, Alignment, Signing & Binary-Verification Workflow

*(To be executed in Stage 4 outside Git; never commit APKs, extracted assets, or signing keys.)*

1. **Rebuild:** `apktool b <decoded_dir> -o <unsigned.apk>` (preserving existing `res/` qualifiers and `lib/{arm64-v8a,armeabi-v7a}/libandroidx.graphics.path.so`).
2. **Align:** `zipalign -f -p 4 <unsigned.apk> <aligned.apk>` and verify with `zipalign -c -v 4 <aligned.apk>`.
3. **Sign:** `apksigner sign --ks <owner_keystore> --out <signed.apk> <aligned.apk>` and verify with `apksigner verify --print-certs <signed.apk>`.
   - *Note:* Re-signing changes the APK certificate digest, which prevents in-place updates over a differently signed install and can affect Play Integrity / App Check verification at runtime.
4. **Protected-class integrity check (mandatory gate):**
   - Decode `<signed.apk>` into a clean temp dir and compute SHA-256 checksums of every protected `.smali` file listed in Section 3.
   - Require **0 diffs** against the unmodified baseline decode for every protected class.
   - Confirm only the explicitly approved UI `.smali` files differ.
5. **Manifest check:** Verify `package`, `versionCode`, `versionName`, `usesCleartextTraffic`, all 15 `required="false"` `<uses-feature>` entries, and exported components are unchanged.

---

## 5. Rollback Strategy

1. Keep the unmodified baseline `base.apk` (SHA-256 `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384`) archived locally outside Git.
2. Store Stage 4 modifications as small, atomic, single-purpose unified diffs (`.patch` files) rather than bulk binary replacements.
3. To roll back any patch: revert the single `.patch` file, rebuild, re-run the Section 4 protected-class SHA-256 gate, or reinstall the archived baseline APK (requires matching signature or clean uninstall/reinstall).
