#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# shellcheck source=../engine.lock
source "$ROOT_DIR/engine.lock"

BUILD_DIR="${TROW_BUILD_DIR:-$ROOT_DIR/.build}"
if [[ "$BUILD_DIR" != /* ]]; then
  BUILD_DIR="$ROOT_DIR/$BUILD_DIR"
fi
mkdir -p "$BUILD_DIR"
BUILD_DIR="$(cd "$BUILD_DIR" && pwd)"
RELEASE_DIR="$BUILD_DIR/engine/chromium/src/out/release"
SDK_DIR="$BUILD_DIR/engine/chromium/src/third_party/android_sdk/public"

[[ -d "$RELEASE_DIR" ]] || {
  echo "[trow-report] missing release directory: $RELEASE_DIR" >&2
  exit 1
}

AAPT="$(find "$SDK_DIR/build-tools" -type f -name aapt 2>/dev/null | sort -V | tail -n 1)"
[[ -n "$AAPT" && -x "$AAPT" ]] || {
  echo "[trow-report] Android aapt was not found under $SDK_DIR/build-tools" >&2
  exit 1
}

shopt -s nullglob
APKS=("$RELEASE_DIR"/*arm64-v8a.apk)
AABS=("$RELEASE_DIR"/*arm64-v8a.aab)
[[ ${#APKS[@]} -eq 1 && -s "${APKS[0]:-}" ]] || {
  echo "[trow-report] expected exactly one non-empty ARM64 APK" >&2
  exit 1
}
[[ ${#AABS[@]} -eq 1 && -s "${AABS[0]:-}" ]] || {
  echo "[trow-report] expected exactly one non-empty ARM64 AAB" >&2
  exit 1
}

APK="${APKS[0]}"
AAB="${AABS[0]}"
BADGING="$("$AAPT" dump badging "$APK")"
grep -Fq "package: name='$TROW_PACKAGE_ID'" <<< "$BADGING" || {
  echo "[trow-report] APK package ID does not match engine.lock" >&2
  exit 1
}
grep -Fq "application-label:'$TROW_APP_NAME'" <<< "$BADGING" || {
  echo "[trow-report] APK label does not match engine.lock" >&2
  exit 1
}

APK_BYTES="$(stat -c '%s' "$APK")"
AAB_BYTES="$(stat -c '%s' "$AAB")"
APK_MIB="$(awk -v n="$APK_BYTES" 'BEGIN { printf "%.1f", n / 1048576 }')"
AAB_MIB="$(awk -v n="$AAB_BYTES" 'BEGIN { printf "%.1f", n / 1048576 }')"
MAX_APK_MB="${TROW_APK_BUDGET_MB:-220}"
[[ "$MAX_APK_MB" =~ ^[1-9][0-9]*$ ]] || {
  echo "[trow-report] TROW_APK_BUDGET_MB must be a positive integer" >&2
  exit 2
}
MAX_APK_BYTES=$((MAX_APK_MB * 1024 * 1024))

(
  cd "$RELEASE_DIR"
  sha256sum "$(basename "$APK")" "$(basename "$AAB")" > SHA256SUMS.txt
)

SDK_INFO="$(printf '%s\n' "$BADGING" | grep -E "^(sdkVersion|targetSdkVersion|native-code):" | tr '\n' ' ')"
SUMMARY="$(cat <<EOF
## Trow ARM64 build report

- App: **$TROW_APP_NAME** (`$TROW_PACKAGE_ID`)
- Chromium: `$CHROMIUM_VERSION`
- ABI: `arm64-v8a`
- APK download size: **$APK_MIB MiB** ($APK_BYTES bytes)
- AAB size: **$AAB_MIB MiB** ($AAB_BYTES bytes)
- APK budget: $MAX_APK_MB MiB
- Android metadata: `$SDK_INFO`

### SHA-256

```text
$(cat "$RELEASE_DIR/SHA256SUMS.txt")
```
EOF
)"

if [[ "$APK_BYTES" -gt "$MAX_APK_BYTES" ]]; then
  echo "::warning title=Trow APK exceeds size target::ARM64 APK is $APK_MIB MiB; target is $MAX_APK_MB MiB. Review the largest packaged components before changing features."
  SUMMARY+=$'\n\n> **Size warning:** the APK exceeds the current target. This is a warning, not a false claim that the build failed.'
fi

echo "$SUMMARY"
if [[ -n "${GITHUB_STEP_SUMMARY:-}" ]]; then
  printf '%s\n' "$SUMMARY" >> "$GITHUB_STEP_SUMMARY"
fi

echo "[trow-report] largest native libraries (uncompressed APK entry sizes):"
python3 - "$APK" <<'PY'
from pathlib import Path
import sys
import zipfile

apk = Path(sys.argv[1])
with zipfile.ZipFile(apk) as archive:
    libraries = [
        (item.file_size, item.filename)
        for item in archive.infolist()
        if item.filename.endswith(".so")
    ]
for size, name in sorted(libraries, reverse=True)[:10]:
    print(f"  {size / 1048576:7.1f} MiB  {name}")
if not libraries:
    print("  (no native .so entries found)")
PY
