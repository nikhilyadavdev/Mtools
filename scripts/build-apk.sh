#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Builds Mtools APK without Gradle / Android Studio.
#
# Needs:
#   - JDK 17+ (javac, java, keytool)
#   - aapt2, zipalign, apksigner   (Android SDK build-tools, or Debian packages)
#   - android.jar from Android platform 34
#   - d8 (r8.jar)                  -> D8_JAR=/path/to/r8-9.6.3.jar  or  D8_BIN=d8
#
# Examples:
#   ANDROID_JAR=/path/to/android-34/android.jar D8_JAR=/path/to/r8-9.6.3.jar ./scripts/build-apk.sh
#   ANDROID_HOME=~/Android/Sdk ./scripts/build-apk.sh   (if build-tools + platform-34 exist)
# ---------------------------------------------------------------------------
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APP="$ROOT/app/src/main"
BUILD="$ROOT/build"
OUT="$ROOT/dist"
PKG="com.nikhilyadav.passbookmaker"
VERSION_FILE="$ROOT/version.properties"
VERSION_NAME="$(sed -n 's/^VERSION_NAME=//p' "$VERSION_FILE" | tr -d '\r' | head -n 1)"
VERSION_CODE="$(sed -n 's/^VERSION_CODE=//p' "$VERSION_FILE" | tr -d '\r' | head -n 1)"
if [ -z "$VERSION_NAME" ] || [ -z "$VERSION_CODE" ]; then
  echo "ERROR: version.properties must define VERSION_NAME and VERSION_CODE" >&2
  exit 1
fi
MIN_SDK=24
TARGET_SDK=34
APK_NAME="Mtools-${VERSION_NAME}.apk"

# ---------- android.jar ----------
if [ -z "${ANDROID_JAR:-}" ]; then
  for s in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "/usr/lib/android-sdk" "$HOME/Android/Sdk"; do
    [ -n "$s" ] || continue
    for p in "$s/platforms/android-34/android.jar" "$s/platforms/android-34-ext7/android.jar"; do
      if [ -f "$p" ]; then ANDROID_JAR="$p"; break 2; fi
    done
  done
fi
if [ -z "${ANDROID_JAR:-}" ] || [ ! -f "$ANDROID_JAR" ]; then
  echo "ERROR: android.jar not found. Set ANDROID_JAR=/path/to/android-34/android.jar" >&2
  exit 1
fi

# ---------- tools ----------
BT="${ANDROID_HOME:-/usr/lib/android-sdk}/build-tools"
pick() {  # pick <name> [fixed-path]
  local n="$1"; shift || true
  for p in "$@"; do [ -x "$p" ] && { echo "$p"; return 0; }; done
  local c; c="$(command -v "$n" 2>/dev/null || true)"
  [ -n "$c" ] && { echo "$c"; return 0; }
  return 1
}

AAPT2="${AAPT2:-$(pick aapt2 "$BT"/*/aapt2 || true)}"
ZIPALIGN="${ZIPALIGN:-$(pick zipalign "$BT"/*/zipalign || true)}"
APKSIGNER="${APKSIGNER:-$(pick apksigner "$BT"/*/apksigner || true)}"
if [ -z "${APKSIGNER_JAR:-}" ]; then
  for j in /usr/share/java/apksigner-*.jar; do
    [ -f "$j" ] && APKSIGNER_JAR="$j" && break
  done
fi

[ -n "$AAPT2" ] || { echo "ERROR: aapt2 not found" >&2; exit 1; }
[ -n "$ZIPALIGN" ] || { echo "ERROR: zipalign not found" >&2; exit 1; }
[ -n "${APKSIGNER:-}" ] || [ -n "${APKSIGNER_JAR:-}" ] || { echo "ERROR: apksigner not found" >&2; exit 1; }

d8_run() {
  if [ -n "${D8_JAR:-}" ]; then java -cp "$D8_JAR" com.android.tools.r8.D8 "$@"
  elif [ -n "${D8_BIN:-}" ]; then "$D8_BIN" "$@"
  else
    local c; c="$(command -v d8 2>/dev/null || true)"
    [ -n "$c" ] || c="$(pick d8 "$BT"/*/d8 || true)"
    [ -n "$c" ] && "$c" "$@" || { echo "ERROR: d8 not found (set D8_JAR or D8_BIN)" >&2; return 1; }
  fi
}

sign_run() {
  if [ -n "${APKSIGNER_JAR:-}" ]; then java -jar "$APKSIGNER_JAR" "$@"
  else "$APKSIGNER" "$@"; fi
}

# ---------- build ----------
rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/dex" "$BUILD/gen" "$OUT"

# Gradle uses namespace= in build.gradle; aapt2 needs package= in the manifest
sed "s#<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">#<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\" package=\"$PKG\">#" \
  "$APP/AndroidManifest.xml" > "$BUILD/AndroidManifest.xml"
grep -q "package=\"$PKG\"" "$BUILD/AndroidManifest.xml" || { echo "ERROR: manifest package inject failed" >&2; exit 1; }

echo "==> aapt2 compile + link"
"$AAPT2" compile --dir "$APP/res" -o "$BUILD/res.zip"
"$AAPT2" link -o "$BUILD/unaligned.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$BUILD/AndroidManifest.xml" \
  -A "$APP/assets" \
  --java "$BUILD/gen" \
  --min-sdk-version "$MIN_SDK" --target-sdk-version "$TARGET_SDK" \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  "$BUILD/res.zip"

echo "==> javac"
find "$APP/java" -name '*.java' > "$BUILD/sources.txt"
find "$BUILD/gen" -name '*.java' >> "$BUILD/sources.txt"
javac -source 8 -target 8 -Xlint:-options -encoding UTF-8 \
  -classpath "$ANDROID_JAR" -d "$BUILD/classes" @"$BUILD/sources.txt"

echo "==> d8 (dex)"
find "$BUILD/classes" -name '*.class' > "$BUILD/classes.txt"
# shellcheck disable=SC2046
d8_run --release --lib "$ANDROID_JAR" --min-api "$MIN_SDK" --output "$BUILD/dex" $(cat "$BUILD/classes.txt")

echo "==> add classes.dex"
python3 - "$BUILD/unaligned.apk" "$BUILD/dex/classes.dex" <<'PY'
import sys, zipfile
apk, dex = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(apk, "a", zipfile.ZIP_DEFLATED) as z:
    z.write(dex, "classes.dex")
PY

echo "==> zipalign"
"$ZIPALIGN" -f 4 "$BUILD/unaligned.apk" "$BUILD/aligned.apk"

echo "==> sign (debug key)"
KS="${KEYSTORE:-$ROOT/keystore/mtools-debug.keystore}"
mkdir -p "$(dirname "$KS")"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -storepass android -alias androiddebugkey \
    -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
sign_run sign --ks "$KS" --ks-key-alias androiddebugkey \
  --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/$APK_NAME" "$BUILD/aligned.apk"

echo "==> verify"
sign_run verify --verbose "$OUT/$APK_NAME" | sed -n '1,8p'
echo "APK built: $OUT/$APK_NAME ($(du -h "$OUT/$APK_NAME" | cut -f1))"
