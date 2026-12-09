# Trow WebView

Trow is a lightweight Android browser prototype for Android 10+ using the Android System WebView already installed on the device.

## Browser interface

- Clean blank start page: the address/search bar is the only top control.
- Rounded browser surface and translucent native controls; no expensive full-screen blur.
- Search provider selector embedded in the address bar.
- Google, Microsoft Bing, Naver, DuckDuckGo, Brave Search, and Ecosia are supported. The selected provider is saved locally.
- Back, forward, home, reload, and extension manager controls.
- Web downloads are handed to Android DownloadManager and saved to the public Downloads folder.
- Website file-upload controls open Android's document picker.

## Build without a local computer

GitHub Actions builds a debug APK on GitHub-hosted Ubuntu. Open Actions → Trow WebView Android Build → Run workflow, then download the trow-webview-debug-apk artifact. No self-hosted runner or signing secrets are required.

## Extension compatibility (Option 1)

- Import plain .user.js scripts.
- Import ZIP and CRX containers with a root manifest.json.
- Read Manifest V2/V3 content_scripts JavaScript and CSS.
- Enable, disable, and remove imported entries.
- Inject at document start where the installed Android System WebView supports it; otherwise use a later page-finished fallback.

This is not a full Chrome extension runtime. Background/service workers, extension popups, options pages, native messaging, most chrome.* APIs, and Chrome Web Store installation are not implemented. CRX signature verification is not implemented; only import files from sources you trust. Imported scripts can read and modify matching web pages.

## Current limitations

Trow intentionally keeps one active WebView to limit memory use. Full multi-tab sessions, bookmarks/history UI, private browsing, sync, and per-site permission UI are not implemented yet. Camera, microphone, and geolocation requests are denied by default. Actual performance and extension compatibility still require testing on physical Android 10 hardware and different WebView provider versions.

## Build

Requires JDK 17, Android SDK platform/build-tools 35, Gradle 8.11.1.

    gradle assembleDebug
