# Real-Phone Baseline Root-Cause Analysis — JioTV+ 6.0.10

> **Status:** Read-only Smali root-cause investigation. **No** APK, DEX, Smali, manifest, or resource edits made.
> **Binary inspected (outside Git):** `/sdcard/Download/Telegram/base.apk` (`com.jio.media.jiotvplus` `6.0.10` / `6010`, SHA-256 `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384`).
> **Major positive baseline result:** **Home screen content plays successfully on the user's Android phone**, confirming the original streaming/auth/Media3/DRM runtime works without rewriting it.

---

## 1. Bottom Navigation Tabs Do Not Respond to Taps

- **Exact click path (CONFIRMED static):**
  - `composables/a8.smali:624` (`BottomNavigationBar.<anonymous>`, `MainContent.kt:722`) renders Material 3 `NavigationBarKt.NavigationBarItem(...)` with `onClick` wired to **`LJ1/i0` (`case 3` / `:pswitch_1`, `L353–L438`)**.
  - Decoded behavior of `LJ1/i0` (`L353–L438`):
    ```kotlin
    onTabClick = { index: Int ->
        if (index == 3) {
            setOverlayVisible(!isOverlayVisible) // calls o4.d param p9 (LZ1/j(25, v6))
        } else {
            if (isOverlayVisible) setOverlayVisible(false)
            onSelectTab(index)                   // calls o4.d param p6 (LJ1/i0->d)
        }
    }
    ```
  - Note: `X1/h.smali:496–628` **hides `BottomNavigationBar`** whenever `v6` (`p8`) is `true`.
- **Root-cause classification:**
  - **Proven:** Click dispatch is cleanly wired through standard Material 3 `NavigationBarItem` → `LJ1/i0(case 3)` → `p9` (`index == 3`) or `p6` (`index != 3`).
  - **Unresolved hypotheses (require targeted trace/runtime check):**
    1. An overlapping/full-screen composable or touch-intercepting layer above `BottomNavigationBar` (e.g., Digital TV loading layer / `Box` with `zIndex`) may be swallowing touch events.
    2. `o4.d` param `p6` (`onSelectTab`) may be blocked or ignored while Digital TV is loading.
- **Minimal proposed fix (after confirming which hypothesis hits):** Ensure the loading/overlay layer does not intercept bottom-bar pointer input and ensure `p6` routes tabs `0–2` independently of Digital TV load state. *Risk:* low if scoped to pointer/overlay Z-order only.

---

## 2. App Opens on Digital TV Screen (Stays Loading)

- **Exact static evidence found:**
  - `J1/B7.smali:91`: `DigitalTvFavouriteFeedbackOverlay (DigitalTvScreen.kt:109)`
  - `J1/N4.smali:797`: `"DigitalTvRail"`
  - `J1/i.smali:367`: `"digitaltv"`
  - `J1/Z2.smali:373`: `"DigitalTv"`
- **Root-cause classification:** **Hypothesis / unresolved.** The audited APK is the `composeApp_ATV_PRODRelease` flavor (`AppBuildConfig.platformHeader = "smartandroidtv"`). Opening directly on Digital TV and staying stuck loading likely reflects either a TV-default initial tab index / Remote Config ordering (`JioTvPlusConfig`) or unavailable Digital TV backend data on phone — **not** proven to be a UI-only bug yet.
- **Do NOT touch:** Do not spoof `platformHeader`, `J1/a.smali`, or backend API requests.
- **Minimal proposed fix (only if confirmed UI-default):** Change only the default initial selected tab index to Home (`0`) without changing any Digital TV API call. *Risk:* low; verify TV launch behavior stays intact.

---

## 3. Home Screen Content Plays Successfully

- **Confirmed runtime observation:** Playback succeeds on Home screen content using the original APK's Ktor + Media3 + DRM pipeline.
- **Implication:** **Keep the original streaming/auth/Media3/Widevine implementation completely untouched.**

---

## 4. Featured Suggestions Carousel Does Not Auto-Advance

- **Exact static evidence (`composables/o4.smali`):**
  - Multiple `EffectsKt.LaunchedEffect` sites exist in `o4.d` (`L2162, L2265, L2368, L2471, L2574, L2677, L2780, L2883, L3331`).
  - `o4.d:3134–3189` computes `v15 = !isAndroidTv && (config?.data?.getShowLayerCorousel() == true)` (gates layer-carousel animation alpha at `L3447, L3541`).
- **Root-cause classification:** **Unresolved.** Exact auto-advance timer coroutine / `animateScrollToPage` trigger and whether Remote Config disables auto-scroll on the current response were not yet traced.
- **Minimal proposed fix:** Defer until the exact coroutine/Remote Config flag is verified; do not add a blind timer patch.

---

## 5. Video Quality Problems and Lag — `A2.QualityBoost` Inspection

- **Exact Smali call sites (CONFIRMED injected code — not original R8 app):**
  - **`J1/X6.smali:1146`:** `invoke-static {v10}, LA2/QualityBoost;->boostMeter(DefaultBandwidthMeter$Builder)`
    - Forces `setInitialBitrateEstimate(0xe4e1c0)` = **`15,000,000` bps (15 Mbps)** regardless of actual network speed.
  - **`J1/X6.smali:1194`:** `invoke-static {v10}, LA2/QualityBoost;->boostPlayer(ExoPlayer)`
    - Forces `setMaxVideoSize(Integer.MAX_VALUE, Integer.MAX_VALUE)` and `setMaxVideoBitrate(Integer.MAX_VALUE)`.
- **Interaction with Media3 adaptive streaming:**
  - On stream startup, `DefaultBandwidthMeter` reports a fabricated **15 Mbps** initial throughput with **zero resolution/bitrate cap**.
  - ExoPlayer's `AdaptiveTrackSelection` therefore jumps straight to the highest-bitrate rendition, which causes **initial buffering, lag, rebuffering, and possible decoder strain** on slower mobile networks or mid-range phone decoders until real throughput samples pull it down.
- **Proven vs unproven:**
  - **Proven (static):** `A2.QualityBoost` is an injected modification forcing a fake 15 Mbps initial estimate and uncapped video size/bitrate.
  - **Unproven (runtime A/B needed):** Whether *all* reported lag/quality issues come exclusively from `A2.QualityBoost` vs actual CDN/network throughput or device codec limits.
- **Minimal proposed fix (if authorized after review):** Remove the two injected `LA2/QualityBoost` calls at `J1/X6.smali:1146` and `J1/X6.smali:1194` to restore **original unmodified Media3 adaptive bitrate behavior**. *Risk:* very low — restores original vendor behavior without touching DRM, authorization, or playback URLs.
