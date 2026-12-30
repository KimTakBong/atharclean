#!/usr/bin/env bash
# Build NATIVE AtharClean Invoice (Kotlin, tanpa Gradle/WebView).
# FCM SDK AAR resmi Google Maven diunduh fetch-fcm.py ke libs/ (tidak masuk repo).
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="$HOME/workspace/tools/jdk17"
export ANDROID_SDK_ROOT="$HOME/workspace/tools/android-sdk"
export PATH="$JAVA_HOME/bin:$HOME/workspace/tools/kotlinc/bin:$PATH"
BT="$ANDROID_SDK_ROOT/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_SDK_ROOT/platforms/android-34/android.jar"
KOTLIN_LIB="$HOME/workspace/tools/kotlinc/lib/kotlin-stdlib.jar"
rm -rf build; mkdir -p build/gen build/classes build/dex build/res
python3 fetch-fcm.py
# Inject config Firebase dari file lokal (tidak masuk repo, biar tidak secret alert).
# Nama resource di APK tetap standar Firebase, sumbernya saja yang lokal.
python3 - <<'PYEOF'
import json, pathlib
src = pathlib.Path("google-services.local.json")
if not src.exists():
    src = pathlib.Path.home() / "workspace/user/files/google-services.json"
d = json.load(open(src)); c = d["client"][0]
out = pathlib.Path("build/gen-res/values"); out.mkdir(parents=True, exist_ok=True)
(out / "firebase.xml").write_text(
    '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
    f'    <string name="google_app_id" translatable="false">{c["client_info"]["mobilesdk_app_id"]}</string>\n'
    f'    <string name="gcm_defaultSenderId" translatable="false">{d["project_info"]["project_number"]}</string>\n'
    f'    <string name="google_api_key" translatable="false">{c["api_key"][0]["current_key"]}</string>\n'
    f'    <string name="project_id" translatable="false">{d["project_info"]["project_id"]}</string>\n'
    f'    <string name="google_storage_bucket" translatable="false">{d["project_info"]["storage_bucket"]}</string>\n'
    '</resources>\n')
PYEOF
# Compile res aplikasi + semua library AAR
"$BT/aapt2" compile --dir app/src/main/res -o build/res/app.zip
"$BT/aapt2" compile --dir build/gen-res -o build/res/firebase.zip
RES_ZIPS=(build/res/app.zip build/res/firebase.zip)
for d in libs/extracted/*/; do
  if [ -d "$d/res" ]; then
    name="$(basename "$d")"
    "$BT/aapt2" compile --dir "$d/res" -o "build/res/$name.zip"
    RES_ZIPS+=("build/res/$name.zip")
  fi
done
EXTRA_PKGS="androidx.arch.core:androidx.core:androidx.lifecycle.runtime:androidx.versionedparcelable:com.google.android.datatransport:com.google.android.datatransport.backend.cct:com.google.android.datatransport.runtime:com.google.android.gms.base:com.google.android.gms.cloudmessaging:com.google.android.gms.common:com.google.android.gms.stats:com.google.android.gms.tasks:com.google.firebase:com.google.firebase.analytics.connector:com.google.firebase.components:com.google.firebase.datatransport:com.google.firebase.encoders.json:com.google.firebase.iid.internal:com.google.firebase.installations:com.google.firebase.installations.interop:com.google.firebase.messaging"
"$BT/aapt2" link -o build/unsigned.apk -I "$ANDROID_JAR" --manifest app/src/main/AndroidManifest.xml \
  --java build/gen --extra-packages "$EXTRA_PKGS" \
  --min-sdk-version 24 --target-sdk-version 34 --version-code 42 --version-name v1.7.1 \
  "${RES_ZIPS[@]}"
# Classpath semua JAR library
LIB_JARS=()
for j in libs/*.jar libs/extracted/*/classes.jar; do LIB_JARS+=("$j"); done
CP="$(IFS=:; echo "${LIB_JARS[*]}")"
find build/gen -name '*.java' > build/rjava.txt
javac -source 8 -target 8 -bootclasspath "$ANDROID_JAR" -cp "$ANDROID_JAR" -d build/classes \
  app/src/main/java/id/atharclean/invoice/ShareProvider.java @build/rjava.txt
kotlinc -classpath "$ANDROID_JAR:build/classes:$CP" -d build/classes \
  app/src/main/java/id/atharclean/invoice/MainActivity.kt \
  app/src/main/java/id/atharclean/invoice/FcmService.kt
find build/classes -name '*.class' > build/classes.txt
"$BT/d8" --lib "$ANDROID_JAR" --min-api 24 --output build/dex @build/classes.txt "$KOTLIN_LIB" "${LIB_JARS[@]}"
cp build/unsigned.apk build/with-dex.apk
(cd build/dex && zip -q ../with-dex.apk classes*.dex)
"$BT/zipalign" -f -p 4 build/with-dex.apk build/aligned.apk
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out cleaner_atharclean.apk build/aligned.apk
"$BT/apksigner" verify --verbose cleaner_atharclean.apk
"$BT/aapt2" dump badging cleaner_atharclean.apk | head -5
ls -lh cleaner_atharclean.apk
