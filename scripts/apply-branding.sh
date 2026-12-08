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

settings = {
    "chrome_public_manifest_package": f'"{package_id}"',
    "target_cpu": '"arm64"',
    "is_official_build": "true",
    "is_debug": "false",
    "is_component_build": "false",
    "is_java_debug": "false",
    "symbol_level": "0",
    "blink_symbol_level": "0",
    "v8_symbol_level": "0",
    "is_cfi": "true",
    "use_cfi_cast": "true",
    "use_thin_lto": "true",
    "chrome_pgo_phase": "2",
    "generate_linker_map": "false",
}
for key, value in settings.items():
    pattern = re.compile(rf"(?m)^{re.escape(key)}\s*=\s*[^\r\n]+$")
    updated, count = pattern.subn(f"{key} = {value}", text)
    if count == 1:
        text = updated
    elif count == 0:
        text = text.rstrip() + f"\n{key} = {value}\n"
    else:
        raise SystemExit(f"Expected at most one {key} setting in {path}; found {count}")

path.write_text(text, encoding="utf-8")
print("[trow] configured ARM64-only release with native debug symbols stripped")
PY

grep -Fq "checkout_pgo_profiles" "$ENGINE_DIR/.gclient" || {
  echo "[trow] Chromium PGO profile checkout is not enabled in the pinned upstream .gclient." >&2
  exit 1
}

install -m 0644 "$ROOT_DIR/branding/icon.svg" "$ENGINE_DIR/res/icon.svg"
install -m 0644 "$ROOT_DIR/branding/trow-logo.webp.b64" "$ENGINE_DIR/res/trow-logo.webp.b64"
base64 --decode "$ENGINE_DIR/res/trow-logo.webp.b64" > "$ENGINE_DIR/res/trow-logo.webp"
[[ "$(sha256sum "$ENGINE_DIR/res/trow-logo.webp" | awk '{print $1}')" == "ea40f4159da1022b059499a540f970238d410ac8f0a552518aa72d943ea61263" ]] || {
  echo "[trow] launcher artwork checksum mismatch" >&2
  exit 1
}

# Pin the helper extension download rather than following a mutable latest URL.
python3 - "$ENGINE_DIR/.gclient" "$TITANIUM_EXTENSION_VERSION" <<'PY'
from pathlib import Path
import sys

path = Path(sys.argv[1])
version = sys.argv[2]
old = "https://github.com/jqssun/android-titanium-extension/releases/latest/download/titanium.crx"
new = f"https://github.com/jqssun/android-titanium-extension/releases/download/{version}/titanium.crx"
text = path.read_text(encoding="utf-8")
old_count = text.count(old)
new_count = text.count(new)
if old_count == 1 and new_count == 0:
    text = text.replace(old, new)
elif old_count == 0 and new_count == 1:
    pass  # Already pinned: make the overlay safely repeatable.
else:
    raise SystemExit(
        f"Expected exactly one old or pinned extension URL in {path}; "
        f"found old={old_count}, pinned={new_count}"
    )
path.write_text(text, encoding="utf-8")
PY
grep -Fq "releases/download/${TITANIUM_EXTENSION_VERSION}/titanium.crx" "$ENGINE_DIR/.gclient"


# Make the upstream build script repeatable on persistent build machines.
python3 - "$ENGINE_DIR/build.sh" <<'PY'
from pathlib import Path
import sys

path = Path(sys.argv[1])
text = path.read_text(encoding="utf-8")
marker = "# TROW_BUILD_REPRODUCIBILITY_PATCH_BEGIN"
if marker in text:
    print("[trow] upstream build reproducibility patch already present")
    raise SystemExit(0)
replacements = [
    (
        "git clone --depth 1 https://chromium.googlesource.com/chromium/tools/depot_tools.git",
        "if [ ! -d depot_tools/.git ]; then\n"
        "    rm -rf depot_tools\n"
        "    git clone --depth 1 https://chromium.googlesource.com/chromium/tools/depot_tools.git depot_tools\n"
        "fi",
    ),
    (
        "git init\ngit remote add origin $CHROMIUM_SOURCE\ngit fetch --depth 1 $CHROMIUM_SOURCE +refs/tags/$VERSION:chromium_$VERSION",
        "git init\n"
        "if git remote get-url origin >/dev/null 2>&1; then\n"
        "    git remote set-url origin \"$CHROMIUM_SOURCE\"\n"
        "else\n"
        "    git remote add origin \"$CHROMIUM_SOURCE\"\n"
        "fi\n"
        "git fetch --depth 1 \"$CHROMIUM_SOURCE\" +refs/tags/$VERSION:refs/tags/$VERSION",
    ),
    (
        "git checkout $VERSION\ncp $SCRIPT_DIR/.gclient ../.gclient",
        "git am --abort 2>/dev/null || true\n"
        "git reset --hard \"$VERSION\"\n"
        "git checkout \"$VERSION\"\n"
        "git config user.name \"Trow Build\"\n"
        "git config user.email \"trow-build@users.noreply.github.com\"\n"
        "cp $SCRIPT_DIR/.gclient ../.gclient",
    ),
    (
        "autoninja -C out/Default chrome_public_apk\n"
        "mv $(find out/Default/apks -name 'Chrome*.apk') out/tmp/$VERSION-armeabi-v7a.apk\n"
        "sed -i 's/target_cpu = \"arm\"/target_cpu = \"arm64\"/' out/Default/args.gn\n"
        "autoninja -C out/Default chrome_public_apk chrome_public_bundle",
        "# TROW_ARM64_ONLY_BUILD\n"
        "autoninja -C out/Default chrome_public_apk chrome_public_bundle",
    ),
    (
        "sign_apk out/tmp/$VERSION-armeabi-v7a.apk out/release/$VERSION-armeabi-v7a.apk\n"
        "sign_apk out/tmp/$VERSION-arm64-v8a.apk out/release/$VERSION-arm64-v8a.apk",
        "sign_apk out/tmp/$VERSION-arm64-v8a.apk out/release/$VERSION-arm64-v8a.apk",
    ),
]
for old, new in replacements:
    count = text.count(old)
    if count != 1:
        raise SystemExit(f"Expected one upstream build fragment in {path}; found {count}: {old!r}")
    text = text.replace(old, new, 1)
text = marker + "\n" + text
path.write_text(text, encoding="utf-8")
print("[trow] hardened upstream build script for repeatable builds")
PY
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
python3 - <<'TROW_PRODUCT' || exit 1
from pathlib import Path
import re

path = Path("chrome/app/google_chrome_strings.grd")
if not path.is_file():
    raise SystemExit(f"Missing Chromium product strings: {path}")
source = path.read_text(encoding="utf-8")
for name, value in (
    ("IDS_PRODUCT_NAME", "Trow"),
    ("IDS_SHORT_PRODUCT_NAME", "Trow"),
):
    pattern = re.compile(
        rf'(<message\b(?=[^>]*\bname="{name}")[^>]*>).*?(</message>)',
        re.S,
    )
    updated, count = pattern.subn(
        lambda match: match.group(1) + "\n          " + value + "\n        " + match.group(2),
        source,
        count=1,
    )
    if count != 1:
        raise SystemExit(f"Expected exactly one {name} message in {path}; found {count}")
    source = updated
path.write_text(source, encoding="utf-8")
print("[trow] set Chromium product names to Trow")
TROW_PRODUCT
python3 - <<'TROW_LOCALES' || exit 1
from pathlib import Path
import re

path = Path("build/config/locales.gni")
if not path.is_file():
    raise SystemExit(f"Missing Chromium locale configuration: {path}")
source = path.read_text(encoding="utf-8")
pattern = re.compile(
    r'(?m)^([ \t]*)platform_pak_locales\s*=\s*all_chrome_locales$'
)
updated, count = pattern.subn(
    lambda match: match.group(1) + 'platform_pak_locales = [ "en-US", "id" ]',
    source,
)
expected = 'platform_pak_locales = [ "en-US", "id" ]'
if count == 1:
    path.write_text(updated, encoding="utf-8")
elif count == 0 and updated.count(expected) == 1:
    pass  # Already reduced: make the patch repeatable.
else:
    raise SystemExit(
        f"Expected one standard or one Trow Android locale list in {path}; "
        f"found standard={count}, trow={updated.count(expected)}"
    )
print("[trow] limited packaged Android UI locales to en-US and id")
TROW_LOCALES
python3 - <<'TROW_GLASS' || exit 1
from pathlib import Path

def replace_once(path_text: str, old: str, new: str) -> None:
    path = Path(path_text)
    if not path.is_file():
        raise SystemExit(f"[trow] missing glass UI resource: {path}")
    source = path.read_text(encoding="utf-8")
    if new in source:
        return  # Already patched: keep the branding overlay repeatable.
    count = source.count(old)
    if count != 1:
        raise SystemExit(
            f"[trow] expected one glass UI anchor in {path}; found {count}"
        )
    path.write_text(source.replace(old, new, 1), encoding="utf-8")

replace_once(
    "components/browser_ui/widget/android/java/res/color/toolbar_text_box_bg_color.xml",
    '<item android:color="?attr/colorSurfaceContainerHigh"/>',
    '<item android:color="#D9E9EFF7"/>',
)
replace_once(
    "components/browser_ui/widget/android/java/res/color-night/toolbar_text_box_bg_color.xml",
    '<item android:color="?attr/colorSurfaceContainerHighest"/>',
    '<item android:color="#CC1C222B"/>',
)

background_old = (
    '<solid android:color="@color/toolbar_text_box_bg_color"/>\n'
    '    <size'
)
background_new = (
    '<solid android:color="@color/toolbar_text_box_bg_color"/>\n'
    '    <stroke android:width="1dp" android:color="?attr/colorOutlineVariant"/>\n'
    '    <size'
)
replace_once(
    "components/browser_ui/widget/android/java/res/drawable/modern_toolbar_text_box_background.xml",
    background_old,
    background_new,
)
replace_once(
    "components/browser_ui/widget/android/java/res/drawable/modern_toolbar_input_field_background.xml",
    background_old,
    background_new,
)
print("[trow] applied low-overdraw liquid-glass omnibox surface")
TROW_GLASS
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
python3 - <<'TROW_EXTENSION_POPUP' || exit 1
from pathlib import Path
import re

path = Path(
    "chrome/browser/ui/android/toolbar/java/src/org/chromium/chrome/browser/"
    "toolbar/extensions/ExtensionActionPopup.java"
)
if not path.is_file():
    raise SystemExit(f"[trow] missing extension popup source: {path}")
source = path.read_text(encoding="utf-8")

# Let extension popups inherit the browser's current light/dark color scheme.
theming_anchor = ".setSelectionDropdownMenuDelegate(selectionDropdownMenuDelegate)"
if ".setSupportTheming(true)" not in source:
    count = source.count(theming_anchor)
    if count != 1:
        raise SystemExit(
            f"[trow] expected one extension popup theming anchor in {path}; found {count}"
        )
    source = source.replace(
        theming_anchor,
        theming_anchor + ".setSupportTheming(true)",
        1,
    )

# Reuse one night-aware background color for both the WebView and popup window.
if "ThinWebViewConstraints constraints =" not in source:
    match = re.search(r"(?m)^([ \t]*)mThinWebView\s*=", source)
    if not match:
        raise SystemExit(f"[trow] expected one mThinWebView assignment in {path}")
    indent = match.group(1)
    declaration = (
        indent + "ThinWebViewConstraints constraints = new ThinWebViewConstraints();\n"
        + indent
        + "constraints.backgroundColor = activity.getColor(R.color.default_bg_color_baseline);\n"
    )
    source = source[:match.start()] + declaration + source[match.start():]

constructor_old = "activity, new ThinWebViewConstraints(), mPopupWindowAndroid)"
constructor_new = "activity, constraints, mPopupWindowAndroid)"
if constructor_old in source:
    if source.count(constructor_old) != 1:
        raise SystemExit(f"[trow] ambiguous extension popup WebView constructor in {path}")
    source = source.replace(constructor_old, constructor_new, 1)
elif constructor_new not in source:
    raise SystemExit(f"[trow] extension popup WebView constraints were not patched in {path}")

white_background = "new ColorDrawable(Color.WHITE)"
themed_background = "new ColorDrawable(constraints.backgroundColor)"
if white_background in source:
    if source.count(white_background) != 1:
        raise SystemExit(f"[trow] ambiguous extension popup white background in {path}")
    source = source.replace(white_background, themed_background, 1)
elif themed_background not in source:
    raise SystemExit(f"[trow] extension popup window background was not patched in {path}")

source = re.sub(r"(?m)^import android\.graphics\.Color;\n", "", source)
required = (
    ".setSupportTheming(true)",
    "ThinWebViewConstraints constraints = new ThinWebViewConstraints();",
    "constraints.backgroundColor = activity.getColor(R.color.default_bg_color_baseline);",
    constructor_new,
    themed_background,
)
for token in required:
    if token not in source:
        raise SystemExit(f"[trow] extension popup patch verification failed: {token}")
if "new ColorDrawable(Color.WHITE)" in source:
    raise SystemExit("[trow] extension popup still has a hardcoded white background")
path.write_text(source, encoding="utf-8")
print("[trow] fixed extension popup dark-theme handling and white-frame flash")
TROW_EXTENSION_POPUP
python3 - <<'TROW_ICON' || exit 1
from pathlib import Path
import os
import subprocess

source = Path(os.environ["SCRIPT_DIR"]) / "res" / "trow-logo.webp"
root = Path("chrome/android/java/res_titanium_base")
if not source.is_file():
    raise SystemExit(f"[trow] missing launcher artwork: {source}")
if not root.is_dir():
    raise SystemExit(f"[trow] missing Titanium launcher resource root: {root}")
dimensions = subprocess.check_output(["identify", "-format", "%wx%h", str(source)], text=True).strip()
if dimensions != "256x256":
    raise SystemExit(f"[trow] launcher master must be 256x256, got {dimensions}")
pngs = sorted(root.rglob("*.png"))
if not any(path.name == "app_icon.png" for path in pngs):
    raise SystemExit(f"[trow] no standard app_icon.png found under {root}")
updated = 0
for target in pngs:
    size = subprocess.check_output(["identify", "-format", "%wx%h", str(target)], text=True).strip()
    width, height = (int(part) for part in size.split("x", 1))
    if width <= 0 or height <= 0:
        raise SystemExit(f"[trow] invalid launcher resource dimensions: {target}")
    if "background" in target.stem:
        command = ["convert", "-size", f"{width}x{height}", "xc:#000000", "-strip", str(target)]
    else:
        command = ["convert", str(source), "-filter", "Lanczos", "-resize", f"{width}x{height}!", "-strip", str(target)]
    subprocess.run(command, check=True)
    actual = subprocess.check_output(["identify", "-format", "%wx%h", str(target)], text=True).strip()
    if actual != f"{width}x{height}":
        raise SystemExit(f"[trow] launcher resource resize mismatch: {target}")
    updated += 1
if updated == 0:
    raise SystemExit("[trow] no launcher PNG resources were updated")
print(f"[trow] applied supplied artwork to {updated} launcher PNG resources")
TROW_ICON
# TROW_BRANDING_PATCH_END
TROW_PATCH
fi

grep -Fq "chrome_public_manifest_package = \"${TROW_PACKAGE_ID}\"" "$ENGINE_DIR/args.gn"
echo "[trow] branding overlay applied: $TROW_PACKAGE_ID"
