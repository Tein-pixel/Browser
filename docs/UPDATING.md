# Updating Trow's browser engine

Trow tracks a tested Titanium release rather than a moving branch. A daily
GitHub Actions workflow compares the pin with the latest public Titanium
release, the official Chromium Android Stable version reported by ChromiumDash,
and the latest helper-extension release. It also runs when engine pins change.

## Current engine compatibility status (8 December 2026)

The current lock is Titanium `v158.0.8127.107` / Chromium
`158.0.8127.107` with Vanadium `158.0.8127.107.0`.

Google's Chrome for Android release post dated 1 December 2026 announced
`158.0.8127.107` as the Stable release. The 2 December post announced
`159.0.8154.58` only as an **early-Stable rollout to a small percentage of
users**. The Trow pin `158.0.8127.107` therefore matches the broad Stable
release in the latest official Android release notes currently available.
Titanium's latest matching public release remains `v158.0.8127.107`, and its
source pins Vanadium `158.0.8127.107.0`. The corresponding Titanium/Vanadium
159 patch set was not available when checked.

**Release gate:** Keep the internally consistent 158 Titanium/Vanadium pin for
the production candidate. Track the 159 early-Stable rollout, but do not change
only the Chromium version or point at a moving branch. Rebase the complete
Titanium extension patch set and matching Vanadium security patches together,
then build the ARM64 APK/AAB and test extension flows and security-sensitive
browser paths before publishing.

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
6. Build the ARM64 APK and App Bundle on a provisioned Linux host (the current profile intentionally does not include a 32-bit ARM build).
7. Run the full device and extension test matrix in [TESTING.md](TESTING.md).
8. Publish a new Trow release only after the APK package ID, label, signatures,
   hashes, privacy permissions, and extension behavior have been verified.

Do not automatically move the pinned engine to a new upstream release. A
Chromium update can change APIs, build flags, security behavior, and extension
compatibility. Review and test the patch series before shipping it.
