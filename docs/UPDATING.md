# Updating Trow's browser engine

Trow tracks a tested Titanium release rather than a moving branch. The daily GitHub Actions workflow compares the engine pin with the latest public Titanium release, official Chrome for Android Stable, and helper-extension release. A newer version is a review signal, not an automatic update.

## Verified engine compatibility status — 8 December 2026

| Component | Verified version | Status |
|---|---|---|
| Trow production pin | Titanium / Chromium 158.0.8127.107 | Internally matching with Vanadium |
| Latest public Titanium release | v158.0.8127.107 | Matches the current Trow pin |
| Chrome for Android Stable | 159.0.8154.58 | Early Stable rollout announced 2 December 2026 |
| Aerium public core | 160.0.8195.15 | Newer experimental Chromium line; ahead of Android Stable |

The pinned Titanium tag is v158.0.8127.107, source commit b6a348897bff951d4990563c700856784b9f8e1e, with Vanadium commit 5e0db42336624b5bd95c3f1985c9dc722c528543 and tag 158.0.8127.107.0. Its release assets include a 338,255,408-byte ARM64 APK and a 148,163,021-byte ARM64 AAB.

Google's Chrome for Android release post dated 2 December 2026 announced 159.0.8154.58 for an early Stable rollout. The latest public Titanium release endpoint still resolves to v158.0.8127.107 at the time of this check. Keep the matched 158 source set until Titanium/Vanadium patches have been rebased and tested together; do not change the Chromium version alone.

### Aerium evaluation

Aerium's latest public release is 160.0.8195.15, published on 7 December 2026, with a 186,072,692-byte ARM64 APK. Its current README states that the engine is now built directly from Chromium rather than Vanadium or one of its forks. It supports Chrome Web Store and CRX extensions, but it is not a drop-in Titanium update:

- Chromium 160 is ahead of the announced Android Stable 159 line.
- Its patch stack and default configuration are different from Titanium.
- The open core is GPL-3.0-only; Trow currently carries GPL-2.0-only project material. A migration requires a deliberate compatibility and licensing review before combining or distributing derived work.
- A published upstream APK size is not a measurement of a Trow fork.
- Do not copy Aerium branding, app identity, private UI, or artwork into Trow.

Keep Aerium as a separate prototype candidate. Production remains on the pinned Titanium/Vanadium source set until a Trow ARM64 build, security review, license review, extension regression suite, and real-device benchmark all pass.

## Performance build profile

The pinned Titanium .gclient includes checkout_pgo_profiles: True. Trow's build overlay uses chrome_pgo_phase = 2 to consume Chromium's default PGO profile for ARM64. This is a standard Chromium release optimization, not a custom profile trained from user browsing. The wrapper also disables linker-map generation to reduce temporary build output. Neither setting is a substitute for measuring the APK and the running browser.

## Manual update procedure

1. Review the new [Titanium release](https://github.com/jqssun/android-titanium-browser/releases) and corresponding Chrome for Android Stable release notes.
2. Inspect the Titanium source commit and confirm its Vanadium gitlink points to the exact Vanadium commit/tag chosen for the update.
3. Confirm the Vanadium revision and version match the selected Chromium line.
4. Update the Titanium tag/commit, Vanadium commit/tag, Chromium version, and helper-extension source/asset pins in engine.lock together.
5. Run bash scripts/validate-project.sh.
6. Build the ARM64 APK and AAB on a provisioned Linux x86-64 host.
7. Run the full browser, Manifest V3 extension, privacy, security, and performance test matrix in [TESTING.md](TESTING.md).
8. Publish only after package ID, app label, signatures, checksums, source notices, minimum Android API, and extension behavior have been verified.

Do not automatically move the pinned engine to a new upstream release. Chromium updates can change APIs, build flags, security behavior, and extension compatibility. Review and test the patch series before shipping it.
