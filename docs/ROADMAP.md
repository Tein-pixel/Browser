# Trow roadmap

## Phase 1 — first usable WebView build
- [x] Replace the Chromium self-hosted build path with a standard Gradle Android app.
- [x] Set application ID to com.browser.trow and minimum Android API to 29.
- [x] Add GitHub-hosted Android debug APK workflow.
- [x] Add userscript import and basic GM storage/style helpers.
- [x] Add ZIP/CRX extraction with path and size limits.
- [x] Add Manifest V2/V3 content-script subset and enable/disable/remove controls.
- [ ] Pass the first GitHub Actions Gradle build.
- [ ] Install and smoke-test on a physical Android 10 device.

## Phase 2 — browser essentials
- [ ] Multi-tab management and tab restoration.
- [ ] Bookmarks and browsing history.
- [ ] Download manager and upload/file chooser support.
- [ ] Configurable search engine and start-page shortcuts.
- [ ] Per-site permissions and per-script site controls.
- [ ] Browser data clearing and private browsing mode.
- [ ] Accessibility, font scaling, and edge-to-edge layout checks.

## Phase 3 — extension compatibility
- [ ] Add isolated execution support where the WebView provider allows it.
- [ ] Add more userscript metadata and compatibility tests.
- [ ] Add content-script exclude globs and CSS handling tests.
- [ ] Evaluate a narrow subset of safe chrome.storage and chrome.runtime compatibility APIs.
- [ ] Add CRX publisher-signature verification before describing CRX packages as verified.
- [ ] Add extension update and rollback flows.

## Release gate

Do not mark Trow stable until the APK builds, installs on Android 10, completes navigation and recovery checks, and the extension importer passes malicious-archive/path traversal regression tests. Performance figures must come from real-device measurements.
