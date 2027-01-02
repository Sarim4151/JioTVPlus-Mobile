# Original APK Phone Baseline Test Guide — JioTV+ 6.0.10

> **Purpose:** Establish real, reproducible phone-UX evidence on the **unmodified** baseline APK before authorizing any UI-only Smali patch.
> **Patch gate:** Per [`docs/original-apk-ui-patch-spec.md`](original-apk-ui-patch-spec.md), current status is **NO-GO for speculative Smali edits**. Only a reproducible phone-UX defect observed below may authorize a narrowly scoped UI-only patch.
> **Latest phone findings:** See [`docs/phone-baseline-root-cause-analysis.md`](phone-baseline-root-cause-analysis.md) for the root-cause trace of the 5 reported baseline observations.

---

## 1. Baseline APK Identity (Verified Locally, Outside Git)

| Attribute | Verified Value |
| --- | --- |
| Local path | `/sdcard/Download/Telegram/base.apk` *(never commit to Git)* |
| Package | `com.jio.media.jiotvplus` |
| Version / versionCode | `6.0.10` / `6010` |
| File size | `31,825,781` bytes |
| SHA-256 | `01f4e6c06b60a5226836c39ff1a757786061292370be20cd78e6817820c22384` |
| Signing note | AOSP debug/test-key signature (`META-INF/CERT.RSA`, `SHA1withRSA`) — already modified/repackaged build |
| `leanback` feature | `android:required="false"` (all 15 `<uses-feature>` entries optional) |

Verify before testing:
```sh
sha256sum /sdcard/Download/Telegram/base.apk
```

---

## 2. On-Device Test Sequence

### A. Checks You Can Perform Directly (Device / UI Only)

| # | Area | Action | Expected Behavior |
| :-: | :--- | :--- | :--- |
| 1 | **Install & Launch** | Install `base.apk` on your Android phone (uninstall any differently signed copy first) and launch | Installs without TV-hardware error; opens without immediate crash |
| 2 | **Portrait / Landscape** | Rotate phone between portrait and landscape on Home and player screens | Home follows `UNSPECIFIED` (`-1`) orientation; no forced landscape lock on phones |
| 3 | **Drawer Usability** | Open and close the navigation drawer (`DrawerContent` / `B1.a`) by swipe and button tap | Fits comfortably inside phone height/width; items readable and tappable |
| 4 | **Bottom Navigation** | Inspect and tap tabs in `BottomNavigationBar` (`o4.a` / `a8`) | Visible when expected; icons/labels legible, touch targets clean, no overlap with system gesture bar |
| 5 | **Home & Scrolling** | Scroll vertically and horizontally through rails and category screens | Smooth touch scrolling; cards, text, and headers not clipped or oversized |
| 6 | **UI Defect Sweep** | Check cutouts/notches, status bar, nav bar, keyboard overlap, font scaling | No clipped controls, hidden buttons, unreachable actions, or dead touch areas |

### B. Checks Requiring Legitimate Backend, Account, or DRM Authorization

*(Failures here indicate backend/entitlement/DRM policy — **never** treat them as UI patch triggers or attempt to bypass them.)*

| # | Area | Action | Boundary / Caution |
| :-: | :--- | :--- | :--- |
| 7 | **Login & OTP** | Sign in using your own authorized account and OTP | Subject to backend acceptance, App Check, and Play Integrity |
| 8 | **Session Persistence** | Force-close and reopen app | Confirms token refresh / `jiotv_plus_prefs` behavior at runtime |
| 9 | **Catalogue & EPG** | Browse Live TV channels, categories, EPG guide, and search | Depends on live `/config/v1`, catalogue, and EPG backend responses |
| 10 | **Playback & Controls** | Select an authorized channel; test play/pause, orientation, audio/subtitle tracks, and any gesture overlay (`A2.GestureController`) | Widevine L1/L3, `algo` policy, entitlements, and `checkdevicestatus` govern playback |

### C. Targeted Follow-Up Checks (From Root-Cause Analysis)

| # | Target Defect | Specific On-Device Check | What It Proves |
| :-: | :--- | :--- | :--- |
| 11 | **Bottom-nav dead taps** | Tap each tab (0, 1, 2, 3) **after** opening the drawer or dismissing any visible overlay (`U5.a4` / `LW1/X;->e`); note whether the ripple animation plays | Ripple plays = click reaches `NavigationBarItem` (state/rendering issue); no ripple = layer above bar intercepts touch |
| 12 | **Digital TV initial tab** | Note the exact order of bottom-nav icons from left to right and any `DigitalTv` error text/spinner duration | Distinguishes `/config/v1` `getSliderDynamic()` ordering from a stuck Digital TV API request |
| 13 | **Carousel auto-advance** | Leave Home idle for >10 s with no touch and note whether the hero pager advances after tapping inside or scrolling slightly | Distinguishes a permanently set gate (`composables/z.smali` `d/e/f/g`) from initial focus/drag pause |
| 14 | **Low picture quality** | In the main fullscreen player, open the quality picker and record **all** offered resolutions (Auto, 480p, 720p, 1080p) and whether playback switches resolution or caps at 720p after a brief error/spinner | Separates server/DRM-offered variants & `J1/M6` 720p error-recovery cap from `A2.QualityBoost` ABR behavior |

---

## 3. Compact Defect / Results Template

Record **only reproducible defects** observed on the unmodified baseline APK:

| Test # | Screen | Action | Expected | Observed | Evidence (Screenshot / Error Text) | Category (`UI` / `Auth` / `Backend` / `DRM`) |
| :-: | :--- | :--- | :--- | :--- | :--- | :--- |
|  |  |  |  |  |  |  |
|  |  |  |  |  |  |  |
|  |  |  |  |  |  |  |

*Phone metadata:* Model · Android version · Screen resolution / `smallestScreenWidthDp` · Display/font scale · Network type (Wi-Fi / Mobile).

---

## 4. Strict Change-Control Rule

- **Only a reproducible `UI` defect** (clipping, sizing, hidden control, orientation lock, or touch-usability failure) can authorize a narrowly scoped, UI-only Smali patch.
- **Never** modify authentication, OTP, session storage, backend APIs, device identity (`J1/a.smali`, `p061l0/p.j`, `AppBuildConfig.platformHeader`), App Check, Play Integrity, entitlements, Media3, certificate pinning, or Widevine DRM.
