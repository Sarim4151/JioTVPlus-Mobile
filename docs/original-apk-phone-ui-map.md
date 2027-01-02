# Original APK Phone UI Map — JioTV+ 6.0.10

> **Stage:** Read-only static Smali / resource / manifest mapping. **No** original APK, DEX, or Smali files have been modified in this task.
> **Source binary inspected (outside Git):** `/sdcard/Download/Telegram/base.apk` (`com.jio.media.jiotvplus` `6.0.10` / `versionCode 6010`, SHA-256 `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384`).
> **Evidence boundary:** Every entry below is **static analysis only**. **Zero** runtime execution, live login, backend authorization, DRM licensing, or streaming has been verified.

---

## 1. Main Activity & Application Initialization

| Component | Exact Smali Path | Key Static Findings |
| --- | --- | --- |
| `JioTvPlusApplication` | `smali_classes5/com/jio/jioplay/jiotvplustwo/JioTvPlusApplication.smali` | Initializes `p061l0.D.f27269a`, `AppCheckInitializer.initialize(this, false)`, Crashlytics, `RemoteConfigManager.initialize(false)`, `M0.b.f5470b = new C0233a(...)` (`J1/a.smali`), `n2.d` allowlist, `p115w2.b` prefs, Coil 3, `AnalyticsLib` |
| `MainActivity` | `smali_classes5/com/jio/jioplay/jiotvplustwo/MainActivity.smali` | Manifest (`AndroidManifest.xml:56`): `exported="true"`, `launchMode="singleTask"`, `configChanges="keyboard|keyboardHidden|navigation|orientation|screenLayout|uiMode|screenSize|smallestScreenSize|density"`. Only `setRequestedOrientation` call in `J1/` or `com/` is at `MainActivity.smali:2192` |
| Manifest features | `AndroidManifest.xml:9–23` | All 15 `<uses-feature>` entries (including `android.software.leanback` line 9 and `android.hardware.touchscreen` line 10) already have `android:required="false"` |

---

## 2. Original TV Navigation & Screen Routing (Verified Smali Branches)

- **Root Compose host:** `smali_classes5/J1/T0.smali` exposes `static final a: ComposableLambda` (instantiating `LA2/b;-><init>(6)` with key `0x757d3a8d`).
- **Orientation branch (`MainActivity.smali:2160–2192` — CONFIRMED):**
  - Reads `LJ1/a;->b` and calls `Ly4/q;->N(p1, "ANDROID_TV", v0)` (case-insensitive substring check).
  - If true: passes `v8` (`0` = `SCREEN_ORIENTATION_LANDSCAPE`) to `setRequestedOrientation(I)`.
  - If false (`:cond_4`): passes `-1` (`SCREEN_ORIENTATION_UNSPECIFIED`) to `setRequestedOrientation(I)`.
  - *Implication:* Phones classified as `ANDROID_PHONE` by `J1/a.smali` **already** receive `UNSPECIFIED` orientation. No `MainActivity.smali:2192` patch is required for standard phones.
- **Main ViewModel / state holder:** `smali_classes5/J1/U5.smali`
  - `ANDROID_TV` check at lines `28142–28156`: reads `LJ1/a;->b`, compares via `Ly4/q;->N(..., "ANDROID_TV", v2)`, then inspects `ScreenModel$Data$Item.getContentType()`.
  - Handles D-pad / TV remote keys: `S2(digit)`, `O2(+1/-1)` (400 ms throttle), `J3()` / `M3(u5, 3)`, and routes channel playback through `U5.D0` → `LJ1/p2.y`.
- **Other confirmed `"ANDROID_TV"` call sites in `J1/`:**
  - `smali_classes5/J1/L9.smali:34280–34296`: calls `Li5/A;->K()LJ1/a;` → `LJ1/a;->a()Ljava/lang/String;` → `Ly4/q;->N(..., "ANDROID_TV", 1)` into boolean register `v77`.
  - `smali_classes5/J1/m5.smali:278–298`: calls `Li5/A;->K()LJ1/a;` → reads `LJ1/a;->b` → `Ly4/q;->N(..., "ANDROID_TV", v0)` before inspecting `ScreenModel$Data$Item.getContentType()`.
  - `smali_classes5/J1/a.smali:39,270`: constructor initializes default `"ANDROID_TV"` and checks for `com.jio.store` (`PackageManager.getPackageInfo`) before falling through to diagonal-size classification (`lines 172–215`).
- **Deep-link bus:** `J1.R9` (`R9.f2703e`, sealed routes `p032f2.{a..g}` including `open.settings` and voice search `p032f2.e`).

---

## 3. Existing Phone-Compatible Screens & Device Classifier

- **Device classifier:** `smali_classes5/J1/a.smali`
  - Computes diagonal screen inches from `DisplayMetrics.widthPixels / xdpi` and `heightPixels / ydpi` (lines `172–187`).
  - Compares against `7.0` (`0x401c000000000000L`, line `202`):
    - `>= 7.0"` → `"ANDROID_TABLET"` (line `209`)
    - `< 7.0"` → `"ANDROID_PHONE"` (line `215`)
    - Fallback / TV box → `"ANDROID_TV"` (lines `39, 270`)
- **Existing `HomeScreen.kt` Compose lambdas confirmed in Smali:**
  - `smali_classes5/J1/Z7.smali:879` — `"com.jio.jioplay.jiotvplustwo.composables.HomeScreen.<anonymous> (HomeScreen.kt:74)"` (instantiated in `smali_classes5/J1/L9.smali:11971,11985` and `smali_classes5/a2/v.smali:1608,1616`)
  - `smali_classes5/Y1/I.smali:230` — `"com.jio.jioplay.jiotvplustwo.composables.HomeScreen.<anonymous> (HomeScreen.kt:93)"`
- **Important absence:** `smallestScreenWidthDp` does **not** appear anywhere in `smali_classes5` (0 matches). Layout adaptation in the original build uses the diagonal classifier (`J1/a.smali`) and Android `sw600dp` resource qualifiers rather than an explicit Compose `smallestScreenWidthDp < 600` check.

---

## 4. Compose Navigation Entry Points & Key UI Classes

| Role | Smali Path | Verified Source / Notes |
| --- | --- | --- |
| Root Compose lambda | `smali_classes5/J1/T0.smali` → `LA2/b` (`case 6`) | Mounted inside `MainActivity` `ComposeView` |
| Main screen host & rails | `smali_classes5/J1/L9.smali` (`L9.j`, `L32120–L40099`) | Computes `v77` (`L34280–L34294`) and passes it to `H7.a` (`L38061, L38652`) and `P.a` (`L38802`) |
| Player tabs composable | `smali_classes5/com/jio/jioplay/jiotvplustwo/composables/H7.smali` (`H7.a`) | `PlayerTabsContent.kt:237` (7,895 lines); no direct `if` on `p5`; forwards `p5` → `composables/h6;->n:Z` (`PlayerTabsContent.kt:953`, inside `AnimatedContent`) & `composables/l6` (recomposition wrapper) |
| Cast detail overlay | `smali_classes5/com/jio/jioplay/jiotvplustwo/composables/P.smali` (`P.a`) | `CastDetailOverlay.kt:67` (5,053 lines); `composables/G.smali` (266 lines) is pure `updateChangedFlags` recomposition boilerplate; forwards `p2` → `LR1/U;->b:Z` (`CastDetailOverlay.kt:296`; R8-merged with `ClassicTvNetworkErrorScreen.kt:109`) |
| Home screen drawer lambda | `smali_classes5/J1/Z7.smali:879` (`HomeScreen.kt:74`) | Delegates at `L1016` to **`composables/B1.a`** (`DrawerContent.kt:66`) |
| Drawer UI implementation | `smali_classes5/com/jio/jioplay/jiotvplustwo/composables/B1.smali` (5,246 lines) | Contains `DrawerContent` (`L285`), `DrawerHeader` (`L802`), `UserProfileSection` (`L4889`), `ProfileAvatar` (`L3717`), `ProfileInfo` (`L4283`), `DrawerMenuItems` (`L3358`), `DrawerMenuItem` (`L2075`, `B1.d`), `DrawerFooter` (`L600`) |
| Home screen content lambda | `smali_classes5/Y1/I.smali:230` (`HomeScreen.kt:93`) | Reads `State<Number>`, `State<LJ1/X0>`, `State<JioTvPlusConfig>`, and `LJ1/U5`; delegates at `L515` to **`composables/o4.d`** (`MainContent.kt:121`) |
| Main content & bottom nav | `smali_classes5/com/jio/jioplay/jiotvplustwo/composables/o4.smali` (8,120 lines) | `o4.d` (`MainContent.kt:121`): `L3134–L3189` computes `v15 = !isAndroidTv && config.data.getShowLayerCorousel()` (layer carousel only). `p8` (`MutableState<Boolean>` `v6`) and setter `p9` (`LZ1/j(25, v6)`) come from `Y1/I.smali:515` (`R1/e.smali:272` is recomposition wrapper); `p9` flows to `LX1/h` (`L4289`), `composables/Y3` (`MainContent.kt:367`, `L4323, L4380`), and `LR1/e` (`L4915`). `o4.a` (`BottomNavigationBar`) delegates items to `composables/a8` (`876` lines, **standard Material 3 `NavigationBarKt.NavigationBarItem` library defaults**). |
| `LocalConfiguration` usage | `smali_classes5/com/jio/jioplay/jiotvplustwo/composables/kb.smali:4214` | Only match in `com/jio/jioplay/`, `J1/`, `X1/`, `Y1/`: reads `Configuration.screenHeightDp * 0.95f` (height sizing only, not phone width). |
| Secondary Compose caller | `smali_classes5/a2/v.smali` | Also constructs `LJ1/Z7` (`line 1608`) |
| Embedded preview player UI | `composables.N1` (`EmbeddedVideoPlayer.android.kt:206`) | Touch/layout sizing only; leave playback logic untouched |

---

## 5. Screen-Size & Orientation Resource Variants

Found in decoded `res/`:
- `res/layout-sw600dp/`: `design_layout_snackbar.xml`, `mtrl_layout_snackbar.xml`
- `res/values-sw600dp/`: `dimens.xml`, `integers.xml`, `styles.xml`
- `res/layout-land/`, `res/values-land/`, `res/values-h360dp-land/`, `res/values-h480dp-land/`, `res/values-w320dp-land/`, `res/values-w600dp-land/`

No custom JioTV+ phone-specific XML layout tree exists outside Material/AppCompat `sw600dp` qualifiers; the app UI is rendered in Compose.

---

## 6. Player-Screen UI Elements (Present in Audited Build)

These unobfuscated classes already exist in `smali_classes5/A2/` (part of the audited build's repackaging indicators):
- `A2/GestureController.smali` — touch gesture overlay (`AudioManager`, HUD `LinearLayout`/`TextView`, brightness/volume tracking)
- `A2/GestureHudHide.smali` — auto-hide `Runnable` for the gesture HUD `View`
- `A2/ResizeReset.smali` — resets `PlayerView` resize mode
- `A2/QualityBoost.smali` — hooks `J1.X6.a()` (`boostMeter` sets `15,000,000` bps initial estimate; `boostPlayer` sets `Integer.MAX_VALUE` size/bitrate caps)

**Note:** Touch/overlay adjustments should stay strictly in UI layers (`GestureController` / player overlay composables) without modifying `p125y2.C2927k`, `C0401p2.y`, or Widevine callbacks (`p125y2.{r,q,t,C2922f}`).

---

## 7. Minimal UI-Only Patch Plan

### Safe to Modify (UI / Layout / Touch Only — Hypothesis pending runtime test)
1. **`smali_classes5/J1/L9.smali` (`v77` branch) / `J1/Z7.smali` / `Y1/I.smali`** — Phone-friendly spacing, touch targets, scroll direction, and compact navigation when `v77 == false` (keeping existing D-pad/TV navigation intact when `v77 == true`).
2. **`smali_classes5/A2/GestureController.smali` & `GestureHudHide.smali`** — Refine touch gestures and HUD sizing only if retained after provenance review.
3. **`AndroidManifest.xml`** — Keep all existing `required="false"` `<uses-feature>` entries and `configChanges` intact (do **not** weaken unrelated security flags).
4. **`MainActivity.smali:2192`** — Confirmed **no change needed** for devices classified as `ANDROID_PHONE` / `ANDROID_TABLET` (already passes `-1` = `SCREEN_ORIENTATION_UNSPECIFIED`).

See [`docs/original-apk-ui-patch-spec.md`](original-apk-ui-patch-spec.md) for the exact Stage 3 UI-only patch specification, protected-class invariants, rebuild/signing requirements, and rollback strategy.

### MUST Remain Untouched
- `JioTvPlusApplication.smali` & `appcheck.AppCheckInitializer` (Play Integrity)
- `J1/C0401p2.smali`, `J1/C0412q2.smali`, `AbstractC0422r2.smali` (Ktor auth, OTP, token refresh, catalogue, EPG, search, favourites, entitlement, parental control)
- `n2.d` domain allowlist & `p028e2.c` SPKI certificate pinning
- `p115w2.b` session/token storage semantics
- `p061l0/p.j` & `AppBuildConfig.platformHeader` (do **not** spoof backend device classification)
- `p125y2.C2927k`, `p125y2.{r,q,t,C2922f,n}` (Media3 source selection, Widevine DRM, `SimpleCache`)
- `J1/U5.smali` core state/playback dispatch (`D0` → `p2.y`) and remote-key handlers (`S2`, `O2`, `J3`, `M3`)
