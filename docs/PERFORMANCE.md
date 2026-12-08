# Trow performance strategy

The system WebView is used instead of bundling a full Chromium engine. This avoids shipping a second renderer/browser runtime in the APK; the actual browser engine and its memory consumption still belong to the Android WebView provider and must be measured on-device.

Current lightweight choices:
- Keep one active WebView and store tab URLs rather than keeping multiple renderer instances alive.
- Avoid permanent background services, telemetry, sync loops, and animated effects.
- Keep the extension runtime idle until a page navigation is prepared.
- Register only extension scripts that match the destination URL and exact origin.
- Cap import file size, file count, per-entry size, and total extracted bytes.
- Use the platform download service rather than writing a custom background downloader.

No RAM, battery, FPS, or APK-size benchmark is claimed yet. Record measurements on the target Android 10 phone and at least one newer device before changing WebView cache, renderer, or tab lifecycle settings.
