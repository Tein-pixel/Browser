# Trow roadmap

## Phase 0 — reproducible foundation
- [x] Choose a public Android extension-capable upstream.
- [x] Pin Chromium / Vanadium inputs.
- [x] Define Trow package ID: `com.browser.trow`.
- [x] Add rebranding and build wrapper.
- [ ] Complete first build on a capable Linux runner.
- [ ] Verify package name, app label, signing, and both APK ABIs.

## Phase 1 — usable browser baseline
- [ ] Validate navigation, tabs, back/forward, reload, and downloads.
- [ ] Validate bookmarks, history, permissions, private tabs, and data clearing.
- [ ] Validate Chrome Web Store installation and extension lifecycle.
- [ ] Validate Manifest V3 service workers, declarativeNetRequest, storage, scripting, and popup flows.
- [ ] Test legacy Manifest V2 CRX compatibility separately and document its limitations.
- [ ] Replace or remove remaining user-visible upstream branding.
- [ ] Confirm extension helper component contents, permissions, and license.

## Phase 2 — Trow product layer
- [ ] Establish Trow visual identity and polish the browser's Android UI.
- [ ] Add a lightweight start page and configurable search engine.
- [ ] Add per-site permissions and simple privacy controls.
- [ ] Add import/export for bookmarks and browser settings.
- [ ] Add clear, predictable download management.
- [ ] Add accessibility, font scaling, tablet, and edge-to-edge checks.

## Phase 3 — performance and hardening
- [ ] Benchmark cold/warm launch, scrolling, memory, battery, and page load.
- [ ] Tune renderer/tab lifecycle without weakening site isolation.
- [ ] Measure extension impact; keep expensive add-ons user initiated.
- [ ] Add automated smoke tests and release artifact scanning.
- [ ] Add a Chromium/Vanadium security update monitor.
- [ ] Publish a reproducible source bundle and signed release artifacts.

## Release gate

A release is not marked stable until:
- both supported ABIs build;
- install, update-over-install, and uninstall flows pass;
- no blocker crashes are found in the test matrix;
- extension install, disable, update, and remove flows pass;
- privacy and permission flows pass;
- the exact Chromium/Vanadium versions and source notices are published.
