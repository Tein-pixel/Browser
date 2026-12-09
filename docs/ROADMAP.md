# Trow WebView roadmap

## Phase 1 — buildable Android baseline
- [x] Switch from Chromium source compilation to Android System WebView.
- [x] Set package ID com.browser.trow and minSdk 29.
- [x] Add basic navigation/search/home shell.
- [x] Add persistent search-provider selection (Google, Bing, Naver, DuckDuckGo, Brave, Ecosia).
- [x] Replace the populated start page with a clean blank surface and rounded translucent shell.
- [x] Add Android DownloadManager downloads and HTML file-input picker.
- [x] Add per-site Desktop Site toggle with persisted User-Agent preference.
- [x] Persist WebView cookies on pause/destroy; retain DOM Storage and default cache on restart.
- [x] Add userscript/content-script importer and local extension store.
- [x] Add GitHub-hosted Android debug APK workflow.
- [ ] Verify CI build and download artifact.
- [ ] Install and smoke-test on Android 10, including desktop UA and login persistence.

## Phase 2 — extension compatibility
- [x] Import .user.js, ZIP, and CRX containers.
- [x] Parse basic Manifest V2/V3 content_scripts.
- [ ] Add comprehensive URL match-pattern tests.
- [ ] Add CRX signature verification or disable CRX import until verification exists.
- [ ] Add extension details/permission review screen.
- [ ] Add isolated per-extension storage and supported API subset.
- [ ] Test document-start injection across WebView versions.

## Phase 3 — browser essentials
- [ ] Tabs, bookmarks, history, downloads, private browsing, clear-data controls, per-site permission prompts.

## Phase 4 — visual/performance polish
- [x] Refine translucent surfaces without expensive blur.
- [ ] Add short, reduced-motion-aware transitions.
- [ ] Profile memory, startup, scrolling, and battery on low-memory devices.
