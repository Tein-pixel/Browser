# Trow test checklist

## Build and installation
- [ ] GitHub-hosted workflow finishes successfully.
- [ ] The uploaded debug APK has a valid signature and package ID `com.browser.trow.debug`.
- [ ] Fresh install succeeds on Android 10 (API 29).
- [ ] App launches, rotates, and survives background/foreground transitions.
- [ ] Minimum SDK is verified as 29 or lower.

## Browsing
- [ ] HTTPS and HTTP navigation.
- [ ] Search terms and hostnames resolve correctly.
- [ ] Back, forward, home, reload by re-entering the address, and tab switching.
- [ ] Download a file and verify it appears in Downloads.
- [ ] External links open in an appropriate app.
- [ ] File upload, media fullscreen, camera/microphone/site permissions, and PDF behavior are separately tested before being marked supported.
- [ ] Renderer termination produces a recoverable browser instance.

## Extension imports
- [ ] Import a valid `.user.js` file with `@match`.
- [ ] Confirm `@exclude` prevents injection on excluded URLs.
- [ ] Confirm unsupported `@include`-only scripts are rejected.
- [ ] Import a valid ZIP content-script package.
- [ ] Import a CRX2 and CRX3 sample whose ZIP payload is valid.
- [ ] Malformed CRX headers and ZIP files are rejected.
- [ ] Zip-slip paths, excessive entry counts, oversized files, and total unpacked-size limits are rejected.
- [ ] Enable, disable, and remove extensions.
- [ ] Check both document-start and page-finished fallback behavior.
- [ ] Confirm non-matching pages receive no content script.
- [ ] Confirm HTTP pages, HTTPS pages, redirects, and same-origin path changes behave as expected.

## Security and privacy
- [ ] Confirm no JavaScript native bridge is exposed.
- [ ] Confirm local file access from web pages is disabled.
- [ ] Confirm mixed content is blocked.
- [ ] Confirm Safe Browsing is enabled where supported.
- [ ] Review every imported script before installation and verify that the package warning is understandable.
- [ ] Confirm extension code receives no Android permissions or Chrome extension API privileges.

## Performance
- [ ] Cold and warm startup.
- [ ] Long-page scrolling.
- [ ] RAM use with 1, 3, and 8 URL tabs.
- [ ] RAM use with extensions enabled and disabled.
- [ ] Battery and thermal behavior during 30 minutes of browsing.

Do not mark a test as passed only because the APK compiles or installs. Attach device model, Android/WebView provider version, logs, and screenshots to the test result.
