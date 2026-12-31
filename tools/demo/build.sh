#!/bin/bash
# Builds and installs two made-up apps for recordings: a grocery shop and a chat. They hold no real data.
set -e; cd "$(dirname "$0")"; SDK=~/Library/Android/sdk; BT=$(ls -d $SDK/build-tools/* | tail -1); JAR=$(ls -d $SDK/platforms/android-3[4-6]/android.jar | tail -1)
rm -rf out; mkdir -p out/classes; $BT/aapt2 compile --dir res -o out/res.zip; $BT/aapt2 link -o out/a.apk -I $JAR --manifest AndroidManifest.xml out/res.zip --auto-add-overlay
javac -nowarn --release 11 -cp $JAR -d out/classes $(find src -name "*.java") 2>&1 | grep -v "^Note\|warning" || true; $BT/d8 --min-api 30 --lib $JAR --output out $(find out/classes -name "*.class"); (cd out && zip -q a.apk classes.dex); $BT/zipalign -f 4 out/a.apk out/demo.apk
$BT/apksigner sign --ks ~/.android/debug.keystore --ks-pass pass:android out/demo.apk; adb install -r out/demo.apk
