#!/usr/bin/env bash
#
# Build the "趣智去广告" (zqxy-adfree) LSPosed module APK.
#
# Requirements:
#   - JDK 8+ (javac, java)
#   - an Android platform jar (android.jar, API >= 21; this project was built with API 23)
#   - Android build-tools: aapt, zipalign, apksigner
#   - d8 (from build-tools) or an R8 jar (java -cp r8.jar com.android.tools.r8.D8)
#   - Xposed API 82 jar (de.robv.android.xposed:api:82), see libs/README.md
#
# Environment variables (all optional unless noted):
#   ANDROID_JAR     path to android.jar (default: $ANDROID_HOME/platforms/android-23/android.jar)
#   AAPT            default: aapt
#   ZIPALIGN        default: zipalign
#   APKSIGNER       default: apksigner
#   D8              d8 executable; if set, used instead of R8_JAR
#   R8_JAR          jar containing com.android.tools.r8.D8
#   XPOSED_API_JAR  default: libs/xposed-api-82.jar
#   KEYSTORE        default: ~/.android/debug.keystore
#   KS_PASS         default: android
#   KEY_ALIAS       default: androiddebugkey
#   KEY_PASS        default: android
#
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

: "${ANDROID_JAR:=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}/platforms/android-23/android.jar}"
: "${AAPT:=aapt}"
: "${ZIPALIGN:=zipalign}"
: "${APKSIGNER:=apksigner}"
: "${XPOSED_API_JAR:=$ROOT/libs/xposed-api-82.jar}"
: "${KEYSTORE:=$HOME/.android/debug.keystore}"
: "${KS_PASS:=android}"
: "${KEY_ALIAS:=androiddebugkey}"
: "${KEY_PASS:=android}"

[ -f "$ANDROID_JAR" ] || { echo "error: android.jar not found: $ANDROID_JAR (set ANDROID_JAR)" >&2; exit 1; }
[ -f "$XPOSED_API_JAR" ] || { echo "error: Xposed API jar not found: $XPOSED_API_JAR (see libs/README.md)" >&2; exit 1; }
[ -f "$KEYSTORE" ] || { echo "error: keystore not found: $KEYSTORE (set KEYSTORE)" >&2; exit 1; }

rm -rf build gen
mkdir -p build/classes build/dexout gen

echo "[1/5] aapt package"
"$AAPT" package -f -m -M AndroidManifest.xml -S res -I "$ANDROID_JAR" -J gen -F build/base.apk

echo "[2/5] javac"
find src gen -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 8 -target 8 \
  -classpath "$ANDROID_JAR:$XPOSED_API_JAR" \
  -d build/classes @build/sources.txt

echo "[3/5] d8"
CLASSES=$(find build/classes -name '*.class')
if [ -n "${D8:-}" ]; then
  "$D8" --release --min-api 21 --lib "$ANDROID_JAR" --classpath "$XPOSED_API_JAR" \
    --output build/dexout $CLASSES
else
  if [ -z "${R8_JAR:-}" ]; then
    for cand in "$ANDROID_HOME"/build-tools/*/lib/r8.jar "$PWD"/r8.jar; do
      if [ -f "$cand" ]; then R8_JAR="$cand"; break; fi
    done
  fi
  [ -n "${R8_JAR:-}" ] || { echo "error: set D8 or R8_JAR (or place r8.jar next to build.sh)" >&2; exit 1; }
  java -cp "$R8_JAR" com.android.tools.r8.D8 --release --min-api 21 --lib "$ANDROID_JAR" \
    --classpath "$XPOSED_API_JAR" --output build/dexout $CLASSES
fi

echo "[4/5] package dex + assets"
( cd build/dexout && "$AAPT" add ../base.apk classes.dex )
"$AAPT" add build/base.apk assets/xposed_init

echo "[5/5] zipalign + sign"
"$ZIPALIGN" -f -p 4 build/base.apk build/aligned.apk
"$APKSIGNER" sign --ks "$KEYSTORE" --ks-pass "pass:$KS_PASS" --key-pass "pass:$KEY_PASS" \
  --ks-key-alias "$KEY_ALIAS" --out build/zqxy-adfree.apk build/aligned.apk
"$APKSIGNER" verify build/zqxy-adfree.apk

echo "done: $ROOT/build/zqxy-adfree.apk"
