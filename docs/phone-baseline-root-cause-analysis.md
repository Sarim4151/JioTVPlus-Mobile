# Real-Phone Baseline Root-Cause Analysis — JioTV+ 6.0.10

> **Status:** Read-only Smali root-cause investigation completed for the 4 reported phone baseline defects. **No** APK, DEX, Smali, manifest, or resource edits have been made or rebuilt.
> **Binary inspected (outside Git):** `/sdcard/Download/Telegram/base.apk` (`com.jio.media.jiotvplus` `6.0.10` / `6010`, SHA-256 `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384`).
> **Major positive baseline result:** **Home screen content plays successfully on the user's Android phone**, confirming the original authentication, Ktor backend, Media3, and Widevine DRM runtime must be preserved untouched.

---

## Summary Decision Table

| # | Reported Issue | Static Status | Patch Decision |
| :-: | :--- | :--- | :--- |
| 1 | Bottom navigation tabs do not respond | Click chain fully traced (`NavigationBarItem` → `LJ1/i0` → `LJ1/q(:pswitch_7)` → `LJ1/d5` → `U5.r2`); **unblocked in ViewModel**. Root cause of dead taps **unresolved statically** (likely runtime overlay / touch interception or `v6` toggle). | **NO-GO** until runtime logcat/hit-test confirms which layer intercepts taps. |
| 2 | App opens on Digital TV and stays loading | `U5.r2` starts at `0` (`U5.smali:921,3307–3323`); tabs come from `config.data.getSliderDynamic()` filtered by `visibility.android == true` (`o4.smali:5199–5310`). Actual `/config/v1` tab order & Digital TV API response are **runtime-only**. | **NO-GO** — do not spoof `platformHeader`, `J1/a.smali`, or backend requests. |
| 3 | Featured carousel does not auto-advance | **Exact auto-advance coroutine found:** `composables/z.smali:222–420` (launched from `composables/F.smali:2869–2900`), looping `delay(5000L)` → `animateScrollToPage(currentPage + 1)` **only if** `stateD.value && !stateE.value && !stateF.value && !stateG.value`. Manual D-pad handlers are in `composables/Sc.smali` (`Qc`/`Rc`). Which gate blocks on phone is **unresolved statically**. | **NO-GO** — do not add a blind timer patch; inspect runtime values of the 4 `MutableState<Boolean>` gates first. |
| 4 | Low video quality / lag (primarily picture resolution) | Injected **`A2.QualityBoost`** calls proven at `J1/X6.smali:1146` (`15 Mbps` initial estimate) and `1194` (`MAX_VALUE` size/bitrate). Also found **`J1/M6.smali:1085–1111`** capping player to **`1280×720`** on any `PlaybackException` recovery, **`J1/z.smali:1580–1700`** (user quality selector), and **`composables/N1.smali:1853–1874`** (`854×480`, `1.5 Mbps`, `forceLowestBitrate(true)` for **embedded preview player only**, cleared in `composables/J1.smali:539`). Actual CDN variants & selected track resolution are **runtime-only**. | **NO-GO** for speculative player changes until runtime track/error telemetry proves cause; reverting injected `A2.QualityBoost` is a low-risk candidate only after A/B validation. |

---

## 1. Bottom Navigation Tabs Do Not Respond to Taps

### Complete Static Path (CONFIRMED)
1. **Material 3 item:** `composables/a8.smali:624` (`BottomNavigationBar.<anonymous>`, `MainContent.kt:722`) renders `NavigationBarKt.NavigationBarItem(...)` with `onClick` wired to **`LJ1/i0` (`case 3` / `:pswitch_1`, `L353–L438`)**:
   ```kotlin
   onTabClick = { index: Int ->
       if (index == 3) {
           setOverlayVisible(!isOverlayVisible) // o4.d param p9 (LZ1/j(25, v6))
       } else {
           if (isOverlayVisible) setOverlayVisible(false)
           onSelectTab(index)                   // o4.d param p6
       }
   }
   ```
2. **Real `onSelectTab` (`o4.d` `p6`):** `Y1/I.smali:350–365` (`HomeScreen.kt:93`) passes **`new LJ1/q(U5, 0x13)`**.
3. **Coroutine dispatch:** `LJ1/q.smali:628–665` (`:pswitch_7`, mapped from `0x13` in `:pswitch_data_0` at `L1964`) launches **`LJ1/d5(U5, index)`** on `viewModelScope` (`Landroidx/lifecycle/O;->g(U5)`).
4. **State mutation:** `LJ1/d5.smali:114–140` unconditionally sets **`U5.r2: MutableStateFlow<Int>`** to `Integer.valueOf(index)` via `compareAndSet/setValue`. **There is zero loading-state guard blocking tab selection.**
5. **Layout hierarchy (`o4.d`):**
   - `o4.smali:4220–4455` calls `ScaffoldKt.Scaffold-TvnljyQ(...)` with `topBar = X3`, `bottomBar = X1/h` (renders `o4.a` when `p8 == false`; `X1/h.smali:496–628`), and `content = Y3` (`MainContent.kt:367`, wrapping `Lm0/y;->a` at `Y3.smali:485`).
   - Immediately **after** `Scaffold` (`o4.smali:4459–4490`), `o4.d` collects **`U5.a4`** (`v26`) and conditionally renders **`LW1/X;->e(U5, ...)`** as an overlay on top of the `Scaffold` whenever `U5.a4` is `true`.

### Proven vs Unresolved
- **Proven (static):** The tap callback chain (`NavigationBarItem` → `LJ1/i0` → `LJ1/q` → `LJ1/d5` → `U5.r2`) is complete and has **no** Digital TV loading guard.
- **Unresolved (requires runtime check):**
  1. Whether `LW1/X;->e(...)` (gated by `U5.a4`) or another sibling overlay is visually transparent or swallowing touch events above the bottom bar.
  2. Whether `p8` (`v6`, `MutableState<Boolean>`) hides or interferes with `BottomNavigationBar` on phone (`X1/h.smali:496–628`).
  3. Whether `Y3`/`a4` actually recomposes to a new tab screen when `U5.r2` changes (e.g., if the Digital TV screen itself stays mounted or `U5.r2` matches only 1 item).

### Decision & Regression Risk
- **NO-GO for Smali edits yet.** Confirm at runtime which of the 3 causes above occurs before touching `o4.smali`, `X1/h.smali`, or `LJ1/i0.smali`.

---

## 2. App Opens on Digital TV Screen (Stays Loading)

### Static Evidence (CONFIRMED)
- `J1/U5.smali:921,3307–3323`: `U5.r2` (`selectedTabIndex`) is initialized to **`0`** (`Integer.valueOf(v5)` where `v5 = 0`).
- `composables/o4.smali:5199–5310`: Builds the dynamic tab list from **`JioTvPlusConfig.Data.getSliderDynamic()`**, keeping items where `visibility.android == true`.
- Digital TV identifiers found statically:
  - `J1/B7.smali:91` — `DigitalTvFavouriteFeedbackOverlay (DigitalTvScreen.kt:109)`
  - `J1/N4.smali:797` — `"DigitalTvRail"`
  - `J1/i.smali:367` — `"digitaltv"` (`equalsIgnoreCase`)
  - `J1/Z2.smali:373` — `"DigitalTv"` (`Log.e` error tag)

### Proven vs Unresolved
- **Proven (static):** The client initializes `selectedTabIndex` to `0`, and renders tabs in the order provided by `/config/v1` (`getSliderDynamic()` filtered by `visibility.android`).
- **Unresolved (runtime-only):**
  - Whether `/config/v1` returns `DigitalTv` at index `0` for this `ATV_PROD` build (`platformHeader = "smartandroidtv"`), OR whether the Digital TV rail/API returns empty/error data for non-STB/phone sessions.
- **Strict preservation:** Do **not** spoof `platformHeader`, `J1/a.smali`, or backend API requests.
- **Decision:** **NO-GO** for blind index edits until the actual runtime tab list ordering and `DigitalTv` log tag output are confirmed.

---

## 3. Home Screen Content Plays Successfully

- **Confirmed runtime observation:** Playback succeeds on Home screen content using the original APK's Ktor + Media3 + Widevine pipeline.
- **Implication:** Preserve authentication, OTP, session handling, Ktor clients, playback authorization, Media3 player setup, and Widevine DRM completely untouched.

---

## 4. Featured Suggestions Carousel Does Not Auto-Advance

### Exact Static Evidence (CONFIRMED)
- **Auto-advance coroutine:** **`composables/z.smali:222–420`**, launched via `EffectsKt.LaunchedEffect(keys[6], z, ...)` in **`composables/F.smali:2775–2905`** (keyed on 6 values including `PagerState`, flags, and an integer state):
  ```kotlin
  // composables/z.smali:222–420
  if (stateD.value && !stateE.value && !stateF.value && !stateG.value) {
      while (true) {
          delay(5000L) // 0x1388 ms
          pagerState.animateScrollToPage(
              page = pagerState.currentPage + 1,
              animationSpec = tweenSpec
          )
      }
  }
  // else: returns immediately without looping
  ```
- **Manual D-pad handlers (separate from auto-advance):** `composables/Sc.smali:108,146` launches `composables/Qc` (`currentPage - 1`) and `composables/Rc` (`currentPage + 1`) only on `KEYCODE_DPAD_LEFT` / `KEYCODE_DPAD_RIGHT`.
- **Layer carousel gate (separate):** `composables/o4.smali:3134–3189` computes `v15 = !isAndroidTv && config.data.getShowLayerCorousel()`, which only gates `topAppBarAlpha` animation (`L3447, L3541`).
- **Page-index sync:** `composables/Mc.smali` copies `pagerState.currentPage` into a `MutableState<Int>`.

### Proven vs Unresolved
- **Proven (static):** Auto-advance **does** exist in the APK (`composables/z.smali`, 5-second interval), and it exits immediately without starting the loop whenever `stateD == false` **or** any of `stateE`, `stateF`, `stateG` is `true` (e.g., focus/drag/pause/lifecycle states).
- **Unresolved (runtime / further trace):** Exact semantic names of the 4 `MutableState<Boolean>` gates (`d`, `e`, `f`, `g`) inside `composables/F.smali` and which specific gate is holding the loop off on a touch phone.
- **Decision:** **NO-GO** for adding a speculative timer; trace/verify the 4 gate values first.

---

## 5. Low Video Quality & Lag — Full Track-Selection Trace

### A. Injected `A2.QualityBoost` (CONFIRMED non-original code)
- **`J1/X6.smali:1146`:** `invoke-static {v10}, LA2/QualityBoost;->boostMeter(DefaultBandwidthMeter$Builder)`
  - Forces `setInitialBitrateEstimate(0xe4e1c0)` = **`15,000,000` bps (15 Mbps)**.
- **`J1/X6.smali:1194`:** `invoke-static {v10}, LA2/QualityBoost;->boostPlayer(ExoPlayer)`
  - Forces `setMaxVideoSize(Integer.MAX_VALUE, Integer.MAX_VALUE)` and `setMaxVideoBitrate(Integer.MAX_VALUE)`.
- No custom `TrackSelector` is constructed in `J1/X6.smali:1140–1200`; ExoPlayer uses its default `DefaultTrackSelector` + `AdaptiveTrackSelection`.

### B. Additional Original Track-Selection & Cap Sites Found (CONFIRMED)
1. **Error-recovery downgrade cap (`J1/M6.smali:1085–1111`):**
   - On `PlaybackException`, the player calls `setMaxVideoSize(1280, 720)` (`0x500 × 0x2d0`).
   - **Important interaction:** If `A2.QualityBoost`'s forced `15 Mbps` start + uncapped video size causes an initial decoder/playback error on a phone, `J1/M6` permanently caps that session to **720p max**.
2. **Main-player quality selector (`J1/z.smali:1580–1700`):**
   - Writes `LJ1/X6;->a.a` (`ExoPlayer`). When quality is `null` (`Auto`), sets `maxVideoSize(MAX_VALUE, MAX_VALUE)` and `maxVideoBitrate(MAX_VALUE)`. When a specific height is selected, calls `setMaxVideoSize(MAX_VALUE, h)` and `setMinVideoSize(v7, h)`.
3. **Embedded preview player ONLY (`composables/N1.smali:1828–1890`):**
   - `DefaultTrackSelector` capped to **`854×480`** (`0x356 × 0x1e0`), **`1,500,000` bps** (`0x16e360`), and `setForceLowestBitrate(true)`.
   - `composables/J1.smali:539` clears `setForceLowestBitrate(false)` inside `onRenderedFirstFrame()`.
   - *Note:* This applies **only** to `EmbeddedVideoPlayer.android.kt`, **not** the main fullscreen player (`J1/X6.smali`).

### C. Proven vs Runtime-Only Evidence
- **Proven (static):**
  - `A2.QualityBoost` injects a fake `15 Mbps` initial bitrate estimate and uncapped video limits into the main player (`J1/X6.smali:1146,1194`).
  - `J1/M6.smali:1085–1111` drops `maxVideoSize` to `1280×720` after any `PlaybackException`.
  - Only the embedded preview player (`N1.smali`) caps to `480p` / `1.5 Mbps` / `forceLowestBitrate`.
- **Cannot be proven statically (runtime-only):**
  - Which HLS/DASH video variants and bitrates the CDN actually serves for the phone's session/DRM level (Widevine L1 vs L3 often gates HD/1080p server-side).
  - The actual selected video track resolution, bitrate, dropped frames, or whether `J1/M6` fired a `PlaybackException`.
- **Decision:** **NO-GO** for forcing 1080p or modifying ABR blindly. Before any patch, collect runtime evidence (visible quality menu options + Widevine level + whether a playback error occurred). If an A/B build is ever authorized later, removing the two injected `LA2/QualityBoost` calls restores unmodified vendor Media3 ABR behavior with very low risk.
