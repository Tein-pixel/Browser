# Trow size and memory plan

**Status: research / prototype criteria. No Trow APK has been built or benchmarked yet.**

Trow must remain a real Chromium browser with Chrome-extension support. Replacing Chromium with an Android WebView wrapper is not an acceptable size optimization because WebView does not provide the browser extension host, extension service-worker lifecycle, or Chrome Web Store installation flow required by the project.

## Current size references

The figures below are published ARM64 downloads checked on 8 December 2026. They are APK download sizes, not installed storage measurements and not RAM benchmarks.

| Candidate | ARM64 download | Engine / extension support | Decision |
|---|---:|---|---|
| Titanium 158.0.8127.107 | 338,255,408 bytes (338.3 MB) | Chromium + Vanadium; Chrome Web Store and local CRX/ZIP extensions | Existing Trow base; relatively large |
| Aerium 159.0.8154.35 build 479 | 185,717,889 bytes (185.7 MB) | Chromium; Chrome Web Store / CRX extensions | Best open-source size reference found; about 45% smaller than Titanium |
| Lemur 2.7.6.041 | About 125–127 MB for a reported ARM64 split package | Chromium-based; Chrome and Edge extensions | Smaller download, but no usable public source/build pipeline was verified |

Sources:
- [Titanium v158.0.8127.107 release](https://github.com/jqssun/android-titanium-browser/releases/tag/v158.0.8127.107)
- [Aerium v159.0.8154.35 build 479 release](https://github.com/aerium-browser/aerium-browser-core/releases/tag/v159.0.8154.35-479)
- [Aerium core source and build configuration](https://github.com/aerium-browser/aerium-browser-core)
- [Lemur official site](https://lemurbrowser.com/)

The Aerium figure is a published app release, not a measurement of a Trow fork. A core-only Trow build may have a different size and UI; it must be built before comparing it fairly. Chromium 158 packages locale resources through `platform_pak_locales`; the source is pinned at [locales.gni](https://github.com/chromium/chromium/blob/158.0.8127.107/build/config/locales.gni) and consumed in [Android resource packaging](https://github.com/chromium/chromium/blob/158.0.8127.107/chrome/android/BUILD.gn).

## Proposed size target

- **Direct ARM64 APK target:** 180–200 MB or less, as an engineering goal rather than a promise.
- **Distribution:** publish an Android App Bundle (AAB) for a future Play distribution path so compatible devices can receive device-specific splits. Keep a universal ARM64 APK for direct installation and testing.
- **Architecture:** build ARM64 only for the current device target. The build pipeline skips the 32-bit compile entirely. This reduces build time and release artifacts; it does not by itself shrink the ARM64 APK.
- **Packaging:** retain stripped official release builds and avoid shipping debug symbols, maps, test data, or source archives inside the install package. The optimized GN profile sets `symbol_level`, `blink_symbol_level`, and `v8_symbol_level` to `0`; native crash stacks will have less symbol detail unless separate symbol files are retained for diagnostics.
- **UI locales:** the size-optimized profile packages only Indonesian (`id`) and US English (`en-US`) browser UI resources in both APK and AAB builds. Other Android UI languages fall back to English; this does not limit the language of websites or downloaded content. Verify the fallback on device.
- **Feature budget:** do not bundle news feeds, AI services, telemetry, sync workers, or extra download services by default. Optional extensions must remain user-installed.

## Engine candidate

Evaluate the public [Aerium Chromium core](https://github.com/aerium-browser/aerium-browser-core) in a separate prototype before changing the production engine lock.

Reasons:
- It is a public Chromium-based implementation with Android extension patches.
- Its ARM64 release APK is materially smaller than the current Titanium reference.
- Its build configuration already uses an official non-debug build, no component build, and zero symbol levels for Chromium, Blink, and V8.
- Its build script supports a core-only path when the separate UI layer is not supplied. That path still requires a build and device validation; the published 185.7 MB APK must not be treated as the size of a Trow core-only build.

Constraints:
- The published v159 build uses Chromium 159.0.8154.35. Android Stable was reported as 159.0.8154.58 on 8 December 2026, so this exact tag is a research baseline, not automatically a release-ready security pin.
- The Aerium core is GPL-3.0-only. A Trow engine migration must resolve the current GPL-2.0-only project license before combining or distributing the work. Keep Chromium notices and other upstream notices intact.
- Aerium's name, logo, and application ID are not licensed for a Trow fork. Trow must use its own com.browser.trow identity and original artwork.
- Do not depend on Aerium's private UI source. The prototype must document whether the public core-only build is usable and what browser UI features are missing.

## Memory and responsiveness rules

APK size and runtime RAM usage are separate measurements. Do not claim that a smaller APK automatically uses less RAM.

The prototype must:
1. Avoid adding always-running services, news feeds, AI features, analytics, or sync work to the browser process.
2. Load restored tabs only when opened where the engine supports it, and suspend/discard inactive tabs under Android memory pressure without discarding the active tab.
3. Keep extensions optional and clearly show that each active extension can add memory and background work.
4. Keep Chromium sandboxing, site isolation, HTTPS handling, and security updates enabled. Do not disable security controls to improve benchmark scores.
5. Use simple native browser UI and restrained animations; avoid continuously running visual effects.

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
