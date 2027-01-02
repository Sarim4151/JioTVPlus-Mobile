# Stage 3 — UI-Only Patch Specification (JioTV+ 6.0.10)

> **Status:** Read-only static trace complete through leaf lambdas (`h6`, `R1/U`, `G`). **No safe, isolated phone-only Smali patch has been proven yet.** No APK, DEX, Smali, manifest, or resource files have been modified or rebuilt.
> **Target binary (outside Git):** `com.jio.media.jiotvplus` `6.0.10` (`versionCode 6010`), SHA-256 `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384`.
> **Evidence boundary:** All class, method, line, field, and register references are **static analysis** from `apktool` decode. Zero live authentication, Widevine licensing, or physical-phone streaming has been runtime-verified.

---

## 1. Complete `v77` Static Trace (`L9.j` → Leaf Lambdas)

In `smali_classes5/J1/L9.smali`, `.method public static final j(...)` (`L32120–L40099`):
- `L34280–L34294`: `boolean v77 = Ly4/q.N(Li5/A.K().a(), "ANDROID_TV", true)` (case-insensitive substring match).
- **`v77 == false` is NOT phone-only:** `J1/a.smali` classifies diagonal `< 7.0"` as `"ANDROID_PHONE"` and `>= 7.0"` as `"ANDROID_TABLET"`, so `v77 == false` covers **both phones and tablets**.

### Exact Consumer Chain (All 3 Call Sites in `J1/L9.j`)

| Call Site | Register | Direct Callee (Source) | Compiler Boilerplate | Actual Leaf Lambda Receiving `isTv` |
| --- | --- | --- | --- | --- |
| `L38061` | `v5 = v77` | `composables/H7.a` (`PlayerTabsContent.kt:237`, 7,895 lines) | `L282` `Composer.changed(Z)`; `L7931–L7963` `composables/l6.<init>` (`ScopeUpdateScope` wrapper) | **`composables/h6.<init>`** (`L7488–L7532`, param 14 → field `h6;->n:Z` at `L142`, read at `L291`) inside `AnimatedContent` (`PlayerTabsContent.kt:953`, `L7567`) |
| `L38652` | `v5 = v77` | `composables/H7.a` *(2nd call site)* | Same as above | Same as above |
| `L38802` | `v2 = v77` | `composables/P.a` (`CastDetailOverlay.kt:67`, 5,053 lines) | `L182/L219` `Composer.changed(Z)`; `composables/G.smali` (266 lines — **100% `updateChangedFlags` recomposition wrapper**, 3 switch cases at `L116, L181, L246`) | **`LR1/U.<init>`** (`L4753–L4783`, param 1 → field `LR1/U;->b:Z` at `L38, L61`, read at `L461, L1645`; `CastDetailOverlay.kt:296`). Note: `R1/U.smali` is R8-merged with `ClassicTvNetworkErrorScreen.kt:109` (`L686`) |

**Key facts proven:**
1. **`H7.a` has zero direct `if` branches on `p5` itself** — it forwards `p5` into `h6;->n` inside `AnimatedContent`.
2. **`composables/G.smali` is pure compiler-generated recomposition boilerplate** — zero layout or conditional UI logic.
3. **`P.a` forwards `p2` into `LR1/U;->b`** (Cast detail overlay inside the player screen).
4. **Neither `H7.a` nor `P.a` controls the main Home screen or app-level phone-vs-TV navigation shell.**

---

## 2. Verified `HomeScreen.kt` → `B1.a` / `o4.d` / `o4.a` (`BottomNavigationBar`)

- **`J1/Z7.smali:879` (`HomeScreen.kt:74`) → `composables/B1.a` (`L1016`, `DrawerContent.kt:66`):**
  - Renders the existing navigation drawer (`DrawerContent`, `DrawerHeader`, `UserProfileSection`, `ProfileAvatar`, `ProfileInfo`, `DrawerMenuItems`, `DrawerMenuItem`, `DrawerFooter`).
- **`Y1/I.smali:230` (`HomeScreen.kt:93`) → `composables/o4.d` (`L515`, `MainContent.kt:121`):**
  - **`o4.smali:3134–3189` (`ANDROID_TV` check) — CONFIRMED:** Computes:
    `v15 = !containsIgnoreCase(LJ1/a->b, "ANDROID_TV") && (config?.data?.getShowLayerCorousel() == true)`
    `v15` is checked at `L3447` (`if-eqz v15, :cond_34`) and `L3541` (`if-eqz v15, :cond_35`) — it controls the **layer carousel**, **not** `BottomNavigationBar`, and covers both phones and tablets.
  - **`o4.a` — `BottomNavigationBar (MainContent.kt:720)` (`L7 / L217`):** Only **2 callers** in `smali_classes5`:
    - **`X1/h.smali:628`** (`MainContent.<anonymous>.<anonymous> (MainContent.kt:348)`) — the **only** real UI call site. Reads `LX1/h;->b:Z` (`L496`, passed from `o4.d` param `p8` at `o4.smali:4293`). When `false` (`if-nez v2, :cond_9`, `L501`), renders `o4.a(items, selectedIndex, LJ1/i0)`. When `true`, skips `BottomNavigationBar` completely.
    - **`Y1/f.smali:195`** — compiler-generated Compose recomposition wrapper (returns `LR2/D;->a`).
  - **Callers of `o4.d` (`MainContent.kt:121`) — ALL 2 traced:**
    - **`Y1/I.smali:515`** (`HomeScreen.kt:93`) — passes `v24` as `p8`, read from **`MutableState<Boolean>` (`v6`)** at `Y1/I.smali:380–401`, with setter lambda `LZ1/j(25, v6)` passed as `p9` (`v25`). `LZ1/j.smali` is a shared `packed-switch` `Function1<Boolean, Unit>` calling `MutableState.setValue(p1)`. Inside `o4.d`, `p9` is forwarded to:
      - `L4289` → **`LX1/h.<init>`** (alongside `p8`, feeding `LJ1/i0` `BottomNavigationBar` click handling).
      - `L4323, L4380` → **`composables/Y3.<init>`** (wrapped in `rememberComposableLambda` at `L4398`).
      - `L4915` → **`LR1/e.<init>`** (recomposition wrapper).
      - **`p8` is therefore a dynamic UI visibility toggle, NOT a phone/tablet/TV check.**
    - **`R1/e.smali:272`** — compiler-generated Compose recomposition wrapper forwarding `LR1/e;->e:Z`.
- **Actual layout dimensions recovered (static, no invented values):**
  - **`composables/a8.smali` (`876` lines, `BottomNavigationBar.<anonymous> (MainContent.kt:722)`):** Uses standard **Material 3 `NavigationBarKt.NavigationBarItem(...)`** (`L624`) and **`NavigationBarItemDefaults.colors-69fazGs(...)`** (`L405`). **No custom bar/item `Dp` dimensions are hardcoded** — bottom navigation uses Material 3 library defaults.
  - **`composables/B1.smali` (`5,246` lines, `DrawerContent.kt`):** Uses responsive `fillMaxHeight$default` (`L329`) and `fillMaxWidth$default` (`L822, L2095, L3378, L4303, L5006`); `padding-3ABfNKs` (`L1299, L4322, L5029`) and `size-3ABfNKs` (`L1724, L3961`) derive their `Dp` arguments via `int-to-float` (`i2f`) from integer registers rather than inline `const/high16` float literals (exact integer sources marked unresolved).
  - **`composables/Y3.smali` (`580` lines):** `MainContent.<anonymous>.<anonymous> (MainContent.kt:367)` — the sibling content slot rendered after `BottomNavigationBar` (`MainContent.kt:348`).

---

## 2b. Final Go / No-Go Decision

- **Decision: NO-GO for speculative Smali edits right now.**
- **Why (evidence-backed):**
  1. `MainActivity.smali:2160–2192` **already** uses `SCREEN_ORIENTATION_UNSPECIFIED` (`-1`) for non-TV devices (`ANDROID_PHONE` / `ANDROID_TABLET`).
  2. `AndroidManifest.xml:9–23` **already** marks all 15 `<uses-feature>` entries (including `leanback`) as `required="false"`.
  3. `BottomNavigationBar` (`o4.a` / `composables/a8`) **already** uses standard Material 3 `NavigationBarItem` library defaults.
  4. `DrawerContent` (`composables/B1.a`) **already** uses responsive `fillMaxHeight$default` / `fillMaxWidth$default` modifiers.
  5. **No isolated, proven phone-UX defect exists in static bytecode alone** — patching `H7`, `P`, `L9`, `B1`, `o4`, `a8`, or `Y3` speculatively risks Compose slot-table corruption without proven benefit.
- **When to switch to GO:** Only after runtime testing of the unmodified baseline on an actual phone identifies a concrete visual/touch defect (e.g., clipped HUD, wrong drawer width, or hidden `BottomNavigationBar`), at which point apply the single targeted UI-only `smallestScreenWidthDp < 600` patch outside protected classes.
- **Existing screen-size / Compose window checks (CONFIRMED):**
  - Across `com/jio/jioplay/`, `J1/`, `X1/`, and `Y1/`:
    - `smallestScreenWidthDp`: **0 matches**
    - `screenWidthDp`: **0 matches**
    - `WindowSizeClass`: **0 matches**
    - `getLocalConfiguration()`: **1 match** — `composables/kb.smali:4214`, which reads **`Configuration.screenHeightDp * 0.95f`** (height sizing only, NOT a phone-width check).
- **Proposed `smallestScreenWidthDp < 600` UI-only design (NOT IMPLEMENTED):**
  - **Technically safe in principle:** Reading `LocalConfiguration.current.smallestScreenWidthDp < 600` strictly at the Compose UI layer leaves `J1/a.smali`, `p061l0/p.j`, `AppBuildConfig.platformHeader`, OTP, App Check, Play Integrity, entitlements, Media3, and Widevine untouched, and preserves both TV (`v77 == true`) and tablet (`>= 600dp`) layouts.
  - **Smali pattern (for any future approved patch):**
    ```smali
    invoke-static {}, Landroidx/compose/ui/platform/AndroidCompositionLocals_androidKt;->getLocalConfiguration()Landroidx/compose/runtime/ProvidableCompositionLocal;
    move-result-object vA
    invoke-interface {vComposer, vA}, Landroidx/compose/runtime/Composer;->consume(Landroidx/compose/runtime/CompositionLocal;)Ljava/lang/Object;
    move-result-object vA
    check-cast vA, Landroid/content/res/Configuration;
    iget vA, vA, Landroid/content/res/Configuration;->smallestScreenWidthDp:I
    const/16 vB, 0x258   # 600 dp
    if-lt vA, vB, :cond_phone
    ```
  - **Regression risks:** Compose slot-table corruption if inserted across an unbalanced `startReplaceGroup`/`endReplaceGroup`; register clobbering if locals aren't increased safely; unintended bar/drawer overlap until `composables/a8.smali` and `B1.a` width/padding are traced.
  - **Remaining unknowns:** Full `Dp` layout literals inside `composables/a8.smali` and `B1.a` (`L560+`), exact `o4.d` `L4323/L4380/L4915` receivers of `p9`, and all runtime auth/DRM/streaming behavior.

---

## 3. Patch Decision: No Speculative Patch Recommended

- **Decision:** **Do NOT patch `H7.smali`, `P.smali`, `G.smali`, `h6.smali`, `R1/U.smali`, `L9.smali`, `Z7.smali`, or `Y1/I.smali` yet.** No isolated, safe phone-only Smali branch has been proven.
- **Confirmed non-changes (no patch required):**
  - `MainActivity.smali:2160–2192` — already passes `SCREEN_ORIENTATION_UNSPECIFIED` (`-1`) for non-TV devices (`ANDROID_PHONE` / `ANDROID_TABLET`).
  - `AndroidManifest.xml:9–23` — all 15 `<uses-feature>` entries (incl. `leanback`) are already `required="false"`.
- **Future phone-only rule:** Any eventual UI-only patch must preserve both TV/D-pad (`v77 == true`) and tablet (`>= 600dp`) behavior — e.g. gating on `LocalConfiguration.current.smallestScreenWidthDp < 600` without touching `J1/a.smali`, `p061l0/p.j`, or `AppBuildConfig.platformHeader`.

---

## 4. Protected Invariants (MUST NOT Change Byte-for-Byte)

- `JioTvPlusApplication.smali`, `appcheck/AppCheckInitializer.smali` (Play Integrity).
- `J1/C0401p2.smali` (all 41 Ktor methods: OTP, token refresh, catalogue, EPG, search, favourites, entitlements, parental controls), `J1/C0412q2.smali`, `AbstractC0422r2.smali`.
- `n2/d.smali` (domain allowlist), `p028e2/c.smali` (SPKI SHA-256 pinning), `p115w2/b.smali`, `sso/a.smali`.
- `J1/a.smali`, `p061l0/p.j`, `AppBuildConfig.platformHeader` (no device-identity spoofing).
- `J1/U5.smali` (`S2`, `O2`, `J3`, `M3`, `D0` → `p2.y`), `J1/X6.smali`, `p125y2/C2927k.smali`, `p125y2/{r, q, t, C2922f, n}.smali` (Media3 & Widevine DRM).
- No Rust, JNI, NDK, or new `.so` libraries.
