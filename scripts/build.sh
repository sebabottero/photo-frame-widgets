#!/bin/bash
# Builds build/photo-frame-widgets.apk without Gradle.
# Needs JDK 17 and the Android SDK build-tools + platform; override the paths with the env vars below.
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="${ANDROID_SDK:-/opt/homebrew/share/android-commandlinetools}"
BT="${BUILD_TOOLS:-$SDK/build-tools/34.0.0}"
JAR="${ANDROID_JAR:-$SDK/platforms/android-35/android.jar}"
OUT=build
# The weather location is a build variable, never in the repo: FRAME_LAT / FRAME_LON in the environment,
# or in location.local.env (gitignored, two lines: FRAME_LAT=.. and FRAME_LON=..).
[ -f location.local.env ] && . ./location.local.env
: "${FRAME_LAT:?set FRAME_LAT (e.g. 40.4168) or put it in location.local.env}"
: "${FRAME_LON:?set FRAME_LON (e.g. -3.7038) or put it in location.local.env}"
python3 -I -c "import sys; a,o=float(sys.argv[1]),float(sys.argv[2]); sys.exit(0 if -90<=a<=90 and -180<=o<=180 else 1)" "$FRAME_LAT" "$FRAME_LON" \
  || { echo "FRAME_LAT / FRAME_LON must be decimal degrees (lat -90..90, lon -180..180)"; exit 1; }
KEYSTORE="$OUT/debug.keystore" # generated here, never committed
rm -rf "$OUT/classes" "$OUT/dex" "$OUT/base.apk"; mkdir -p "$OUT/classes" "$OUT/dex"
GEN="$OUT/gen/com/botter/frame"; rm -rf "$OUT/gen"; mkdir -p "$GEN"
printf 'package com.botter.frame;\nfinal class Location {\n    static final double LAT = %s, LON = %s;\n}\n' "$FRAME_LAT" "$FRAME_LON" > "$GEN/Location.java"
javac -nowarn -source 8 -target 8 -cp "$JAR" -d "$OUT/classes" app/src/com/botter/frame/*.java "$GEN/Location.java" > "$OUT/javac.log" 2>&1 \
  || { cat "$OUT/javac.log"; echo "JAVAC FAILED"; exit 1; }
"$BT/d8" --lib "$JAR" --min-api 23 --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
"$BT/aapt2" link -o "$OUT/base.apk" --manifest app/AndroidManifest.xml -I "$JAR"
# aapt2 link cannot add classes.dex or assets here, so append them to the zip. No zipalign (it failed on this archive).
python3 -I -c "import zipfile,sys; z=zipfile.ZipFile(sys.argv[1],'a'); z.write(sys.argv[2],'classes.dex'); z.write(sys.argv[3],'assets/inter.ttf')" \
  "$OUT/base.apk" "$OUT/dex/classes.dex" app/assets/inter.ttf
[ -f "$KEYSTORE" ] || keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
  -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=photo-frame-widgets" >/dev/null 2>&1
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android --out "$OUT/photo-frame-widgets.apk" "$OUT/base.apk"
ls -la "$OUT/photo-frame-widgets.apk"
