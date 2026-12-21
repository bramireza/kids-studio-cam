#!/usr/bin/env bash
set -euo pipefail
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/env.sh"

cd "$REPO_ROOT"
mkdir -p build

SIGNING_FILE="$ANDROID_USER_HOME/signing.properties"
if [ ! -f "$SIGNING_FILE" ]; then
  echo "ERROR: Missing signing config at $SIGNING_FILE" >&2
  exit 1
fi

echo "==> 1. Running unit tests..."
"$REPO_ROOT/tools/test.sh"

echo "==> 2. Building signed release APK & running lint..."
"$GRADLE_BIN" --no-daemon lintRelease assembleRelease | tee build/release.log

APK="$REPO_ROOT/app/build/outputs/apk/release/app-release.apk"
if [ ! -f "$APK" ]; then
  echo "ERROR: Expected APK not found at $APK" >&2
  exit 1
fi

echo "==> 3. Verifying APK signature & badging..."
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs "$APK" | grep -E "Verifies|Verified using|Signer #1"
"$ANDROID_HOME/build-tools/35.0.0/aapt2" dump badging "$APK" | grep -E "^(package:|sdkVersion:|targetSdkVersion:|native-code:|application-debuggable)" || true

VERSION_CODE=$(grep -E '^\s*versionCode\s*=' app/build.gradle.kts | head -n1 | grep -oE '[0-9]+')
VERSION_NAME=$(grep -E '^\s*versionName\s*=' app/build.gradle.kts | head -n1 | sed -E 's/.*"([^"]+)".*/\1/')
APK_BYTES=$(stat -c '%s' "$APK")
APK_SHA256=$(sha256sum "$APK" | awk '{print $1}')
APK_MB=$(awk "BEGIN {printf \"%.1f\", $APK_BYTES / 1048576}")
RELEASE_DATE=$(date -u +"%Y-%m-%d")

echo "==> 4. Preparing Cloudflare Pages assets (v${VERSION_NAME}, code ${VERSION_CODE}, ${APK_MB} MB)..."
PARTS_DIR="$REPO_ROOT/site/public/parts"
rm -rf "$PARTS_DIR"
mkdir -p "$PARTS_DIR"

split -b 20971520 -d -a 1 "$APK" "$PARTS_DIR/apk-"
PART_COUNT=$(ls -1 "$PARTS_DIR"/apk-* | wc -l)

cat > "$REPO_ROOT/site/public/version.json" <<EOF
{
  "versionCode": $VERSION_CODE,
  "versionName": "$VERSION_NAME",
  "sha256": "$APK_SHA256",
  "sizeBytes": $APK_BYTES,
  "downloadPath": "/descargar"
}
EOF

sed -i -E "s/const PART_COUNT = [0-9]+;/const PART_COUNT = $PART_COUNT;/" "$REPO_ROOT/site/functions/descargar.js"
sed -i -E "s/const APK_BYTES = [0-9]+;/const APK_BYTES = $APK_BYTES;/" "$REPO_ROOT/site/functions/descargar.js"
sed -i -E "s/data-version-badge>[^<]*/data-version-badge>Android • Versión $VERSION_NAME ($APK_MB MB)/" "$REPO_ROOT/site/public/index.html"
sed -i -E "s/data-release-sha>[^<]*/data-release-sha>$APK_SHA256/" "$REPO_ROOT/site/public/index.html"
sed -i -E "s/data-release-date>[^<]*/data-release-date>$RELEASE_DATE/" "$REPO_ROOT/site/public/index.html"

echo "==> Release ready!"
echo "    APK:     $APK"
echo "    Size:    $APK_BYTES bytes ($APK_MB MB, $PART_COUNT part(s))"
echo "    SHA-256: $APK_SHA256"
echo "    ABIs:    $(unzip -l "$APK" | awk '/lib\// {print $4}' | cut -d/ -f2 | sort -u | tr '\n' ' ')"
