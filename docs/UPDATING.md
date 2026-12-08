# Updating Trow's browser engine

Trow tracks a tested Titanium release rather than a moving branch. A daily
GitHub Actions workflow compares the pin with the latest public Titanium
release, the official Chromium Android Stable version reported by ChromiumDash,
and the latest helper-extension release. It also runs when engine pins change.

## Current engine compatibility status (8 December 2026)

The current lock is Titanium `v158.0.8127.107` / Chromium
`158.0.8127.107` with Vanadium `158.0.8127.107.0`.

Google's Chrome for Android release post dated 2 December 2026 reports
Chrome `159.0.8154.58` as an early Stable rollout, and ChromiumDash reported
that same Android Stable version during Trow's update-check run on
8 December 2026. Titanium's latest published release at that time remains
`v158.0.8127.107`. The Titanium source commit pins the Vanadium 158 tag.
The corresponding Vanadium tag `159.0.8154.58.0` was not present when checked.

**Release gate:** Trow remains pinned to the last internally matching
Titanium/Vanadium source set. Do not change only the Chromium version or point
at a moving branch. Keep the 159 rebase open until Titanium's extension patches
and a matching Vanadium security patch set are available, then rebase and test
both Android ABIs, extension flows, and security-sensitive browser paths before
publishing a Trow release.

The daily updater workflow records future changes and warns when Chromium
Android Stable advances beyond the pinned engine.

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
