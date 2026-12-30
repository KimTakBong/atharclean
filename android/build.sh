#!/usr/bin/env bash
# Build NATIVE AtharClean Invoice (Kotlin, tanpa Gradle/AndroidX/WebView).
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="$HOME/workspace/tools/jdk17"
export ANDROID_SDK_ROOT="$HOME/workspace/tools/android-sdk"
export PATH="$JAVA_HOME/bin:$HOME/workspace/tools/kotlinc/bin:$PATH"
BT="$ANDROID_SDK_ROOT/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_SDK_ROOT/platforms/android-34/android.jar"
KOTLIN_LIB="$HOME/workspace/tools/kotlinc/lib/kotlin-stdlib.jar"
rm -rf build; mkdir -p build/gen build/classes build/dex
"$BT/aapt2" compile --dir app/src/main/res -o build/compiled_res.zip
"$BT/aapt2" link -o build/unsigned.apk -I "$ANDROID_JAR" --manifest app/src/main/AndroidManifest.xml --java build/gen --min-sdk-version 24 --target-sdk-version 34 --version-code 39 --version-name v1.5.1 build/compiled_res.zip
javac -source 8 -target 8 -bootclasspath "$ANDROID_JAR" -cp "$ANDROID_JAR" -d build/classes \
  app/src/main/java/id/atharclean/invoice/ShareProvider.java build/gen/id/atharclean/invoice/R.java
kotlinc -classpath "$ANDROID_JAR:build/classes" -d build/classes \
  app/src/main/java/id/atharclean/invoice/MainActivity.kt
find build/classes -name '*.class' > build/classes.txt
"$BT/d8" --lib "$ANDROID_JAR" --min-api 24 --output build/dex @build/classes.txt "$KOTLIN_LIB"
cp build/unsigned.apk build/with-dex.apk
(cd build/dex && zip -q ../with-dex.apk classes*.dex)
"$BT/zipalign" -f -p 4 build/with-dex.apk build/aligned.apk
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out cleaner_atharclean.apk build/aligned.apk
"$BT/apksigner" verify --verbose cleaner_atharclean.apk
"$BT/aapt2" dump badging cleaner_atharclean.apk | head -5
ls -lh cleaner_atharclean.apk
