#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
# shellcheck source=../engine.lock
source "$ROOT_DIR/engine.lock"

fail() {
  echo "[trow-validate] ERROR: $*" >&2
  exit 1
}

[[ "$UPSTREAM_COMMIT" =~ ^[0-9a-f]{40}$ ]] || fail "invalid Titanium commit pin"
[[ "$VANADIUM_COMMIT" =~ ^[0-9a-f]{40}$ ]] || fail "invalid Vanadium commit pin"
[[ "$UPSTREAM_TAG" == "v$CHROMIUM_VERSION" ]] || fail "Titanium tag and Chromium version pins disagree"
[[ "$TITANIUM_EXTENSION_COMMIT" =~ ^[0-9a-f]{40}$ ]] || fail "invalid extension source commit pin"
[[ "$TITANIUM_EXTENSION_SHA256" =~ ^[0-9a-f]{64}$ ]] || fail "invalid extension SHA-256 pin"
[[ "$TROW_PACKAGE_ID" =~ ^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$ ]] || fail "invalid Android package ID"
[[ "$TROW_PACKAGE_ID" == "com.browser.trow" ]] || fail "unexpected application ID"
[[ "$TROW_APP_NAME" == "Trow" ]] || fail "unexpected app label"
[[ "$VANADIUM_TAG" == "$CHROMIUM_VERSION.0" ]] || fail "Vanadium and Chromium version pins disagree"
[[ -s "$ROOT_DIR/branding/trow-logo.webp.b64" ]] || fail "launcher artwork source is missing"
[[ "$(base64 --decode "$ROOT_DIR/branding/trow-logo.webp.b64" | sha256sum | awk '{print $1}')" == "ea40f4159da1022b059499a540f970238d410ac8f0a552518aa72d943ea61263" ]] || fail "launcher artwork checksum mismatch"
command -v convert >/dev/null 2>&1 || fail "ImageMagick convert is required for launcher icon tests"
command -v identify >/dev/null 2>&1 || fail "ImageMagick identify is required for launcher icon tests"
[[ "$(base64 --decode "$ROOT_DIR/branding/trow-logo.webp.b64" | identify -format "%wx%h" -)" == "256x256" ]] || fail "launcher artwork must be 256x256"

for script in "$ROOT_DIR"/scripts/*.sh; do
  [[ -f "$script" ]] || continue
  bash -n "$script" || fail "shell syntax check failed: $script"
done

BUILD_SCRIPT="$ROOT_DIR/scripts/build-trow.sh"
grep -Fq 'trap cleanup_signing_material EXIT' "$BUILD_SCRIPT" || fail "signing cleanup trap is missing"
grep -Fq 'native-code:' "$BUILD_SCRIPT" || fail "APK ABI verification is missing"
grep -Fq 'apksigner' "$BUILD_SCRIPT" || fail "APK signature verification is missing"
grep -Fq 'min_sdk > 29' "$BUILD_SCRIPT" || fail "Android 10 minimum-SDK gate is missing"
grep -Fq 'jarsigner' "$BUILD_SCRIPT" || fail "App Bundle signature verification is missing"
grep -Fq '"chrome_pgo_phase": "2"' "$ROOT_DIR/scripts/apply-branding.sh" || fail "ARM64 PGO profile is not enabled"
grep -Fq '"use_thin_lto": "true"' "$ROOT_DIR/scripts/apply-branding.sh" || fail "ThinLTO required by the ARM64 CFI profile is not enabled"
grep -Fq '"generate_linker_map": "false"' "$ROOT_DIR/scripts/apply-branding.sh" || fail "temporary linker-map generation is not disabled"
grep -Fq 'checkout_pgo_profiles' "$ROOT_DIR/scripts/apply-branding.sh" || fail "Chromium PGO profile checkout is not enabled"
[[ -f "$ROOT_DIR/scripts/report-artifacts.sh" ]] || fail "artifact report script is missing"

bash "$ROOT_DIR/scripts/test-branding.sh"

echo "[trow-validate] project configuration and regression tests passed"
