# Trow size and memory plan

**Status: research and prototype criteria. No Trow APK has been built or benchmarked yet.**

Trow must remain a real Chromium browser with a working Android extension host. Replacing Chromium with an Android WebView wrapper is not an acceptable size optimization because WebView does not provide the extension host, extension service-worker lifecycle, or Chrome Web Store installation flow required by this project.

## Verified ARM64 size references

The following are published GitHub release asset sizes checked on 8 December 2026. They are download sizes, not installed-storage or RAM measurements.

| Candidate | Published ARM64 APK | Published ARM64 AAB | Engine / extension status | Decision |
|---|---:|---:|---|---|
| Titanium 158.0.8127.107 | 338,255,408 bytes (338.3 MB) | 148,163,021 bytes (148.2 MB) | Chromium + Vanadium; Chrome Web Store and local CRX/ZIP extensions | Current pinned production baseline |
| Aerium 160.0.8195.15 | 186,072,692 bytes (186.1 MB) | Not listed in release assets | Chromium 160; Chrome Web Store and CRX extensions | Separate size/engine prototype only; not a drop-in replacement |
| Lemur 2.7.6.041 | Third-party reports vary | Not verified | Chromium-based extension browser; reproducible public build pipeline not verified | Reference only; do not use its reported size as a build target |

Sources:
- [Titanium v158.0.8127.107 release assets](https://github.com/jqssun/android-titanium-browser/releases/tag/v158.0.8127.107)
- [Aerium v160.0.8195.15 release](https://github.com/aerium-browser/aerium-browser-core/releases/tag/v160.0.8195.15)
- [Aerium open-source core and license](https://github.com/aerium-browser/aerium-browser-core)
- [Lemur official site](https://lemurbrowser.com/)

**Version warning:** Chrome for Android reported 159.0.8154.58 as an early Stable rollout on 2 December 2026. Aerium's current public release is Chromium 160.0.8195.15, which is ahead of that Android Stable version. Aerium has also moved from Vanadium-based integration to a pure-Chromium patch stack. Its lower APK size is useful evidence, but adopting it would be a separate engine migration with a separate patch, security, compatibility, and license review. The public Aerium build workflow also checks out a separate `aerium-browser-ui` repository over SSH using `AERIUM_UI_KEY`; the 186.1 MB release asset does not prove that the complete app is reproducible from the public core repository alone. Its GPLv3 code license does not grant use of the Aerium name, logo, or application ID; see its [NOTICE](https://github.com/aerium-browser/aerium-browser-core/blob/main/NOTICE).

## Size strategy

- **Direct APK target:** 180–200 MB remains the long-term stretch target, not a measured Trow result or a guarantee. The first build uses a 300 MB CI warning threshold because the pinned Titanium ARM64 APK baseline is 338.3 MB; adjust the threshold only after measuring the Trow artifact and inspecting its largest libraries.
- **Distribution:** retain a signed ARM64 APK for direct testing and an ARM64 AAB for a future Play distribution path. An AAB lets Google Play deliver device-optimized configuration APKs; it does not magically shrink a separately sideloaded universal APK.
- **Architecture:** build arm64-v8a only for the current target. Skipping armeabi-v7a avoids building and distributing a second ABI; it does not by itself reduce the ARM64 APK.
- **Native code:** keep official non-debug release builds, with Chromium, Blink, and V8 symbol levels set to zero. This avoids shipping debug-symbol data, but reduces native crash-stack detail. Keep source pins and build hashes so a failure can still be reproduced.
- **ARM64 CFI:** enable `is_cfi = true` and `use_cfi_cast = true` with `use_thin_lto = true`, following Chromium’s Android CFI release configuration. Keep `is_official_build = true`, `is_debug = false`, `is_component_build = false`, and `is_java_debug = false` so the output uses a production, non-component build with Java shrinking. Verify generated compiler flags and smoke-test the APK before release; source-level GN settings alone are not proof of runtime hardening.
- **PGO:** the pinned Titanium .gclient already enables checkout_pgo_profiles. Trow now sets chrome_pgo_phase = 2 so the ARM64 release build uses Chromium's default PGO profile. This is intended to improve code layout and runtime performance; its size/performance impact must be measured on the built artifact and device.
- **Build workspace:** disable linker-map generation in the release wrapper to avoid large temporary map files. This reduces build-workspace output, not necessarily the installed APK.
- **UI locales:** package only Indonesian (id) and US English (en-US) browser UI resources. Other browser UI locales fall back to English; website language and downloaded content remain unaffected. Verify fallback on a device before release.
- **Feature budget:** do not bundle a news feed, AI service, telemetry SDK, sync daemon, or extra download service by default. Extensions remain user-installed and optional.
- **Do not strip:** keep Chromium sandboxing, site isolation, HTTPS/certificate handling, media codecs, and extension runtime behavior. Disabling security or useful compatibility features is not an acceptable size optimization.

References:
- [Android: Reduce app size](https://developer.android.com/topic/performance/reduce-apk-size)
- [Android App Bundles](https://developer.android.com/guide/app-bundle)
- [Chromium Profile-Guided Optimization](https://chromium.googlesource.com/chromium/src/+/HEAD/docs/pgo.md)

## Memory and responsiveness rules

APK download size and runtime RAM use are separate metrics. A smaller APK does not automatically use less RAM.

1. Do not add always-running services, news feeds, AI features, analytics, or sync work to the browser process.
2. Prefer restoring inactive tabs lazily where Chromium supports it. Do not discard the active tab or change renderer lifecycle behavior without profiling and extension regression tests.
3. Keep extensions optional. Show users that each active extension can add memory use and background work.
4. Keep Chromium sandboxing, site isolation, HTTPS handling, and security updates enabled.
5. Use a shallow native UI hierarchy, restrained translucency, and short property animations. Avoid permanent visual loops and large real-time blur regions.
6. On Android 10/11, provide a tinted translucent-surface fallback. Do not require Android 12 graphics APIs for basic navigation or legibility.

## Required benchmark before calling Trow lightweight

Record results on a real ARM64 Android device and compare Trow with the same-version upstream browser under the same conditions.

| Scenario | Measurements |
|---|---|
| Cold start and warm start | Time to usable page; peak and settled process PSS |
| One, five, and ten tabs | Total browser PSS; renderer count; tab-switch latency |
| Zero, one, and three extensions | Incremental PSS; background CPU; extension popup latency |
| Five minutes idle with background tabs | PSS after idle; CPU wakeups; battery impact |
| Long-page scrolling and video playback | Frame jank, CPU use, temperature, playback compatibility |
| Glass surfaces and transitions | Frame time during toolbar/tab-sheet motion; GPU overdraw; behavior with system animations disabled |
| Install and update | APK download bytes; installed bytes; update-over-install behavior |

The build report records APK/AAB byte sizes, Android package metadata, SHA-256 checksums, and the largest packaged native libraries. The size warning is deliberately non-fatal until a real Trow baseline exists.

A performance claim is accepted only after these measurements are recorded. Release builds must also pass navigation, download, private-tab, permission, Chrome Web Store, Manifest V3, and security smoke tests.
