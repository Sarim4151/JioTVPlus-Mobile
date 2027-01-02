# Stage 3 — UI-Only Patch Specification (JioTV+ 6.0.10)

> **Status:** Specification only. **No** original APK, DEX, or Smali files have been modified or rebuilt.
> **Target binary (outside Git):** `com.jio.media.jiotvplus` `6.0.10` (`versionCode 6010`), SHA-256 `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384`.
> **Guiding rule:** Smallest reversible UI-only patch. Preserve the entire original streaming, auth, backend, security, Media3, and Widevine implementation untouched.
> **Evidence boundary:** All class, method, line, and register references below are **static analysis** from `apktool` decode. Zero live authentication, Widevine licensing, or physical-phone streaming has been runtime-verified.

---

## 1. Verified `v77` Control Flow & Phone-vs-Tablet Finding

In `smali_classes5/J1/L9.smali`, method `.method public static final j(...)` (`L32120–L40099`):

```smali
# L34280–L34294
invoke-static {}, Li5/A;->K()LJ1/a;
move-result-object v0
invoke-virtual {v0}, LJ1/a;->a()Ljava/lang/String;
move-result-object v0
const-string v1, "ANDROID_TV"
const/4 v8, 0x1
invoke-static {v0, v1, v8}, Ly4/q;->N(Ljava/lang/CharSequence;Ljava/lang/CharSequence;Z)Z
move-result v77
```

**Critical finding:** `v77 == false` is **NOT** phone-only. Because `J1/a.smali` classifies diagonal `< 7.0"` as `"ANDROID_PHONE"`, `>= 7.0"` as `"ANDROID_TABLET"`, and TV/fallback as `"ANDROID_TV"`, **`v77 == false` covers both phones and tablets (and any other non-`"ANDROID_TV"` string)**.

### All Downstream Consumers of `v77` in `J1/L9.j` (Static Complete)

| Line | Register Move | Target Method | Parameter Role | Internal Flow Status |
| --- | --- | --- | --- | --- |
| `L38061` | `move/from16 v5, v77` | `com.jio.jioplay.jiotvplustwo.composables.H7;->a(...)` | Param 5 (`Z`, boolean) | **Unresolved** (`H7.smali` not yet fully traced) |
| `L38652` | `move/from16 v5, v77` | `com.jio.jioplay.jiotvplustwo.composables.H7;->a(...)` *(2nd call site)* | Param 5 (`Z`, boolean) | **Unresolved** (`H7.smali` not yet fully traced) |
| `L38802` | `move/from16 v2, v77` | `com.jio.jioplay.jiotvplustwo.composables.P;->a(LJ1/m7, LJ1/U5, Z, h3/a, Modifier, Composer, I)` | Param 2 (`Z`, boolean) | **Unresolved** (`P.smali` not yet fully traced) |

### Safe Way to Distinguish Phone-Only Layouts (Without Changing Identity)

If phone-specific styling differs from tablet styling, gate **UI-only** layout branches using Compose's `LocalConfiguration.current.smallestScreenWidthDp < 600` (matching the existing `res/*sw600dp*` breakpoint). **Do not** modify `J1/a.smali`, `p061l0/p.j`, or `AppBuildConfig.platformHeader`.

---

## 2. Proposed Modification Status (Gated on Full Trace)

| Target | Smali Path | Current Behavior (Static) | Proposed Action | Status |
| --- | --- | --- | --- | --- |
| `H7.a` & `P.a` | `composables/H7.smali`, `composables/P.smali` | Receive `v77` (`isTv`) from `L9.j` | **Do not edit yet** — trace complete `isTv == false` control flow first | **Unresolved / blocked pending trace** |
| Home screen lambdas | `J1/Z7.smali:879` (`HomeScreen.kt:74`), `Y1/I.smali:230` (`HomeScreen.kt:93`) | Render `HomeScreen` Compose content | **Do not edit yet** — confirm layout constants and callers before proposing any Dp/spacing patch | **Unresolved / blocked pending trace** |
| Player touch overlay | `A2/GestureController.smali`, `A2/GestureHudHide.smali` | Brightness/volume gestures & HUD auto-hide (already injected in audited build) | **No change planned** unless runtime testing shows clipping on narrow screens | **Optional** |
| `MainActivity` orientation | `MainActivity.smali:2160–2192` | `ANDROID_TV` → `0` (`LANDSCAPE`); non-TV → `-1` (`UNSPECIFIED`) | **No change required** — phones already receive `UNSPECIFIED` (`-1`) | **Confirmed** |
| Manifest features | `AndroidManifest.xml:9–23` | All 15 `<uses-feature>` entries (incl. `leanback`) are `required="false"` | **No change required** — preserve verbatim | **Confirmed** |

---

## 3. TV / D-Pad Behavior That MUST Remain Unchanged

- `J1/U5.smali` remote-key handlers: `S2(digit)`, `O2(+1/-1)` (400 ms throttle), `J3()`, `M3(u5, 3)`.
- All `v77 == true` (`ANDROID_TV`) layout branches in `J1/L9.smali`.
- `LANDSCAPE` (`0`) lock when `LJ1/a;->b` matches `"ANDROID_TV"` in `MainActivity.smali:2160–2192`.
- Leanback launcher category (`AndroidManifest.xml:32,64`) and `GlobalSearchVoiceReceiver`.

---

## 4. Protected Invariants (MUST NOT Change Byte-for-Byte)

1. **Initialization & Security:** `JioTvPlusApplication.smali`, `appcheck/AppCheckInitializer.smali` (Play Integrity).
2. **Auth, OTP & Sessions:** `J1/C0401p2.smali` (`g0`, `k0`, `h`, `W`, `X`), `p115w2/b.smali`, `sso/a.smali`.
3. **Backend APIs & Pinning:** `J1/C0401p2.smali` (all 41 Ktor methods), `J1/C0412q2.smali`, `AbstractC0422r2.smali`, `n2/d.smali` (domain allowlist), `p028e2/c.smali` (SPKI SHA-256 pinning).
4. **Device Identity & Platform Headers:** `J1/a.smali`, `p061l0/p.j`, `AppBuildConfig.platformHeader` (no spoofing).
5. **Entitlement & Parental Control:** `C0401p2.{P, a, e, Y, D, b0, i0, l0, I}`.
6. **Playback, Media3 & Widevine DRM:** `J1/U5.smali` (`D0` → `p2.y`), `J1/X6.smali`, `p125y2/C2927k.smali`, `p125y2/{r, q, t, C2922f, n}.smali`.
7. **DEX Integrity:** Do not add Rust, JNI, NDK, or new `.so` libraries.

---

## 5. Rebuild, Alignment, Signing & Binary-Verification Workflow

*(To be executed only after unresolved Stage 3 traces are complete; never commit APKs, assets, or keys.)*

1. **Rebuild:** `apktool b <decoded_dir> -o <unsigned.apk>` (preserving `res/` qualifiers and `lib/{arm64-v8a,armeabi-v7a}/libandroidx.graphics.path.so`).
2. **Align:** `zipalign -f -p 4 <unsigned.apk> <aligned.apk>` and verify with `zipalign -c -v 4 <aligned.apk>`.
3. **Sign:** `apksigner sign --ks <owner_keystore> --out <signed.apk> <aligned.apk>` and verify with `apksigner verify --print-certs <signed.apk>`.
   - *Note:* Re-signing changes the APK certificate digest, preventing in-place updates over a differently signed install and potentially affecting Play Integrity / App Check verification.
4. **Protected-class integrity gate:** Decode `<signed.apk>` and verify **0 SHA-256 diffs** across every class listed in Section 4.
5. **Manifest check:** Verify `package`, `versionCode`, `versionName`, `usesCleartextTraffic`, all 15 `required="false"` `<uses-feature>` entries, and exported components are unchanged.

---

## 6. Rollback Strategy

1. Archive the unmodified baseline `base.apk` (SHA-256 `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384`) outside Git.
2. Express future Smali edits as small, atomic, single-purpose `.patch` diffs.
3. Roll back by reverting the single `.patch`, rebuilding, and re-running the Section 4 protected-class SHA-256 gate (or reinstalling the archived baseline APK).
