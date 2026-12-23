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
KEYSTORE="$OUT/debug.keystore" # generated here, never committed
rm -rf "$OUT/classes" "$OUT/dex" "$OUT/base.apk"; mkdir -p "$OUT/classes" "$OUT/dex"
javac -nowarn -source 8 -target 8 -cp "$JAR" -d "$OUT/classes" app/src/com/botter/frame/*.java > "$OUT/javac.log" 2>&1 \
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
