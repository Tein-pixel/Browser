# Trow roadmap

## Phase 0 — reproducible foundation
- [x] Choose a public Android extension-capable upstream.
- [x] Pin Chromium / Vanadium inputs.
- [x] Define Trow package ID: `com.browser.trow`.
- [x] Add rebranding and build wrapper.
- [ ] Complete first build on a capable Linux runner.
- [ ] Verify package name, app label, signing, and supported APK ABI.

## Phase 0.5 — lightweight engine evaluation
- [ ] Build an ARM64-only prototype against the public Aerium Chromium core without its separate UI repository; first establish which core features work without the UI layer and what build inputs are inaccessible.
- [ ] Compare Aerium extension behavior and Android 10 compatibility with Titanium before considering an engine migration; its 186.1 MB release is a benchmark reference, not a Trow build result.
- [ ] Build the current Titanium prototype with only Indonesian and English UI locale resources; verify fallback for other system languages.
- [ ] Verify the prototype package ID, Trow app label, original icon, install/update flow, and browser UI usability.
- [x] Add a guarded extension-popup patch for browser theme inheritance and the hardcoded white-frame flash (source regression test passes).
- [ ] Verify Chrome Web Store, CRX install, extension toolbar, Manifest V3 service workers, and extension popup behavior on a real Android device.
- [ ] Review the GPL-3.0-only obligations and update project licensing/notices before distributing any Aerium-derived binary.
- [ ] Compare direct APK bytes, installed storage, and RAM against the same-version upstream on a real device.
- [ ] Keep Titanium as the production engine until the prototype passes all release gates.

## Phase 1 — usable browser baseline
- [ ] Validate navigation, tabs, back/forward, reload, and downloads.
- [ ] Validate bookmarks, history, permissions, private tabs, and data clearing.
- [x] Add a guarded build-overlay fix for extension popup theme inheritance and the initial white-frame flash (runtime acceptance still pending).
- [x] Make the ARM64 CFI profile explicit and pair CFI with ThinLTO as in Chromium Android CFI release configuration (GN generation/runtime verification still pending).
- [ ] Validate Chrome Web Store installation and extension lifecycle.
- [ ] Validate Manifest V3 service workers, declarativeNetRequest, storage, scripting, and popup flows.
- [ ] Test legacy Manifest V2 CRX compatibility separately and document its limitations.
- [ ] Replace or remove remaining user-visible upstream branding.
- [ ] Confirm extension helper component contents, permissions, and license.

## Phase 2 — Trow product layer
- [ ] Establish the complete Trow visual identity and polish the browser's Android UI.
- [x] Add the first lightweight glass treatment to the Chromium address/search field (device acceptance still pending).
- [ ] Add a lightweight start page and configurable search engine.
- [ ] Add per-site permissions and simple privacy controls.
- [ ] Add import/export for bookmarks and browser settings.
- [ ] Add clear, predictable download management.
- [ ] Add accessibility, font scaling, tablet, and edge-to-edge checks.

## Phase 3 — performance and hardening
- [ ] Benchmark cold/warm launch, scrolling, memory, battery, and page load.
- [ ] Tune renderer/tab lifecycle without weakening site isolation.
- [ ] Measure extension impact; keep expensive add-ons user initiated.
- [ ] Avoid always-running background services and defer restored tabs until opened where supported.
- [ ] Set a verified ARM64 APK size budget and publish APK/AAB artifacts as appropriate.
- [ ] Add automated smoke tests and release artifact scanning.
- [ ] Add a Chromium/engine security update monitor.
- [ ] Publish a reproducible source bundle and signed release artifacts.

## Release gate

A release is not marked stable until:
- the supported ARM64 build succeeds;
- install, update-over-install, and uninstall flows pass;
- no blocker crashes are found in the test matrix;
- extension install, disable, update, and remove flows pass;
- privacy and permission flows pass;
- size and RAM measurements are recorded on a real device;
- the exact Chromium/engine version and all required source notices are published.
