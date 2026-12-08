# Updating Trow's browser engine

Trow tracks a tested Titanium release rather than a moving branch. A daily
GitHub Actions workflow compares the pin with the latest public Titanium
release, the official Chromium Android Stable version reported by ChromiumDash,
and the latest helper-extension release. It also runs when engine pins change.

## Manual update procedure

1. Review the new [Titanium release](https://github.com/jqssun/android-titanium-browser/releases)
   and the corresponding Chromium Android stable release notes.
2. Inspect the upstream commit and confirm its `vanadium` gitlink points to the
   exact Vanadium commit/tag chosen for the update.
3. Confirm the Vanadium tag is signed and that its version matches the
   Chromium release.
4. Update the Titanium release tag and commit, Vanadium commit/tag, Chromium
   version, and helper extension source/asset pins in `engine.lock`.
5. Run `bash scripts/validate-project.sh`.
6. Build both `armeabi-v7a` and `arm64-v8a` APKs on a provisioned Linux host.
7. Run the full device and extension test matrix in [TESTING.md](TESTING.md).
8. Publish a new Trow release only after the APK package ID, label, signatures,
   hashes, privacy permissions, and extension behavior have been verified.

Do not automatically move the pinned engine to a new upstream release. A
Chromium update can change APIs, build flags, security behavior, and extension
compatibility. Review and test the patch series before shipping it.
