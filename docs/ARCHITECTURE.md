# Trow architecture

## Build model

Trow uses a pinned upstream source tree instead of embedding Android WebView.
The upstream Chromium build contains the browser runtime and the extension
patches. The wrapper in this repository fetches that source, applies Trow's
small branding overlay, and invokes the upstream Android build.

```text
Trow repository
  ├─ engine.lock                 pinned upstream revisions and app id
  ├─ scripts/build-trow.sh       fetch, pin, brand, build, verify
  ├─ scripts/apply-branding.sh   app id, app label, launcher icon
  └─ branding/icon.svg           original Trow launcher mark
          |
          v
Titanium Browser for Android
  ├─ Vanadium patch series       security hardening over Chromium
  ├─ Titanium patch series       mobile extension support and browser changes
  ├─ Chromium source             Blink, V8, network stack, Android browser
  └─ Android package             com.browser.trow
          |
          v
Trow ARM64 APK + ARM64 AAB
```

## Why not Android WebView

Android WebView is a web rendering component. It does not provide a complete
Chrome extension host, extension service worker lifecycle, Chrome Web Store
installation flow, or the browser-side extension APIs that this project needs.
A plain WebView wrapper would therefore fail the main product requirement.

## Extension compatibility

The upstream browser patch set documents:
- installation from Chrome Web Store, Opera Add-ons, and Edge Add-ons;
- loading unpacked extensions through `chrome://extensions` for development;
- legacy Manifest V2 compatibility;
- extension toolbar and popup integration.

Manifest V3 is Trow's primary compatibility target. Chrome removed remaining
Manifest V2 extensions from the Chrome Web Store on 31 August 2026, and Chrome
138/139 retired the standard MV2 path. Titanium carries patches that retain
legacy MV2 capability, but that does not restore MV2 listings to the Chrome Web
Store. Treat MV2 as best-effort for trusted local CRX packages only. See the
[official Chrome deprecation timeline](https://developer.chrome.com/docs/extensions/develop/migrate/mv2-deprecation-timeline).

Extension compatibility is not universal. An extension can still fail when it
depends on unsupported desktop-only APIs, desktop UI assumptions, native
messaging hosts, or services unavailable on Android. The acceptance tests must
cover Manifest V3 first, then legacy Manifest V2 CRX samples separately.

The bundled helper extension is pinned to Titanium Extension v0.0.1 and
source commit ae324ca7c199348f6c4c20bf15474097900b5b91. Its CRX is checked
against the published SHA-256 digest during the build. It is an upstream
component, not a Trow-authored extension; its GPL-2.0 source remains available
from the linked public repository. Its branding and responsibilities must be
reviewed before a public Trow release.

## Performance strategy

Performance work must be evidence-led:
1. Establish cold-start, warm-start, page-load, scroll, memory, and battery
   baselines on at least one low-memory device and one modern device.
2. Avoid adding background services, telemetry, sync, or always-on work without
   a measured user benefit.
3. Keep tab lifecycle, renderer process, cache, and extension costs visible in
   profiling. Extensions are a user-controlled source of extra memory usage.
4. Do not disable Chromium security features simply to improve benchmark scores.
5. Re-run the device matrix after every Chromium or Vanadium update.
6. Keep startup, tab restoration, and extension lifecycle behavior unchanged
   unless profiling identifies a specific bottleneck and extension regression
   tests pass after the change.
7. Use the Trow-tinted translucent address-bar surface with a fine 1dp outline.
   Keep the rest of the browser window opaque; do not add full-screen blur or
   stacked translucent panels.
8. Preserve Chromium's existing toolbar focus/theme transitions. Do not add
   continuous decorative motion, expensive blur masks, or background animations.
   Any new motion must be short, purposeful, and respect system animation and
   accessibility settings where supported.

## Update policy

The versions in `engine.lock` are pinned. An upstream update is a deliberate
change: update the source commit and matching Vanadium commit/tag together,
build the ARM64 APK and App Bundle, review upstream changes, then run all tests in
[TESTING.md](TESTING.md). Do not track a moving `main` branch in release builds.
