# Contributing to Trow

Trow is an Android WebView browser. Contributions should keep the app lightweight, compatible with Android 10+, and honest about the limited extension runtime.

## Before changing code

1. Read docs/ARCHITECTURE.md, docs/BUILD.md, and SECURITY.md.
2. Keep the minimum Android API at 29 unless the project requirements are deliberately changed.
3. Do not add background services, telemetry, auto-sync, or expensive visual effects without a documented benefit.
4. Do not expose JavaScript-to-native bridges to arbitrary websites.
5. Do not describe userscript or content-script imports as full Chrome extension support.

## Validation

Use the GitHub Actions workflow named Trow WebView Android Build. It builds the debug APK on a GitHub-hosted Ubuntu runner and uploads the artifact.

A successful Gradle build is not a substitute for installing and testing the APK on Android 10. Follow docs/TESTING.md and record the WebView provider version.

## Extension changes

Validate archive paths, compressed and uncompressed sizes, manifest structure, script match patterns, and disabled-state behavior. Imported code is untrusted and executes in the page context. Preserve the install warning and do not claim that CRX publisher signatures are verified unless a real cryptographic verifier and test vectors are added.
