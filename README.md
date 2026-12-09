# Trow WebView

Trow is an Android 10+ lightweight browser prototype using Android System WebView.

## Build without a local computer

GitHub Actions builds a debug APK on GitHub-hosted Ubuntu. Open Actions → Trow WebView Android Build → Run workflow, then download the trow-webview-debug-apk artifact. No self-hosted runner or signing secrets are required.

## Extension compatibility (Option 1)

- Import plain .user.js scripts.
- Import ZIP and CRX containers with a root manifest.json.
- Read Manifest V2/V3 content_scripts JavaScript and CSS.
- Enable, disable, and remove imported entries.
- Inject at document start when AndroidX WebKit exposes that feature; otherwise use a later fallback.

This is not a full Chrome extension runtime. Background/service workers, extension popups, options pages, native messaging, most chrome.* APIs, and Chrome Web Store installation are not implemented. CRX signature verification is not implemented; only import files from sources you trust. Userscripts can read and modify matching pages.

## Current limitations

Early shell only: no full tab manager, bookmarks/history UI, downloads manager, incognito, sync, or per-site permission UI. Camera, microphone, and geolocation requests are denied by default. No physical Android 10 runtime test has been completed.

## Build

Requires JDK 17, Android SDK platform/build-tools 35, Gradle 8.11.1.

    gradle assembleDebug
