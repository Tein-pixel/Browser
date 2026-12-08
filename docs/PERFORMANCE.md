# Trow size and memory plan

**Status: research / prototype criteria. No Trow APK has been built or benchmarked yet.**

Trow must remain a real Chromium browser with Chrome-extension support. Replacing Chromium with an Android WebView wrapper is not an acceptable size optimization because WebView does not provide the browser extension host, extension service-worker lifecycle, or Chrome Web Store installation flow required by the project.

## Current size references

The figures below are published ARM64 downloads checked on 8 December 2026. They are APK download sizes, not installed storage measurements and not RAM benchmarks.

| Candidate | ARM64 download | Engine / extension support | Decision |
|---|---:|---|---|
| Titanium 158.0.8127.107 | 338,255,408 bytes (338.3 MB) | Chromium + Vanadium; Chrome Web Store and local CRX/ZIP extensions | Current Trow foundation; bigger reference package |
| Aerium 159.0.8154.35 build 479 | 185,717,889 bytes (185.7 MB) | Chromium; Chrome Web Store / CRX extensions | Smaller public ARM64 reference; about 45% smaller than Titanium, but not directly comparable to a Trow build |

Sources:
- [Titanium v158.0.8127.107 release](https://github.com/jqssun/android-titanium-browser/releases/tag/v158.0.8127.107)
- [Aerium v159.0.8154.35 build 479 release](https://github.com/aerium-browser/aerium-browser-core/releases/tag/v159.0.8154.35-479)
- [Aerium core source and build configuration](https://github.com/aerium-browser/aerium-browser-core)
The Aerium figure is a published app release, not a measurement of a Trow fork. Its latest tagged APK is build 479 from 2 December 2026; the public core's current `main` pin has since moved to Chromium `160.0.8195.15`. Treat the binary size and current source pin as separate references. A Trow fork may have a different size and UI, so it must be built before comparing it fairly. Chromium 158 packages Android UI locales through `platform_pak_locales`; see [locales.gni](https://github.com/chromium/chromium/blob/158.0.8127.107/build/config/locales.gni) and [Android resource packaging](https://github.com/chromium/chromium/blob/158.0.8127.107/chrome/android/BUILD.gn).

## Proposed size target

- **Direct ARM64 APK target:** 180–200 MB or less, as an engineering goal rather than a promise.
- **Distribution:** publish an Android App Bundle (AAB) for a future Play distribution path so compatible devices can receive device-specific splits. Keep a universal ARM64 APK for direct installation and testing.
- **Architecture:** build ARM64 only for the current device target. The build pipeline skips the 32-bit compile entirely. This reduces build time and release artifacts; it does not by itself shrink the ARM64 APK.
- **Packaging:** retain stripped official release builds and avoid shipping debug symbols, maps, test data, or source archives inside the install package. The optimized GN profile sets `symbol_level`, `blink_symbol_level`, and `v8_symbol_level` to `0`; native crash stacks will have less symbol detail unless separate symbol files are retained for diagnostics.
- **UI locales:** the size-optimized profile packages only Indonesian (`id`) and US English (`en-US`) browser UI resources in both APK and AAB builds. Other Android UI languages fall back to English; this does not limit the language of websites or downloaded content. Verify the fallback on device.
- **Feature budget:** do not bundle news feeds, AI services, telemetry, sync workers, or extra download services by default. Optional extensions remain user-installed.
- **Debug data:** keep symbol level zero for the production package but preserve a separate, access-controlled symbol archive for crash triage; do not put native symbols into the downloadable APK.
- **Architecture trade-off:** ARM64-only excludes 32-bit ARM devices. This is intentional for the current 64-bit target, not universal ABI support.

## Engine candidate

Evaluate the public [Aerium Chromium core](https://github.com/aerium-browser/aerium-browser-core) in a separate prototype before changing the production engine lock.

Reasons:
- It is a public Chromium-based implementation with Android extension patches.
- Its ARM64 release APK is materially smaller than the current Titanium reference.
- Its build configuration already uses an official non-debug build, no component build, and zero symbol levels for Chromium, Blink, and V8.
- Its build script supports a core-only path when the separate UI layer is not supplied. That path still requires a build and device validation; the published 185.7 MB APK must not be treated as the size of a Trow core-only build.

Constraints:
- The published v159 build uses Chromium 159.0.8154.35. Chrome 159.0.8154.58 was announced for Android as an early-Stable rollout to a small percentage of users on 2 December 2026; Chrome 158.0.8127.107 was the Android Stable release announced on 1 December. Do not treat those channels as interchangeable.
- Aerium's public core is GPL-3.0-only; Trow's current source is GPL-2.0-only. Treat this as a **migration blocker**, not a routine dependency update. Do not copy, cherry-pick, or combine Aerium core code into Trow unless the licensing basis is resolved first.
- Aerium's name, logo, and application ID are not licensed for a Trow fork. Trow must retain its own `com.browser.trow` identity and original artwork.
- Do not depend on Aerium's separate UI. Its public engine repository is useful as a size/build reference only; it is not proof that a Trow-derived UI is available or that extension behavior will be identical.

## Memory and responsiveness rules

APK size and runtime RAM usage are separate measurements. Do not claim that a smaller APK automatically uses less RAM.

The production profile must:
1. Avoid adding always-running services, news feeds, AI features, analytics, or sync work to the browser process.
2. Preserve Chromium's own tab and renderer lifecycle. Any sleeping/discarded-tab feature must use engine-supported lifecycle APIs, must never discard the active tab, and must be tested with extension service workers, session restore, media playback, and downloads.
3. Keep extensions optional and clearly communicate that active extensions can add memory and background work.
4. Keep Chromium sandboxing, site isolation, HTTPS handling, and security updates enabled. Do not disable security controls to improve benchmarks.
5. Release only reconstructible UI/cache resources when the app is hidden or backgrounded. Do not add custom low-memory callbacks until the Chromium lifecycle and Android API behavior are understood.
6. Use a small number of native views, a tinted transparent omnibox surface, and a 1dp outline. Avoid a full-screen translucent window, stacked frosted overlays, continuously animated blur, and permanent GPU effects.
7. Keep the existing native toolbar focus/theme transitions; do not add a new animation loop for decoration.

## Trow liquid-glass UI profile

The first glass pass is intentionally limited to the address/search field:
- Light fill: `#D9E9EFF7` (85% alpha).
- Dark fill: `#CC1C222B` (80% alpha).
- A 1dp outline uses Chromium's existing `colorOutlineVariant` theme token.
- Existing Chromium pill corner geometry and native focus/colour transitions are retained.

This is a **tinted translucent surface**, not backdrop blur. Android's `RenderEffect` is API 31+; the Trow glass pass does not require it and therefore does not add an Android 12-only effect path. Keep the underlying toolbar surface opaque. Do not add blur masks, large translucent panels, or extra composited layers to imitate glass. The visual treatment should remain readable in light/dark mode and should fall back to the same simple tint on older Android versions.

Transparency is not free: translucent layers create additional blending/overdraw. The glass effect is therefore confined to one small control, rather than the whole browser window. No size or frame-rate gain is claimed until measured on a real phone.

## Required benchmark before calling Trow lightweight

Record results on a real ARM64 Android device and compare Trow with the same-version upstream browser under the same conditions.

| Scenario | Measurements |
|---|---|
| Cold start and warm start | Time to usable page; peak and settled process PSS |
| One, five, and ten tabs | Total browser PSS; renderer count; tab-switch latency |
| Zero, one, and three extensions | Incremental PSS; background processes; extension popup latency |
| Five minutes idle with background tabs | PSS after idle; active CPU; battery impact |
| Long-page scrolling and video playback | Frame drops, CPU use, temperature, playback compatibility |
| Install and update | APK download bytes; installed bytes; update-over-install behavior |

A performance claim is accepted only after these measurements are recorded. Release builds must also pass navigation, download, private-tab, permission, Chrome Web Store, Manifest V3, and security smoke tests.
