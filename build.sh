#!/bin/bash
set -e
SDK=/usr/lib/android-sdk
AJ="$SDK/platforms/android-29/android.jar"
BT="$SDK/build-tools/debian"
# 用法：./build.sh         → 无登录版
#       ./build.sh login   → 登录版（换成 variants/AccountProviderLogin.java）
VARIANT="${1:-nologin}"
if [ "$VARIANT" = "login" ]; then
  cp variants/AccountProviderLogin.java src/com/eni/iwara/AccountProviderImpl.java
  echo "构建：登录版"
else
  cp variants/AccountProviderNoLogin.java src/com/eni/iwara/AccountProviderImpl.java
  echo "构建：无登录版"
fi
OUT=build
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/compiled"
echo "[1/6] aapt2 compile"
"$BT/aapt2" compile --dir res -o "$OUT/compiled/res.zip"
echo "[2/6] aapt2 link"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$AJ" \
  --manifest AndroidManifest.xml \
  --min-sdk-version 23 --target-sdk-version 29 \
  --version-code 235 --version-name 6.24.5-login \
  "$OUT/compiled/res.zip"
echo "[3/6] javac"
javac --release 8 -nowarn -cp "$AJ:libs/androidx-webkit.jar" -d "$OUT/classes" $(find src -name '*.java') 2>&1 | grep -v "^Note:" || true
echo "[4/6] dx"
"$BT/dx" --dex --min-sdk-version=23 --output="$OUT/classes.dex" "$OUT/classes" libs/androidx-webkit.jar
echo "[5/6] 打包"
python3 - "$OUT" <<'PY'
import zipfile, sys, os, shutil
out=sys.argv[1]
src=os.path.join(out,"base.apk"); dst=os.path.join(out,"unsigned.apk")
with zipfile.ZipFile(src) as zi, zipfile.ZipFile(dst,"w",zipfile.ZIP_DEFLATED) as zo:
    for it in zi.infolist():
        zo.writestr(it, zi.read(it.filename))
    zo.write(os.path.join(out,"classes.dex"), "classes.dex")
print("  apk:", os.path.getsize(dst), "bytes")
PY
echo "[6/6] align + sign"
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
[ -f eni.keystore ] || keytool -genkeypair -keystore eni.keystore -alias eni -keyalg RSA \
  -keysize 2048 -validity 10000 -storepass enipass -keypass enipass \
  -dname "CN=ENI, OU=LO, O=eni, L=Local, S=Local, C=CN" >/dev/null 2>&1
"$BT/apksigner" sign --ks eni.keystore --ks-pass pass:enipass --key-pass pass:enipass \
  --out iwara-grab.apk "$OUT/aligned.apk"
"$BT/apksigner" verify iwara-grab.apk && echo "签名 OK"
ls -lh iwara-grab.apk
