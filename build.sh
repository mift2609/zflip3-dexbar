#!/usr/bin/env bash
# Build APK tanpa Gradle: javac -> d8 -> aapt2 -> zipalign -> apksigner.
set -euo pipefail
: "${ANDROID_HOME:?ANDROID_HOME belum diset}"
BT="$ANDROID_HOME/build-tools/$(ls "$ANDROID_HOME/build-tools" | sort -V | tail -1)"
PLAT="$ANDROID_HOME/platforms/$(ls "$ANDROID_HOME/platforms" | sort -V | tail -1)"
JAR="$PLAT/android.jar"
echo "build-tools: $BT"; echo "platform: $PLAT"; ls "$BT" >/dev/null

rm -rf out; mkdir -p out/classes out/res out/dex
javac --release 11 -cp "$JAR" -d out/classes $(find java -name '*.java')
"$BT/d8" --lib "$JAR" --min-api 26 --output out/dex $(find out/classes -name '*.class')
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -o out/base.apk --manifest AndroidManifest.xml -I "$JAR" out/res.zip \
  --min-sdk-version 26 --target-sdk-version 34 --version-code 1 --version-name 1.0
cp out/dex/classes.dex out/classes.dex
(cd out && zip -q base.apk classes.dex)
"$BT/zipalign" -f 4 out/base.apk out/aligned.apk
KS=out/ks.jks
if [ -f keystore.jks ]; then KS=keystore.jks; else
  keytool -genkeypair -keystore "$KS" -storepass dexbar -keypass dexbar -alias dexbar \
    -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=dexbar" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:dexbar --key-pass pass:dexbar \
  --out out/dexbar.apk out/aligned.apk
"$BT/apksigner" verify --print-certs out/dexbar.apk | head -3
ls -l out/dexbar.apk
