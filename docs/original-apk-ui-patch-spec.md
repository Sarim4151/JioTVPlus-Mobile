# Stage 3 — UI-Only Patch Specification (JioTV+ 6.0.10)

> **Status:** Read-only Smali investigation complete for `L9.j` → `H7.a` / `P.a` identification. **No** original APK, DEX, Smali, manifest, or resource files have been modified or rebuilt.
> **Target binary (outside Git):** `com.jio.media.jiotvplus` `6.0.10` (`versionCode 6010`), SHA-256 `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384`.
> **Evidence boundary:** All class, method, line, and register references below are **static analysis** from `apktool` decode. Zero live authentication, Widevine licensing, or physical-phone streaming has been runtime-verified.

---

## 1. Verified `v77` Control Flow & Downstream Consumers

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

- **`v77 == false` is NOT phone-only.** Because `J1/a.smali` classifies diagonal `< 7.0"` as `"ANDROID_PHONE"`, `>= 7.0"` as `"ANDROID_TABLET"`, and TV/fallback as `"ANDROID_TV"`, `v77 == false` includes **both phones and tablets**.
- **Important architectural finding:** All 3 consumers of `v77` in `J1/L9.j` are **player-adjacent composables** — NOT the main Home screen or app-level navigation shell:

| Call Site | Register Move | Target Method | Actual Source File (from `traceEventStart`) | Parameter Role | Internal Flow Status |
| --- | --- | --- | --- | --- | --- |
| `L38061` | `move/from16 v5, v77` | `composables/H7;->a(Item, List, LJ1/c1, LJ1/U5, h3/a, Z, FocusRequester, CoroutineScope, Z, h3/a, h3/a, h3/n, FocusRequester, List, List, h3/k, h3/a, Z, h3/k, h3/k, Composer, I, I, I)V` | `PlayerTabsContent.kt:237` | `p5` (`Z`, forwarded to `v14` at `L282, L7488` and `v6` at `L7931`) | **Unresolved** (7,895-line method; internal `p5` child callee not yet traced) |
| `L38652` | `move/from16 v5, v77` | `composables/H7;->a(...)` *(2nd call site)* | `PlayerTabsContent.kt:237` | `p5` (`Z`) | **Unresolved** (same method as above) |
| `L38802` | `move/from16 v2, v77` | `composables/P;->a(LJ1/m7, LJ1/U5, Z, h3/a, Modifier, Composer, I)V` | `CastDetailOverlay.kt:67` | `p2` (`Z`, forwarded to `v10` at `L182, L219`, `composables/G.<init>` at `L418`, and `v1`/`v3` at `L4753, L4941, L5028`) | **Unresolved** (5,053-line method; `composables/G` not yet traced) |

### Verified `HomeScreen.kt` Lambda Evidence (No Layout Patch Proposed Yet)

- `smali_classes5/J1/Z7.smali:879` (`HomeScreen.kt:74`): Uses `LJ1/U5`, `kotlinx.coroutines.B`, and **`androidx.compose.material3.DrawerState`** (constructed via `LD2/b.<init>(..., 10, ...)` inside Compose `remember`).
- `smali_classes5/Y1/I.smali:230` (`HomeScreen.kt:93`): Reads `State<Number>` (`intValue()`), `State<LJ1/X0>`, `State<JioTvPlusConfig>`, and `LJ1/U5`.
- Because these snippets are inside large R8-compiled Compose lambdas (with `DrawerState` and `JioTvPlusConfig`-driven state), **no Dp or layout constant edit is proposed yet** until the full emitted Compose layout calls inside `Z7`/`I` are mapped.

---

## 2. Safest Phone-Only Adaptation Boundary

- **Finding:** **No safe, isolated phone-only Smali branch has been proven yet** inside `H7.a`, `P.a`, or `HomeScreen.kt`.
- **No speculative patch is recommended.** Do **not** modify `H7.smali`, `P.smali`, `L9.smali`, `Z7.smali`, or `Y1/I.smali` until the child composables receiving `p5`/`p2` and the full `HomeScreen` `DrawerState` layout are traced.
- **Confirmed non-changes:**
  - `MainActivity.smali:2160–2192` — already passes `SCREEN_ORIENTATION_UNSPECIFIED` (`-1`) for non-TV devices (`ANDROID_PHONE` / `ANDROID_TABLET`).
  - `AndroidManifest.xml:9–23` — all 15 `<uses-feature>` entries (incl. `leanback`) are already `required="false"`.
- **Future phone-only gating principle:** If a phone-specific UI layout branch is later required without touching `J1/a.smali`, backend device identity, or platform headers, gate purely inside the UI composable using `LocalConfiguration.current.smallestScreenWidthDp < 600` (matching existing `res/*sw600dp*`).

---

## 3. TV / D-Pad Behavior & Protected Invariants (MUST NOT Change)

- `J1/U5.smali` remote-key handlers (`S2`, `O2`, `J3`, `M3`) and playback dispatch (`D0` → `p2.y`).
- All `v77 == true` (`ANDROID_TV`) branches in `J1/L9.smali`, `H7.a`, and `P.a`.
- `MainActivity.smali:2160–2192` `LANDSCAPE` (`0`) lock when `LJ1/a;->b` matches `"ANDROID_TV"`.
- `JioTvPlusApplication.smali`, `appcheck/AppCheckInitializer.smali` (Play Integrity).
- `J1/C0401p2.smali` (all 41 Ktor methods: OTP, token refresh, catalogue, EPG, search, favourites, entitlements, parental controls), `J1/C0412q2.smali`, `AbstractC0422r2.smali`.
- `n2/d.smali` (domain allowlist), `p028e2/c.smali` (SPKI SHA-256 pinning), `p115w2/b.smali`, `sso/a.smali`.
- `J1/a.smali`, `p061l0/p.j`, `AppBuildConfig.platformHeader` (no device-identity spoofing).
- `J1/X6.smali`, `p125y2/C2927k.smali`, `p125y2/{r, q, t, C2922f, n}.smali` (Media3 & Widevine DRM).
- No Rust, JNI, NDK, or new `.so` libraries.

---

## 4. Rebuild, Verification & Rollback Requirements (For Any Future Approved Patch)

1. Rebuild with `apktool b`, align with `zipalign -f -p 4`, sign with `apksigner sign` (note: re-signing changes the cert digest and can affect update installs and Play Integrity / App Check).
2. Decode signed output and verify **0 SHA-256 diffs** across every protected class in Section 3.
3. Archive baseline `base.apk` (SHA-256 `01f4e6c0...`) outside Git and keep any future edits as minimal, single-purpose `.patch` diffs for clean rollback.
