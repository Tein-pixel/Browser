# Trow test checklist

Record device model, Android version, WebView provider/version, CPU ABI, available RAM, build commit, and test date.

## Build and install
- [ ] GitHub Actions workflow completes successfully.
- [ ] The downloaded debug APK installs on Android 10 (API 29).
- [ ] App label is Trow and package ID is com.browser.trow.
- [ ] Fresh install, relaunch, and uninstall work.
- [ ] Install-over-update behavior is checked using the same debug signing key.

## Browser basics
- [ ] HTTPS page navigation and search queries work.
- [ ] Back, forward, reload, and home work.
- [ ] Keyboard remains visible while editing the address bar.
- [ ] Rotation and background/foreground transitions do not crash.
- [ ] Invalid TLS certificates are blocked.
- [ ] file://, content://, and non-HTTP(S) top-level URLs are blocked.
- [ ] Web pages cannot access local app files through WebView file settings.

## Userscripts
- [ ] Import a small trusted .user.js with one exact @match.
- [ ] Confirm it runs only on the matching HTTP/HTTPS website.
- [ ] Confirm @exclude prevents execution.
- [ ] Test GM_addStyle and the four basic GM storage/style helpers.
- [ ] Disable, enable, remove, and restart the app.
- [ ] Test with a WebView provider that supports document-start scripts and record the feature check.
- [ ] Test the fallback provider path and document timing differences.

## ZIP/CRX content scripts
- [ ] Import a simple ZIP containing a root manifest and one content script.
- [ ] Import a CRX2 and CRX3 sample from a trusted source; note that the current importer does not verify publisher signatures.
- [ ] Manifest V2 and V3 content_scripts run only on declared matches.
- [ ] CSS entries are applied.
- [ ] Background/service worker, popup, and Chrome API dependent packages are clearly treated as unsupported.
- [ ] Reject missing manifest, unsupported manifest version, missing script files, and empty content_scripts.
- [ ] Reject absolute paths and .. archive paths.
- [ ] Reject files larger than the compressed/unpacked limits and archives with excessive entries.

## Performance and reliability
- [ ] Cold start and warm start.
- [ ] Scroll long pages and inspect frame drops.
- [ ] Memory after several minutes of browsing.
- [ ] Memory with zero, one, and several content scripts enabled.
- [ ] Battery and thermal behavior during 30 minutes of browsing.
- [ ] Force-stop and renderer-process recovery behavior.
- [ ] Record crashes and WebView provider version.

Do not mark a test passed based only on source inspection or a successful Gradle build. Physical-device testing is a separate release gate.
