#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

PROJECT_DIR="$TMP_DIR/project"
ENGINE_DIR="$TMP_DIR/engine"
CRX_FILE="$TMP_DIR/titanium.crx"

mkdir -p "$PROJECT_DIR/scripts" "$PROJECT_DIR/branding" "$ENGINE_DIR/res" \
  "$ENGINE_DIR/chromium/src/chrome/android/java" "$ENGINE_DIR/chromium/src/chrome/app" \
  "$ENGINE_DIR/chromium/src/build/config" \
  "$ENGINE_DIR/chromium/src/components/browser_ui/widget/android/java/res/color" \
  "$ENGINE_DIR/chromium/src/components/browser_ui/widget/android/java/res/color-night" \
  "$ENGINE_DIR/chromium/src/components/browser_ui/widget/android/java/res/drawable" \
  "$ENGINE_DIR/chromium/src/chrome/android/java" \
  "$ENGINE_DIR/chromium/src/chrome/browser/ui/android/toolbar/java/src/org/chromium/chrome/browser/toolbar/extensions"

for density in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
  mkdir -p "$ENGINE_DIR/chromium/src/chrome/android/java/res_titanium_base/mipmap-$density"
done

cp "$ROOT_DIR/scripts/apply-branding.sh" "$PROJECT_DIR/scripts/apply-branding.sh"
cp "$ROOT_DIR/branding/icon.svg" "$PROJECT_DIR/branding/icon.svg"
cp "$ROOT_DIR/branding/trow-logo.webp.b64" "$PROJECT_DIR/branding/trow-logo.webp.b64"
printf 'fake extension bytes for test only\n' > "$CRX_FILE"

cat > "$ENGINE_DIR/chromium/src/chrome/browser/ui/android/toolbar/java/src/org/chromium/chrome/browser/toolbar/extensions/ExtensionActionPopup.java" <<'JAVA'
package org.chromium.chrome.browser.toolbar.extensions;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;

class ExtensionActionPopup {
    void createPopup() {
        Builder builder = new Builder()
                .setSelectionDropdownMenuDelegate(selectionDropdownMenuDelegate);
        mThinWebView =
                new ThinWebView(
                        activity, new ThinWebViewConstraints(), mPopupWindowAndroid);
        mPopupWindow.setBackgroundDrawable(new ColorDrawable(Color.WHITE));
    }
}
JAVA

for density in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
  case "$density" in
    mdpi) pixels=48 ;;
    hdpi) pixels=72 ;;
    xhdpi) pixels=96 ;;
    xxhdpi) pixels=144 ;;
    xxxhdpi) pixels=192 ;;
  esac
  icon_dir="$ENGINE_DIR/chromium/src/chrome/android/java/res_titanium_base/mipmap-$density"
  convert -size "${pixels}x${pixels}" xc:red "$icon_dir/app_icon.png"
  convert -size "${pixels}x${pixels}" xc:red "$icon_dir/layered_app_icon.png"
  convert -size "${pixels}x${pixels}" xc:red "$icon_dir/layered_app_icon_background.png"
done
CRX_SHA256="$(sha256sum "$CRX_FILE" | awk '{print $1}')"

cat > "$PROJECT_DIR/engine.lock" <<EOF
TROW_PACKAGE_ID="com.browser.trow"
TROW_APP_NAME="Trow"
TITANIUM_EXTENSION_VERSION="v0.0.1"
TITANIUM_EXTENSION_SHA256="$CRX_SHA256"
EOF

cat > "$ENGINE_DIR/args.gn" <<'EOF'
chrome_public_manifest_package = "io.github.jqssun.helium"
target_os = "android"
target_cpu = "arm"
symbol_level = 1
generate_linker_map = true
EOF

cat > "$ENGINE_DIR/.gclient" <<'EOF'
solutions = [{
  'name': 'src',
  'custom_vars': {'checkout_pgo_profiles': True},
}]
hooks = [
  ['https://github.com/jqssun/android-titanium-extension/releases/latest/download/titanium.crx']
]
EOF

cat > "$ENGINE_DIR/build.sh" <<'EOF'
#!/bin/bash
git clone --depth 1 https://chromium.googlesource.com/chromium/tools/depot_tools.git
mkdir -p chromium/src/out/Default
cd chromium/src
git init
git remote add origin $CHROMIUM_SOURCE
git fetch --depth 1 $CHROMIUM_SOURCE +refs/tags/$VERSION:chromium_$VERSION
git checkout $VERSION
cp $SCRIPT_DIR/.gclient ../.gclient
autoninja -C out/Default chrome_public_apk
mv $(find out/Default/apks -name 'Chrome*.apk') out/tmp/$VERSION-armeabi-v7a.apk
sed -i 's/target_cpu = "arm"/target_cpu = "arm64"/' out/Default/args.gn
autoninja -C out/Default chrome_public_apk chrome_public_bundle
mv $(find out/Default/apks -name 'Chrome*.apk') out/tmp/$VERSION-arm64-v8a.apk
mv $(find out/Default/apks -name 'Chrome*.aab') out/tmp/$VERSION-arm64-v8a.aab
sign_apk out/tmp/$VERSION-armeabi-v7a.apk out/release/$VERSION-armeabi-v7a.apk
sign_apk out/tmp/$VERSION-arm64-v8a.apk out/release/$VERSION-arm64-v8a.apk
sign_aab out/tmp/$VERSION-arm64-v8a.aab out/release/$VERSION-arm64-v8a.aab
EOF

cat > "$ENGINE_DIR/patch.sh" <<'EOF'
#!/bin/bash
# Upstream placeholder. Trow appends its checked branding patch below.
EOF

cat > "$ENGINE_DIR/chromium/src/build/config/locales.gni" <<'EOF'
if (is_android) {
  platform_pak_locales = all_chrome_locales
}
EOF

cat > "$ENGINE_DIR/chromium/src/components/browser_ui/widget/android/java/res/color/toolbar_text_box_bg_color.xml" <<'EOF'
<selector xmlns:android="http://schemas.android.com/apk/res/android">
  <item android:color="?attr/colorSurfaceContainerHigh"/>
</selector>
EOF

cat > "$ENGINE_DIR/chromium/src/components/browser_ui/widget/android/java/res/color-night/toolbar_text_box_bg_color.xml" <<'EOF'
<selector xmlns:android="http://schemas.android.com/apk/res/android">
  <item android:color="?attr/colorSurfaceContainerHighest"/>
</selector>
EOF

for drawable in modern_toolbar_text_box_background.xml modern_toolbar_input_field_background.xml; do
  cat > "$ENGINE_DIR/chromium/src/components/browser_ui/widget/android/java/res/drawable/$drawable" <<'EOF'
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="@color/toolbar_text_box_bg_color"/>
    <size android:width="40dp" android:height="40dp"/>
    <corners android:radius="24dp"/>
</shape>
EOF
done

cat > "$ENGINE_DIR/chromium/src/chrome/android/java/AndroidManifest.xml" <<'EOF'
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
  <application android:label="@string/app_name" android:allowBackup="false">
  </application>
</manifest>
EOF

cat > "$ENGINE_DIR/chromium/src/chrome/app/google_chrome_strings.grd" <<'EOF'
<grit>
  <messages>
    <message name="IDS_PRODUCT_NAME" desc="The Chrome application name" translateable="false">
      Google Chrome
    </message>
    <message name="IDS_SHORT_PRODUCT_NAME" desc="The Chrome application short name" translateable="false">
      Chrome
    </message>
  </messages>
</grit>
EOF

export TROW_EXTENSION_CRX="$CRX_FILE"
export TITANIUM_EXTENSION_SHA256="$CRX_SHA256"

bash "$PROJECT_DIR/scripts/apply-branding.sh" "$ENGINE_DIR"

grep -Fq 'chrome_public_manifest_package = "com.browser.trow"' "$ENGINE_DIR/args.gn"
grep -Fq 'target_cpu = "arm64"' "$ENGINE_DIR/args.gn"

# Exercise the same sdkVersion extraction and API 29 release gate as build-trow.sh.
for api in 28 29; do
  mock_badging="sdkVersion:'$api'"
  parsed_sdk="$(sed -n "s/^sdkVersion:'\\([0-9][0-9]*\\)'.*/\\1/p" <<< "$mock_badging" | head -n 1)"
  [[ "$parsed_sdk" == "$api" ]]
  (( parsed_sdk <= 29 ))
done
mock_badging="sdkVersion:'30'"
parsed_sdk="$(sed -n "s/^sdkVersion:'\\([0-9][0-9]*\\)'.*/\\1/p" <<< "$mock_badging" | head -n 1)"
[[ "$parsed_sdk" == "30" ]]
(( parsed_sdk > 29 ))
grep -Fq 'is_official_build = true' "$ENGINE_DIR/args.gn"
grep -Fq 'is_debug = false' "$ENGINE_DIR/args.gn"
grep -Fq 'is_component_build = false' "$ENGINE_DIR/args.gn"
grep -Fq 'is_java_debug = false' "$ENGINE_DIR/args.gn"
grep -Fq 'symbol_level = 0' "$ENGINE_DIR/args.gn"
grep -Fq 'blink_symbol_level = 0' "$ENGINE_DIR/args.gn"
grep -Fq 'v8_symbol_level = 0' "$ENGINE_DIR/args.gn"
grep -Fq 'is_cfi = true' "$ENGINE_DIR/args.gn"
grep -Fq 'use_cfi_cast = true' "$ENGINE_DIR/args.gn"
grep -Fq 'use_thin_lto = true' "$ENGINE_DIR/args.gn"
grep -Fq 'chrome_pgo_phase = 2' "$ENGINE_DIR/args.gn"
grep -Fq 'generate_linker_map = false' "$ENGINE_DIR/args.gn"
grep -Fq 'checkout_pgo_profiles' "$ENGINE_DIR/.gclient"
grep -Fq 'releases/download/v0.0.1/titanium.crx' "$ENGINE_DIR/.gclient"
grep -Fq 'TROW_BUILD_REPRODUCIBILITY_PATCH_BEGIN' "$ENGINE_DIR/build.sh"
grep -Fq 'git reset --hard "$VERSION"' "$ENGINE_DIR/build.sh"
grep -Fq '+refs/tags/$VERSION:refs/tags/$VERSION' "$ENGINE_DIR/build.sh"
grep -Fq 'git am --abort 2>/dev/null || true' "$ENGINE_DIR/build.sh"
RESET_LINE="$(grep -nF 'git reset --hard "$VERSION"' "$ENGINE_DIR/build.sh" | cut -d: -f1)"
CHECKOUT_LINE="$(grep -nF 'git checkout "$VERSION"' "$ENGINE_DIR/build.sh" | cut -d: -f1)"
[[ "$RESET_LINE" -lt "$CHECKOUT_LINE" ]]
grep -Fq 'git config user.name "Trow Build"' "$ENGINE_DIR/build.sh"
grep -Fq 'TROW_ARM64_ONLY_BUILD' "$ENGINE_DIR/build.sh"
grep -Fq 'autoninja -C out/Default chrome_public_apk chrome_public_bundle' "$ENGINE_DIR/build.sh"
if grep -Fq 'armeabi-v7a' "$ENGINE_DIR/build.sh"; then
  echo "[trow-test] ERROR: 32-bit build step remains enabled" >&2
  exit 1
fi
cmp "$PROJECT_DIR/branding/icon.svg" "$ENGINE_DIR/res/icon.svg"
base64 --decode "$PROJECT_DIR/branding/trow-logo.webp.b64" | cmp - "$ENGINE_DIR/res/trow-logo.webp"
[[ "$(sha256sum "$ENGINE_DIR/res/trow-logo.webp" | awk '{print $1}')" == "ea40f4159da1022b059499a540f970238d410ac8f0a552518aa72d943ea61263" ]]
[[ "$(identify -format "%wx%h" "$ENGINE_DIR/res/trow-logo.webp")" == "256x256" ]]

# The branding overlay must be safe to reapply.
bash "$PROJECT_DIR/scripts/apply-branding.sh" "$ENGINE_DIR"
[[ "$(grep -c 'TROW_BUILD_REPRODUCIBILITY_PATCH_BEGIN' "$ENGINE_DIR/build.sh")" -eq 1 ]]
[[ "$(grep -c 'TROW_BRANDING_PATCH_BEGIN' "$ENGINE_DIR/patch.sh")" -eq 1 ]]

# Exercise the manifest rename and the pinned extension checksum.
(
  cd "$ENGINE_DIR/chromium/src"
  SCRIPT_DIR="$ENGINE_DIR" bash "$ENGINE_DIR/patch.sh"
)
grep -Fq 'platform_pak_locales = [ "en-US", "id" ]' \
  "$ENGINE_DIR/chromium/src/build/config/locales.gni"
grep -Fq '#D9E9EFF7' \
  "$ENGINE_DIR/chromium/src/components/browser_ui/widget/android/java/res/color/toolbar_text_box_bg_color.xml"
grep -Fq '#CC1C222B' \
  "$ENGINE_DIR/chromium/src/components/browser_ui/widget/android/java/res/color-night/toolbar_text_box_bg_color.xml"
for density in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
  case "$density" in
    mdpi) pixels=48 ;;
    hdpi) pixels=72 ;;
    xhdpi) pixels=96 ;;
    xxhdpi) pixels=144 ;;
    xxxhdpi) pixels=192 ;;
  esac
  icon_dir="$ENGINE_DIR/chromium/src/chrome/android/java/res_titanium_base/mipmap-$density"
  [[ "$(identify -format "%wx%h" "$icon_dir/app_icon.png")" == "${pixels}x${pixels}" ]]
  [[ "$(identify -format "%wx%h" "$icon_dir/layered_app_icon.png")" == "${pixels}x${pixels}" ]]
  background_pixel="$(identify -format "%[pixel:p{0,0}]" "$icon_dir/layered_app_icon_background.png")"
  [[ "$background_pixel" == "gray(0)" || "$background_pixel" == "srgb(0,0,0)" ]]
  [[ "$(identify -format "%[pixel:p{0,0}]" "$icon_dir/app_icon.png")" != "srgb(255,0,0)" ]]
done
grep -Fq 'TROW_ICON' "$ENGINE_DIR/patch.sh"
POPUP_SOURCE="$ENGINE_DIR/chromium/src/chrome/browser/ui/android/toolbar/java/src/org/chromium/chrome/browser/toolbar/extensions/ExtensionActionPopup.java"
grep -Fq '.setSupportTheming(true)' "$POPUP_SOURCE"
grep -Fq 'constraints.backgroundColor = activity.getColor(R.color.default_bg_color_baseline);' "$POPUP_SOURCE"
grep -Fq 'activity, constraints, mPopupWindowAndroid)' "$POPUP_SOURCE"
grep -Fq 'new ColorDrawable(constraints.backgroundColor)' "$POPUP_SOURCE"
if grep -Fq 'import android.graphics.Color;' "$POPUP_SOURCE" || grep -Fq 'new ColorDrawable(Color.WHITE)' "$POPUP_SOURCE"; then
  echo "[trow-test] ERROR: hardcoded white extension popup theme remains" >&2
  exit 1
fi
# Re-applying patch.sh must not duplicate popup changes.
(
  cd "$ENGINE_DIR/chromium/src"
  SCRIPT_DIR="$ENGINE_DIR" bash "$ENGINE_DIR/patch.sh"
)
[[ "$(grep -oF '.setSupportTheming(true)' "$POPUP_SOURCE" | wc -l)" -eq 1 ]]
[[ "$(grep -cF 'ThinWebViewConstraints constraints = new ThinWebViewConstraints();' "$POPUP_SOURCE")" -eq 1 ]]
for drawable in modern_toolbar_text_box_background.xml modern_toolbar_input_field_background.xml; do
  grep -Fq 'android:color="?attr/colorOutlineVariant"' \
    "$ENGINE_DIR/chromium/src/components/browser_ui/widget/android/java/res/drawable/$drawable"
done
if grep -Fq 'BlurMaskFilter' "$ENGINE_DIR/patch.sh"; then
  echo "[trow-test] ERROR: expensive blur layer must not be added to the browser toolbar" >&2
  exit 1
fi
grep -Fq 'android:label="Trow"' \
  "$ENGINE_DIR/chromium/src/chrome/android/java/AndroidManifest.xml"
grep -A1 'name="IDS_PRODUCT_NAME"' "$ENGINE_DIR/chromium/src/chrome/app/google_chrome_strings.grd" | grep -Fq 'Trow'
grep -A1 'name="IDS_SHORT_PRODUCT_NAME"' "$ENGINE_DIR/chromium/src/chrome/app/google_chrome_strings.grd" | grep -Fq 'Trow'
python3 - "$ENGINE_DIR/chromium/src/chrome/app/google_chrome_strings.grd" <<'PY'
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

root = ET.parse(Path(sys.argv[1])).getroot()
values = {
    element.attrib.get("name"): "".join(element.itertext()).strip()
    for element in root.iter("message")
}
assert values.get("IDS_PRODUCT_NAME") == "Trow", values
assert values.get("IDS_SHORT_PRODUCT_NAME") == "Trow", values
PY

# A tampered bundled extension must fail the patch instead of being accepted.
if (
  cd "$ENGINE_DIR/chromium/src"
  TITANIUM_EXTENSION_SHA256="wrong-digest" bash "$ENGINE_DIR/patch.sh"
); then
  echo "[trow-test] ERROR: tampered extension was accepted" >&2
  exit 1
fi

echo "[trow-test] branding, ARM64 build, glass omnibox, symbol stripping, locale trim, extension pin, checksum and repeatability passed"
