#!/data/data/com.termux/files/usr/bin/bash
set -e
cd ~/ComicAppNJ
rm -rf build/obj build/apk build/unsigned.apk build/res.zip
mkdir -p build/obj build/apk build/gen
python3 lint_ui.py
aapt2 compile --dir res -o build/res.zip
aapt2 link -o build/unsigned.apk --manifest AndroidManifest.xml -I /system/framework/framework-res.apk build/res.zip --java build/gen
javac --release 8 -classpath lib/android.jar -d build/obj $(find src/ru/hen/tai -name "*.java")
d8 --lib lib/android.jar --output build/apk $(find build/obj -name "*.class")
mkdir -p build/apk/lib/arm64-v8a && cp jniLibs/arm64-v8a/*.so build/apk/lib/arm64-v8a/ && cd build/apk && zip -u ../unsigned.apk classes.dex && zip -0 -u ../unsigned.apk lib/arm64-v8a/*.so && cd ~/ComicAppNJ
apksigner sign --ks build/debug.keystore --ks-pass pass:android --out /storage/emulated/0/Download/Galereya_v0.4.apk build/unsigned.apk
echo "Сборка готова: /storage/emulated/0/Download/Galereya_v0.4.apk"

APK=$(ls -t /storage/emulated/0/Download/Galereya_*.apk 2>/dev/null | head -n1)
[ -n "$APK" ] && su -c "cp -f \"$APK\" /data/local/tmp/galereya_upd.apk && pm install -r /data/local/tmp/galereya_upd.apk && rm -f /data/local/tmp/galereya_upd.apk"
