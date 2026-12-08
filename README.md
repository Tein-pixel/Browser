# Trow

**Trow** is an Android-only Chromium browser project with Chrome extension support.

| Setting | Value |
|---|---|
| App name | Trow |
| Android application ID | `com.browser.trow` |
| Platform | Android only |
| Browser engine | Chromium + Vanadium hardening |
| Extension layer | Titanium upstream extension patches |
| Current pinned engine | Chromium `158.0.8127.107` |

## Project status

This repository is at the **engine bootstrap / rebranding** stage. It contains the reproducible build wrapper and branding overlay. It does not contain a prebuilt APK yet. The first build must complete successfully and then be tested on real Android devices before Trow can be called stable.

**Engine status:** Trow is pinned to Titanium/Vanadium `158.0.8127.107`. Google announced Android Stable `158.0.8127.107` on 1 December 2026; `159.0.8154.58` was announced on 2 December as an early-Stable rollout to a small percentage of users. Trow keeps its matching 158 patch set until Titanium and Vanadium can be rebased together. See [the engine update status](docs/UPDATING.md).

## Why this foundation

Trow starts from the public [Titanium Browser for Android](https://github.com/jqssun/android-titanium-browser) source because it already integrates the Chromium extension patches, Android browser build, and install flows. Its documented extension routes include the Chrome Web Store, Opera Add-ons, Edge Add-ons, and developer-mode unpacked extensions. The upstream also carries legacy Manifest V2 compatibility. Chrome removed remaining Manifest V2 extensions from the Chrome Web Store on 31 August 2026, so Trow treats Manifest V3 as the primary target and Manifest V2 as best-effort support for trusted local CRX files. See [Chrome's Manifest V2 deprecation timeline](https://developer.chrome.com/docs/extensions/develop/migrate/mv2-deprecation-timeline) and [upstream implementation notes](https://github.com/jqssun/android-titanium-browser#usage).

The helper extension package is also pinned to v0.0.1 and verified by SHA-256.

The current baseline is pinned to Titanium commit `b6a348897bff951d4990563c700856784b9f8e1e`, with Vanadium `158.0.8127.107.0`. The matching Chromium stable version is `158.0.8127.107`. Pins are kept in [engine.lock](engine.lock) so builds do not silently change when an upstream branch moves.

## Build

This is not a standard Android Studio/Gradle project: the app is built through Chromium's GN/Ninja toolchain and the supplied Bash scripts. The full Chromium build is resource-intensive. We recommend a Linux build machine with at least 32 GB RAM and 200 GB of free SSD space. The standard GitHub-hosted Linux runner has only 14 GB of SSD storage and cannot satisfy Chromium's 100 GB minimum. A provisioned larger or self-hosted Linux runner is required for the full APK build.

1. Read [docs/BUILD.md](docs/BUILD.md).
2. Configure the signing secrets described there.
3. Run **Actions → Trow Android Build → Run workflow**, or run `bash scripts/build-trow.sh` on Linux.
4. Install the generated APK and complete the device test checklist in [docs/TESTING.md](docs/TESTING.md).

The optimized build produces one `arm64-v8a` APK plus an ARM64 App Bundle, subject to successful upstream compilation. A 32-bit APK is not built for this 64-bit target. Lightweight project and branding regression tests run automatically on every push and pull request.

## Project quality controls

- Lightweight regression tests run on every push and pull request.
- A daily workflow checks pinned Titanium, official Chromium Android Stable, and helper-extension releases.
- Build scripts verify pinned sources, package ID, app label, ARM64 APK ABI, APK/AAB signatures, and the helper-extension checksum.
- See [SECURITY.md](SECURITY.md) and [CONTRIBUTING.md](CONTRIBUTING.md).

## Product direction

Trow's priorities are predictable behavior, low memory overhead, responsive navigation, safe defaults, and a usable mobile extension experience. Performance will be tuned from measurements on real devices; no browser can honestly promise zero bugs or zero lag on every Android device.

The supplied launcher artwork is stored as a compact 256×256 WebP master and applied during the build to the existing standard/adaptive PNG launcher resources at their original Android density sizes. The original artwork shape is preserved; final launcher-mask appearance still requires an installed-APK/device check. The size and memory budget is documented in [docs/PERFORMANCE.md](docs/PERFORMANCE.md). The ARM64 profile keeps Indonesian and English browser UI resources, strips native debug symbols from the APK, and preserves a separate path for signed release verification. The address/search field now has a lightweight liquid-glass treatment: translucent tinted surface and a fine outline, without full-screen blur or a continuous GPU effect. Aerium remains a size benchmark only; its GPL-3.0-only core is not mixed into Trow's GPL-2.0-only source.

Planned product features and release gates are tracked in [docs/ROADMAP.md](docs/ROADMAP.md). Technical decisions are recorded in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). Engine pin updates are monitored daily and documented in [docs/UPDATING.md](docs/UPDATING.md).

## Licensing and credits

The browser is based on GPL-2.0 upstream work. Trow's build wrapper and modifications are distributed under GPL-2.0-only. Chromium retains its upstream BSD-3-Clause licensing and Vanadium/Titanium notices must remain with redistributed source and binaries. See [LICENSE](LICENSE) and [NOTICE](NOTICE).

A migration to Aerium's public core would require a separate GPL-3.0 licensing review and updated notices. Aerium's name, logo, and application ID are not used by Trow.

Trow is an independent project. It is not affiliated with or endorsed by GrapheneOS, Chromium, Google, or the Titanium maintainers.
