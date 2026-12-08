# Build Trow

## Requirements

- Java 17
- Gradle 8.11.1
- Android SDK platform 36 and build-tools 36.0.0
- Android Gradle Plugin 8.10.1

The repository does not require a Chromium checkout, depot_tools, a 100 GB build directory, a self-hosted runner, or release keystore secrets for the debug CI build.

## GitHub Actions build from a phone

1. Open the repository on GitHub.
2. Select **Actions → Trow Android Build**.
3. Select **Run workflow**.
4. Open the completed run and download the `trow-webview-debug-apk` artifact.
5. Install `app-debug.apk` on Android 10 or later.

The workflow runs on GitHub-hosted `ubuntu-latest` and performs lint, unit tests, APK assembly, package/minimum-SDK verification, and SHA-256 generation. The workflow does not need private signing secrets.

## Local build

From a machine with Android SDK configured:

```bash
gradle --no-daemon :app:lintDebug :app:testDebugUnitTest :app:assembleDebug
```

Output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

The debug APK is signed with the standard Android debug key and uses application ID `com.browser.trow.debug`. It is intended for testing, not production distribution. A separate release signing configuration should be introduced before publishing a public release; release keys must never be committed to this repository or pasted into chat.

## SDK and compatibility

- `minSdk = 29` — Android 10.
- `targetSdk = 35`.
- `compileSdk = 36`.
- AndroidX WebKit `1.17.1` supplies feature-detected document-start JavaScript injection APIs. If the installed system WebView lacks a feature, userscripts use the page-finished fallback instead.
