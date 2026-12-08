#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENGINE_DIR="${1:-}"
if [[ -z "$ENGINE_DIR" || ! -d "$ENGINE_DIR" ]]; then
  echo "Usage: $0 /path/to/android-titanium-browser" >&2
  exit 2
fi

# shellcheck source=../engine.lock
source "$ROOT_DIR/engine.lock"

python3 - "$ENGINE_DIR/args.gn" "$TROW_PACKAGE_ID" <<'PY'
from pathlib import Path
import re
import sys

path = Path(sys.argv[1])
package_id = sys.argv[2]
if not path.is_file():
    raise SystemExit(f"Missing GN args file: {path}")
text = path.read_text(encoding="utf-8")
pattern = r'(?m)^chrome_public_manifest_package\s*=\s*"[^"]+"$'
updated, count = re.subn(
    pattern,
    f'chrome_public_manifest_package = "{package_id}"',
    text,
)
if count != 1:
    raise SystemExit(
        f"Expected exactly one chrome_public_manifest_package setting in {path}; found {count}"
    )
path.write_text(updated, encoding="utf-8")
PY

install -m 0644 "$ROOT_DIR/branding/icon.svg" "$ENGINE_DIR/res/icon.svg"

# Pin the helper extension download rather than following a mutable latest URL.
python3 - "$ENGINE_DIR/.gclient" "$TITANIUM_EXTENSION_VERSION" <<'PY'
from pathlib import Path
import sys

path = Path(sys.argv[1])
version = sys.argv[2]
old = "https://github.com/jqssun/android-titanium-extension/releases/latest/download/titanium.crx"
new = f"https://github.com/jqssun/android-titanium-extension/releases/download/{version}/titanium.crx"
text = path.read_text(encoding="utf-8")
if text.count(old) != 1:
    raise SystemExit(f"Expected one mutable extension URL in {path}")
path.write_text(text.replace(old, new), encoding="utf-8")
PY
grep -Fq "releases/download/${TITANIUM_EXTENSION_VERSION}/titanium.crx" "$ENGINE_DIR/.gclient"


PATCH_FILE="$ENGINE_DIR/patch.sh"
if [[ ! -f "$PATCH_FILE" ]]; then
  echo "Missing upstream patch script: $PATCH_FILE" >&2
  exit 1
fi

if ! grep -q "TROW_BRANDING_PATCH_BEGIN" "$PATCH_FILE"; then
  cat >> "$PATCH_FILE" <<'TROW_PATCH'
# TROW_BRANDING_PATCH_BEGIN
python3 - <<'TROW_PY' || exit 1
from pathlib import Path
import re

manifest = Path("chrome/android/java/AndroidManifest.xml")
if not manifest.is_file():
    raise SystemExit(f"Missing Chromium Android manifest: {manifest}")
source = manifest.read_text(encoding="utf-8")
match = re.search(r"<application\b[^>]*>", source, flags=re.S)
if not match:
    raise SystemExit("Could not find the application element in AndroidManifest.xml")
tag = match.group(0)
tag_new, count = re.subn(
    r'android:label\s*=\s*(["\']).*?\1',
    'android:label="Trow"',
    tag,
    count=1,
    flags=re.S,
)
if count == 0:
    tag_new = tag[:-1] + ' android:label="Trow">'
source = source[:match.start()] + tag_new + source[match.end():]
manifest.write_text(source, encoding="utf-8")
print("[trow] set Android application label to Trow")
TROW_PY
python3 - <<'TROW_VERIFY' || exit 1
from pathlib import Path
import hashlib
import os

path = Path(os.environ["TROW_EXTENSION_CRX"])
expected = os.environ["TITANIUM_EXTENSION_SHA256"]
if not path.is_file():
    raise SystemExit(f"[trow] missing bundled extension: {path}")
actual = hashlib.sha256(path.read_bytes()).hexdigest()
if actual != expected:
    raise SystemExit(f"[trow] extension checksum mismatch: expected {expected}, got {actual}")
print("[trow] verified pinned Titanium extension artifact")
TROW_VERIFY
# TROW_BRANDING_PATCH_END
TROW_PATCH
fi

grep -Fq "chrome_public_manifest_package = \"${TROW_PACKAGE_ID}\"" "$ENGINE_DIR/args.gn"
echo "[trow] branding overlay applied: $TROW_PACKAGE_ID"
