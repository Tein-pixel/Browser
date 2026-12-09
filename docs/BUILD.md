# Build Trow from a phone

## Requirements

A phone with a browser and access to the GitHub repository is enough to start the hosted build. GitHub Actions performs the Android build on an ephemeral Ubuntu runner. No local PC, self-hosted runner, JKS file, or signing secret is needed for the debug APK.

The project uses:
- JDK 17
- Gradle 9.6.0
- Android Gradle Plugin 9.5.0
- Android SDK 36 for compilation
- AndroidX WebKit 1.18.0
- Minimum Android API 29 (Android 10)

The APK target is API 35 while compile SDK is API 36. The app uses the platform WebView supplied by the device.

## GitHub Actions steps

1. Open the repository's Actions tab.
2. Select Trow WebView Android Build.
3. Tap Run workflow and keep the default branch/ref selection.
4. Wait for the run to finish. A green check means Gradle completed; a red cross means the logs need inspection.
5. Open the completed run's Artifacts section and download trow-webview-debug-apk.
6. Extract the downloaded ZIP and install app-debug.apk on the Android device.

Pushes to branches also trigger the build automatically. Pull requests targeting main run the same build.

## Debug APK signing

Gradle automatically creates and uses its standard debug keystore. This is appropriate for personal testing only. A debug APK cannot be used as a production release, and a separately signed release cannot be installed as an update over a build signed with a different key.

A future release workflow should use a persistent signing key stored only in GitHub Actions Secrets. Never paste signing keys, passwords, or private keystore files into a chat or commit them to the repository.

## Common failures

- SDK license / platform failure: inspect the setup-android and sdkmanager steps; the workflow installs Android SDK 36 and Build Tools 36.0.0.
- Gradle / AGP mismatch: keep Gradle 9.6.0 paired with AGP 9.5.0 unless both are deliberately upgraded together.
- Dependency resolution failure: check whether the runner can reach Google Maven and Maven Central.
- No APK artifact: the upload step runs only after assembleDebug succeeds. Open the Gradle log and locate the first actual compilation or dependency error.

The build artifact is a debug APK. Building successfully does not prove that all websites or imported scripts work correctly on a physical device.
