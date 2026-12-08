# Contributing to Trow

Trow is an Android browser built on the Android System WebView provider. The project targets Android 10+ and keeps its extension support deliberately limited to userscripts and selected JavaScript content scripts.

## Development requirements

- Java 17
- Gradle 8.11.1
- Android SDK platform 36 and build-tools 36.0.0
- Android Gradle Plugin 8.10.1

## Validate changes

Run the GitHub Actions workflow **Trow Android Build**. It runs Android lint, unit tests, builds the debug APK, checks its application ID and minimum SDK, and uploads a SHA-256 manifest.

For browser changes, follow [docs/TESTING.md](docs/TESTING.md). Do not describe a feature as working until it has been tested on a real Android device, preferably Android 10 and a newer WebView provider.

## Extension changes

- Keep userscript metadata parsing and content-script match rules explicit.
- Never expose an unrestricted JavaScript-to-native bridge to web content.
- Do not grant Chrome extension permissions or Android permissions to imported scripts.
- Keep archive size, expansion, entry-count, and path checks.
- Make unsupported APIs visible to users before they install a package.
- Do not claim full Chrome Web Store, Manifest V2, Manifest V3, or Tampermonkey compatibility.

## Performance

Prefer one active WebView and low-cost native UI until device measurements justify a more complex tab lifecycle. Avoid permanent background services, telemetry, continuous animations, and large dependencies without a measured user benefit.
