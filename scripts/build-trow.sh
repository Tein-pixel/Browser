#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# shellcheck source=../engine.lock
source "$ROOT_DIR/engine.lock"
export TITANIUM_EXTENSION_SHA256 TITANIUM_EXTENSION_VERSION

BUILD_DIR="${TROW_BUILD_DIR:-$ROOT_DIR/.build}"
ENGINE_DIR="$BUILD_DIR/engine"
mkdir -p "$BUILD_DIR"

# Chromium's supported Android build host is Linux x86-64. Fail early before
# downloading the very large Chromium checkout when the runner is undersized.
if [[ "$(uname -s)" != "Linux" || "$(uname -m)" != "x86_64" ]]; then
  echo "[trow] Chromium Android builds require an x86-64 Linux host." >&2
  exit 2
fi
if [[ "$ROOT_DIR" == *" "* || "$BUILD_DIR" == *" "* ]]; then
  echo "[trow] Build paths must not contain spaces." >&2
  exit 2
fi
MIN_RAM_GB="${TROW_MIN_RAM_GB:-8}"
MIN_FREE_GB="${TROW_MIN_FREE_GB:-100}"
if [[ ! -r /proc/meminfo ]]; then
  echo "[trow] Cannot read /proc/meminfo to verify build memory." >&2
  exit 2
fi
TOTAL_RAM_KB="$(awk '/^MemTotal:/ { print $2; exit }' /proc/meminfo)"
if [[ -z "$TOTAL_RAM_KB" || "$TOTAL_RAM_KB" -lt $((MIN_RAM_GB * 1024 * 1024)) ]]; then
  echo "[trow] At least ${MIN_RAM_GB} GiB RAM is required; detected ${TOTAL_RAM_KB:-unknown} kB." >&2
  exit 2
fi
AVAILABLE_GB="$(df -BG --output=avail "$BUILD_DIR" | tail -n 1 | tr -dc '0-9')"
if [[ -z "$AVAILABLE_GB" || "$AVAILABLE_GB" -lt "$MIN_FREE_GB" ]]; then
  echo "[trow] At least ${MIN_FREE_GB} GiB free disk space is required at $BUILD_DIR; detected ${AVAILABLE_GB:-unknown} GiB." >&2
  exit 2
fi
if [[ -z "${LOCAL_TEST_JKS:-}" || -z "${STORE_TEST_JKS:-}" ]]; then
  echo "Set LOCAL_TEST_JKS and STORE_TEST_JKS before the build. See docs/BUILD.md." >&2
  exit 2
fi

if [[ ! -d "$ENGINE_DIR/.git" ]]; then
  echo "[trow] cloning pinned browser upstream"
  if [[ -e "$ENGINE_DIR" ]]; then
    rm -rf "$ENGINE_DIR"
  fi
  git clone --filter=blob:none "$UPSTREAM_REPO" "$ENGINE_DIR"
fi

if git -C "$ENGINE_DIR" remote get-url origin >/dev/null 2>&1; then
  git -C "$ENGINE_DIR" remote set-url origin "$UPSTREAM_REPO"
else
  git -C "$ENGINE_DIR" remote add origin "$UPSTREAM_REPO"
fi
git -C "$ENGINE_DIR" fetch --depth 1 origin "$UPSTREAM_COMMIT"
git -C "$ENGINE_DIR" fetch --depth 1 origin "refs/tags/$UPSTREAM_TAG:refs/tags/$UPSTREAM_TAG"
ACTUAL_UPSTREAM_TAG_COMMIT="$(git -C "$ENGINE_DIR" rev-parse "refs/tags/$UPSTREAM_TAG^{commit}")"
if [[ "$ACTUAL_UPSTREAM_TAG_COMMIT" != "$UPSTREAM_COMMIT" ]]; then
  echo "[trow] Titanium release tag does not match the pinned source commit." >&2
  echo "[trow] tag resolves to $ACTUAL_UPSTREAM_TAG_COMMIT, configured $UPSTREAM_COMMIT" >&2
  exit 1
fi
git -C "$ENGINE_DIR" checkout --detach --force "$UPSTREAM_COMMIT"
git -C "$ENGINE_DIR" reset --hard "$UPSTREAM_COMMIT"

git -C "$ENGINE_DIR" submodule sync --recursive
git -C "$ENGINE_DIR" submodule update --init --recursive

EXPECTED_VANADIUM_COMMIT="$(git -C "$ENGINE_DIR" ls-tree "$UPSTREAM_COMMIT" vanadium | awk '{print $3}')"
if [[ "$EXPECTED_VANADIUM_COMMIT" != "$VANADIUM_COMMIT" ]]; then
  echo "[trow] engine.lock Vanadium pin does not match the Titanium source gitlink." >&2
  echo "[trow] expected $EXPECTED_VANADIUM_COMMIT, configured $VANADIUM_COMMIT" >&2
  exit 1
fi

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

export TROW_EXTENSION_CRX="$ENGINE_DIR/extensions/dist/titanium.crx"
bash "$ROOT_DIR/scripts/apply-branding.sh" "$ENGINE_DIR"

echo "[trow] building Chromium $CHROMIUM_VERSION for Android"
# Avoid accidentally accepting an APK left by an earlier failed build.
rm -f "$ENGINE_DIR/chromium/src/out/release/"*.apk "$ENGINE_DIR/chromium/src/out/release/"*.aab
(
  cd "$ENGINE_DIR"
  chmod +x build.sh
  bash -e ./build.sh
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
ARM64_APKS=("$RELEASE_DIR"/*arm64-v8a.apk)
ARMV7_APKS=("$RELEASE_DIR"/*armeabi-v7a.apk)
if [[ ${#ARM64_APKS[@]} -ne 1 || ${#ARMV7_APKS[@]} -ne 1 ]]; then
  echo "Expected one arm64-v8a APK and one armeabi-v7a APK in $RELEASE_DIR" >&2
  printf 'Found: %s arm64, %s armv7\n' "${#ARM64_APKS[@]}" "${#ARMV7_APKS[@]}" >&2
  exit 1
fi
APKS=("${ARM64_APKS[0]}" "${ARMV7_APKS[0]}")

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
  grep -Fq "versionName='$CHROMIUM_VERSION'" <<< "$BADGING" || {
    echo "Unexpected engine version in $apk" >&2
    exit 1
  }
  sha256sum "$apk"
done

echo "[trow] verified package ID, app label, engine version, and both Android ABIs"
echo "[trow] artifacts: $RELEASE_DIR"
