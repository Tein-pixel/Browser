# Trow roadmap

## Phase 1 — WebView browser baseline
- [x] Replace the full Chromium source-build path with a native Android Gradle app.
- [x] Set Android 10 (API 29) as the minimum OS.
- [x] Add URL/search navigation, home, back/forward, basic URL-based tabs, and downloads.
- [x] Add private local storage for imported extension packages.
- [x] Add userscript metadata parsing and URL match/exclude rules.
- [x] Add ZIP/CRX parsing for a restricted JavaScript content-script subset.
- [x] Add installation review, enable/disable, and remove controls.
- [ ] Build and test the first APK on a real Android 10 device.
- [ ] Validate userscript document-start behavior on multiple WebView provider versions.
- [ ] Add file upload chooser, fullscreen media, bookmarks, history, and clear-data controls.

## Phase 2 — Extension compatibility
- [ ] Add optional CSS content scripts with strict size limits.
- [ ] Add a separately reviewed userscript API compatibility layer.
- [ ] Add extension package update and export flows.
- [ ] Add manifest and permission compatibility reporting before install.
- [ ] Test a curated set of ZIP/CRX content-script packages.
- [ ] Add isolated-world execution when supported and verified on the target WebView providers.

## Phase 3 — UI and performance
- [ ] Add a polished tab switcher and URL/session restoration.
- [ ] Add configurable search engine, bookmarks, and history.
- [ ] Add privacy controls and per-site settings.
- [ ] Measure startup, scrolling, RAM, battery, and thermal behavior on Android 10 low-memory hardware.
- [ ] Tune memory and cache settings based on device measurements.
- [ ] Test accessibility, font scaling, keyboard behavior, and edge-to-edge layout.

## Release gate

Do not label Trow stable until the debug APK builds successfully, installs and browses reliably on Android 10, extension import and page matching pass on-device tests, and memory/battery behavior has been measured on a real device.
