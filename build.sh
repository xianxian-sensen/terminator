#!/bin/bash
# 屏幕时间 —— 不用 Gradle 的构建脚本（aapt2 / javac / d8 / zipalign / apksigner）
set -e
cd "$(dirname "$0")"

export PATH=/usr/lib/jvm/java-17-openjdk-arm64/bin:$PATH
SDK=/opt/android
BT=$SDK/android-15
PLATFORM=$SDK/android-35/android.jar
OUT=build
APK_NAME=Terminator.apk

rm -rf $OUT
mkdir -p $OUT/gen $OUT/classes $OUT/dex $OUT/res

echo "[1/6] 编译资源"
aapt2 compile --dir app/res -o $OUT/res/res.zip

echo "[2/6] 链接资源与清单"
aapt2 link \
  -o $OUT/base.apk \
  -I "$PLATFORM" \
  --manifest app/AndroidManifest.xml \
  -R $OUT/res/res.zip \
  -A app/assets \
  --java $OUT/gen \
  --min-sdk-version 24 \
  --target-sdk-version 35 \
  --auto-add-overlay

echo "[3/6] 编译 Java"
find app/src $OUT/gen -name "*.java" > $OUT/sources.txt
javac -nowarn -source 8 -target 8 -encoding UTF-8 \
  -bootclasspath "$PLATFORM" \
  -d $OUT/classes \
  @$OUT/sources.txt

echo "[4/6] 打包 dex"
(cd $OUT/classes && jar cf ../classes.jar .)
java -cp $BT/lib/d8.jar com.android.tools.r8.D8 \
  --release --min-api 24 --lib "$PLATFORM" \
  --output $OUT/dex $OUT/classes.jar

echo "[5/6] 合并并签名"
python3 - "$OUT" "$APK_NAME" <<'PY'
import sys, zipfile, shutil, os
out, name = sys.argv[1], sys.argv[2]
src = os.path.join(out, "base.apk")
dst = os.path.join(out, "unsigned.apk")
with zipfile.ZipFile(src) as zin, zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as zout:
    for it in zin.infolist():
        zout.writestr(it, zin.read(it.filename))
    zout.write(os.path.join(out, "dex", "classes.dex"), "classes.dex")
PY
zipalign -f 4 $OUT/unsigned.apk $OUT/aligned.apk

# 签名：正式 keystore 不进 git，密码从环境变量或 ks.env 读。
# 丢了就再也签不出能覆盖升级的包（签名变了必须先卸载，卸载会清数据）。
KS=${KS:-release.keystore}
if [ -n "$KS_PASS" ]; then
  PASS=$KS_PASS
elif [ -f ks.env ]; then
  . ./ks.env
  PASS=$KS_PASS
else
  echo "缺少签名密码：设置 KS_PASS 环境变量，或建一个只有一行 KS_PASS=... 的 ks.env" >&2
  exit 1
fi
if [ ! -f "$KS" ]; then
  echo "找不到 keystore：$KS（这个文件必须长期保管，不要删）" >&2
  exit 1
fi

java -jar $BT/lib/apksigner.jar sign \
  --ks "$KS" --ks-pass "pass:$PASS" --key-pass "pass:$PASS" \
  --out "$OUT/$APK_NAME" $OUT/aligned.apk

echo "[6/6] 完成"
ls -la "$OUT/$APK_NAME"
