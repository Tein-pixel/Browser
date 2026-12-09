# Trow Browser

Trow is a lightweight Android browser built on Android System WebView. This branch replaces the previous full Chromium build experiment with a Gradle Android app that can be built on GitHub-hosted Linux runners. You can start a build from GitHub Actions using a phone; no self-hosted computer or private signing secrets are required for the debug APK.

| Setting | Value |
|---|---|
| App | Trow |
| Application ID | com.browser.trow |
| Minimum Android | Android 10 (API 29) |
| Engine | Android System WebView |
| UI | Native Android views, dark translucent surfaces |
| Extension mode | Userscripts and Manifest V2/V3 content-script imports |

## Current status

The WebView app source and extension-import foundation are now in the repository. The first GitHub Actions build is the next verification gate. Until Actions succeeds and the APK is installed on a real Android 10 device, this is an experimental build, not a tested release.

## Extension compatibility

Trow has a compatibility layer, not a full Chrome extension runtime.

- Userscripts: imports .user.js files and supports basic @match, @exclude, GM_addStyle, GM_getValue, GM_setValue, and GM_deleteValue.
- ZIP/CRX: imports packages with a root manifest.json and usable content_scripts entries from Manifest V2/V3.
- Injection timing: uses AndroidX WebKit document-start injection when the installed WebView provider exposes that feature. Otherwise it falls back to injection when page loading starts, which may be too late for some scripts.
- Not supported: Chrome Web Store installation, background pages/service workers, extension popups/actions, most chrome.* APIs, native messaging, declarative network rules, and complete Manifest V2/V3 behavior.

The importer extracts the CRX payload but does not cryptographically verify CRX signatures. Imported scripts execute in the page context on the matching websites and can read or change page content. Only import code you trust. Trow shows a warning before installation and stores imports inside its private app directory.

## Build an APK from your phone

1. Open https://github.com/Tein-pixel/Browser/actions
2. Select Trow WebView Android Build.
3. Tap Run workflow (or wait for the automatic build after a push).
4. Open the completed run and download the trow-webview-debug-apk artifact.
5. Extract the ZIP and install app-debug.apk on an Android 10+ device.

The debug APK is signed with Gradle's debug key and is intended for testing. No JKS secrets or Linux self-hosted runner are required. A production release signing setup is a separate future task.

## Project structure

- app/: Android app, browser UI, WebView setup, extension importer and script injection.
- .github/workflows/build.yml: GitHub-hosted Android build and APK artifact upload.
- docs/ARCHITECTURE.md: runtime and extension boundaries.
- docs/BUILD.md: phone-only build steps and troubleshooting.
- docs/TESTING.md: manual Android 10 and extension checks.

## Performance direction

WebView avoids compiling and packaging a private Chromium engine in this repository. Runtime memory, battery, launch speed, and scrolling still depend on the Android System WebView provider, the pages opened, and installed scripts. Trow does not claim benchmark improvements until measurements are taken on a real device.

## License and identity

Trow's source is distributed under the repository license. AndroidX WebKit is an external dependency; see NOTICE. Trow is independent and is not affiliated with Google, Chromium, or the Android System WebView maintainers.
