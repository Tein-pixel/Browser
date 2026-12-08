# Trow Browser

Trow is an independent Android browser focused on a small application footprint, responsive browsing, and a practical extension layer for Android WebView.

| Setting | Value |
|---|---|
| App name | Trow |
| Application ID | `com.browser.trow` |
| Minimum Android | Android 10 (API 29) |
| Build system | Android Gradle Plugin |
| Browser engine | Android System WebView |
| Extension import | `.user.js`, ZIP and CRX content-script subset |

## Current implementation

This branch replaces the previous full Chromium source-build route with a native Android Gradle app. The app uses the WebView implementation already supplied by the device, so the APK does not bundle a second Chromium engine. A normal GitHub-hosted Actions runner can build the debug APK; a self-hosted Linux machine and Chromium's large source checkout are no longer required.

The first browser baseline includes:
- URL navigation and search, home screen, back/forward, lightweight URL-based tab switching, and downloads.
- A compact dark interface with a translucent address field and restrained transitions.
- Local extension storage, extension enable/disable/remove, and explicit review before installation.
- Userscript imports with `@match`, `@exclude`, and `@run-at`.
- ZIP/CRX parsing for Manifest V2/V3 `content_scripts` that contain JavaScript files.

## Extension compatibility is intentionally partial

Android WebView is not a Chrome extension host. Trow does **not** claim full Chrome Web Store or full Manifest V2/V3 support.

Supported in this first implementation:
- Userscript metadata and JavaScript injection on matching HTTP/HTTPS origins.
- ZIP/CRX container parsing for JavaScript `content_scripts`.
- Match and exclude URL patterns, plus document-start injection when the installed WebView supports AndroidX WebKit's document-start feature.
- Best-effort document-idle/document-end fallback after the page finishes loading.

Not implemented:
- Chrome Web Store installation or automatic extension updates.
- Background pages, extension service workers, popup/options pages, native messaging.
- Chrome extension APIs such as `chrome.storage`, `chrome.tabs`, `chrome.scripting`, declarativeNetRequest, or arbitrary permission grants.
- CSS content scripts, GM_* userscript APIs, and extension isolated-world guarantees.

CRX signatures are not cryptographically verified by this initial importer. Imported code can read and modify pages on the sites listed in its match patterns. Install only packages from sources you trust. Trow never grants the imported script Android permissions or a Java native bridge.

## Build from a phone

No personal computer or self-hosted runner is required for the GitHub Actions debug build.

1. Open the repository's **Actions** tab.
2. Select **Trow Android Build**.
3. Run the workflow manually, or open a pull request to trigger CI.
4. Open the completed run and download the `trow-webview-debug-apk` artifact.
5. Install `app-debug.apk` on an Android 10+ device.

The debug APK uses application ID `com.browser.trow.debug`, so it can be installed alongside a separately signed release package. It is a test build, not a Play Store release.

## Development

The project uses Java 17, Gradle 8.11.1, Android Gradle Plugin 8.10.1, compile SDK 36, target SDK 35, and AndroidX WebKit 1.16.0. See [docs/BUILD.md](docs/BUILD.md), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), and [docs/TESTING.md](docs/TESTING.md).

Trow is not affiliated with Google, Android, or the Chromium project.
