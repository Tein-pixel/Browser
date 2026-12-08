# Trow test checklist

Use at least one low-memory Android phone and one newer Android device. Record
Android version/API level, CPU ABI, RAM, free storage, Chromium version, and
build SHA. Do not claim Android-version support until the APK minSdkVersion has
been checked and installation has been tested on that API level.

## Install and startup
- [ ] Fresh install succeeds.
- [ ] App label is Trow.
- [ ] Package ID is com.browser.trow.
- [ ] Record minSdkVersion, targetSdkVersion, and versionName from the APK.
- [ ] Confirm the APK contains arm64-v8a native code.
- [ ] Verify the APK signature with apksigner.
- [ ] Verify the App Bundle signature with jarsigner.
- [ ] Cold launch and warm launch complete without crash.
- [ ] Install over a prior Trow build preserves data as intended.
- [ ] Uninstall removes Trow-owned app data as expected.

## Extension popup theme
- [ ] Verify an extension popup follows browser dark mode and does not flash white on first open.
- [ ] Verify popup content, permissions, and touch behavior in light, dark, and incognito modes.
- [ ] Verify popup remains usable after opening/closing multiple times.
- [ ] Verify ARM64 CFI flags appear in generated compiler configuration and smoke-test startup without CFI violations.
- [ ] Verify the APK declares minSdkVersion 29 or lower so it remains installable on Android 10.

## Launcher icon
- [ ] Confirm the standard launcher icon uses the supplied Trow artwork.
- [ ] Confirm adaptive icon masks do not crop or distort the artwork.
- [ ] Verify the installed icon at each relevant launcher density.
- [ ] Check Android themed monochrome icons separately; the automated PNG overlay does not validate that resource.

## Core browsing
- [ ] HTTP and HTTPS navigation.
- [ ] Address/search bar handles URLs, search terms, and malformed input.
- [ ] Back, forward, reload, stop, and tab switching.
- [ ] Multiple tabs survive background/foreground transitions.
- [ ] Browser handles orientation changes and keyboard resize.
- [ ] Downloads, file picker, uploads, and PDF links.
- [ ] Audio/video playback and fullscreen.
- [ ] External links and deep links.

## Extensions
- [ ] Open Chrome Web Store in its supported desktop layout.
- [ ] Install a known-good extension.
- [ ] Extension toolbar icon and popup work.
- [ ] Extension can be disabled, re-enabled, updated, and removed.
- [ ] Test at least two Manifest V3 extensions first, including one service-worker-based extension.
- [ ] Test one legacy Manifest V2 CRX from a trusted source; record it as legacy compatibility, not Chrome Web Store availability.
- [ ] Check extension permissions and incognito behavior.
- [ ] Verify browser startup and memory use with extensions disabled/enabled.
- [ ] Verify extension install sources and permission prompts; reject unsigned or tampered artifacts where required by upstream.

## Language and resources
- [ ] Browser interface strings are available in Indonesian and English.
- [ ] An unsupported Android system language falls back to English without blank labels or missing screens.
- [ ] Website content and page translations remain unaffected by the reduced browser UI locale set.

## Glass surface and motion
- [ ] Address/search field has the intended translucent tint and a thin outline in light mode.
- [ ] Address/search field has the intended darker translucent tint and readable text in dark mode.
- [ ] Incognito colours remain distinct and readable.
- [ ] URL focus, typing, suggestion dropdown, and focus-loss transitions remain smooth.
- [ ] No continuous shimmer, blur loop, or animation remains active while idle.
- [ ] Glass surface does not clip its rounded corners, hide touch targets, or reduce URL/security indicator legibility.
- [ ] The browser works without an API-31 RenderEffect dependency; the glass treatment is a tint and outline, not required backdrop blur.
- [ ] Check scrolling and toolbar motion for visible jank on a lower-memory device.

## Privacy and security
- [ ] Site permission prompts and persisted choices.
- [ ] Camera, microphone, location, and notification permissions.
- [ ] Private/incognito tabs do not leak into normal history.
- [ ] Clear browsing data works.
- [ ] Mixed content, unsafe downloads, and certificate errors behave safely.
- [ ] No unexpected network requests or telemetry are introduced by Trow code.

## Performance
- [ ] Cold-start and warm-start time.
- [ ] Scroll smoothness on long pages.
- [ ] Memory after 1, 5, and 10 tabs.
- [ ] Memory after installing and using extensions.
- [ ] Battery use during 30 minutes of browsing.
- [ ] Thermal behavior during video and multiple tabs.

Record results and attach logs/screenshots to the release candidate. A test
must not be marked as passed merely because the APK installed successfully.
