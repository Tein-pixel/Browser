#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# shellcheck source=../engine.lock
source "$ROOT_DIR/engine.lock"
export TITANIUM_EXTENSION_SHA256 TITANIUM_EXTENSION_VERSION

BUILD_DIR="${TROW_BUILD_DIR:-$ROOT_DIR/.build}"
ENGINE_DIR="$BUILD_DIR/engine"
mkdir -p "$BUILD_DIR"

if [[ ! -d "$ENGINE_DIR/.git" ]]; then
  echo "[trow] cloning pinned browser upstream"
  git clone --filter=blob:none "$UPSTREAM_REPO" "$ENGINE_DIR"
fi

git -C "$ENGINE_DIR" fetch --depth 1 origin "$UPSTREAM_COMMIT"
git -C "$ENGINE_DIR" checkout --detach --force "$UPSTREAM_COMMIT"
git -C "$ENGINE_DIR" reset --hard "$UPSTREAM_COMMIT"

git -C "$ENGINE_DIR" submodule sync --recursive
git -C "$ENGINE_DIR" submodule update --init --recursive

if [[ ! -d "$ENGINE_DIR/vanadium/.git" && ! -f "$ENGINE_DIR/vanadium/.git" ]]; then
  echo "[trow] Vanadium submodule was not initialized" >&2
  exit 1
fi

git -C "$ENGINE_DIR/vanadium" fetch --tags --force
git -C "$ENGINE_DIR/vanadium" checkout --detach --force "$VANADIUM_COMMIT"

ACTUAL_VANADIUM_COMMIT="$(git -C "$ENGINE_DIR/vanadium" rev-parse HEAD)"
if [[ "$ACTUAL_VANADIUM_COMMIT" != "$VANADIUM_COMMIT" ]]; then
  echo "[trow] Vanadium pin mismatch: $ACTUAL_VANADIUM_COMMIT" >&2
  exit 1
fi

ACTUAL_VANADIUM_TAG="$(git -C "$ENGINE_DIR/vanadium" describe --tags --exact-match)"
if [[ "$ACTUAL_VANADIUM_TAG" != "$VANADIUM_TAG" ]]; then
  echo "[trow] Vanadium tag mismatch: expected $VANADIUM_TAG, got $ACTUAL_VANADIUM_TAG" >&2
  exit 1
fi

if [[ -z "${LOCAL_TEST_JKS:-}" || -z "${STORE_TEST_JKS:-}" ]]; then
  echo "Set LOCAL_TEST_JKS and STORE_TEST_JKS before building. See docs/BUILD.md." >&2
  exit 2
fi

bash export TROW_EXTENSION_CRX="$ENGINE_DIR/extensions/dist/titanium.crx"
bash "$ROOT_DIR/scripts/apply-branding.sh" "$ENGINE_DIR"

echo "[trow] building Chromium $CHROMIUM_VERSION for Android"
(
  cd "$ENGINE_DIR"
  chmod +x build.sh
  ./build.sh
)

RELEASE_DIR="$ENGINE_DIR/chromium/src/out/release"
SDK_DIR="$ENGINE_DIR/chromium/src/third_party/android_sdk/public"
if [[ ! -d "$RELEASE_DIR" ]]; then
  echo "Build completed without the expected release directory: $RELEASE_DIR" >&2
  exit 1
fi

AAPT="$(find "$SDK_DIR/build-tools" -type f -name aapt 2>/dev/null | sort -V | tail -n 1)"
if [[ -z "$AAPT" || ! -x "$AAPT" ]]; then
  echo "Could not find Android aapt under $SDK_DIR/build-tools" >&2
  exit 1
fi

shopt -s nullglob
APKS=("$RELEASE_DIR"/*arm64-v8a.apk "$RELEASE_DIR"/*armeabi-v7a.apk)
if [[ ${#APKS[@]} -eq 0 ]]; then
  echo "No ABI APKs were produced in $RELEASE_DIR" >&2
  exit 1
fi

for apk in "${APKS[@]}"; do
  BADGING="$("$AAPT" dump badging "$apk")"
  grep -Fq "package: name='$TROW_PACKAGE_ID'" <<< "$BADGING" || {
    echo "Unexpected package ID in $apk" >&2
    exit 1
  }
  grep -Fq "application-label:'$TROW_APP_NAME'" <<< "$BADGING" || {
    echo "Unexpected application label in $apk" >&2
    exit 1
  }
  sha256sum "$apk"
done

echo "[trow] verified package ID and app label for ${#APKS[@]} APK(s)"
echo "[trow] artifacts: $RELEASE_DIR"
