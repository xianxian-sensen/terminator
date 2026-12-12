# Terminator

记录屏幕什么时候亮、什么时候灭，什么应用在前台——不是限额管理，是一条时间线。

深色 + 单一强调色，视觉照 Linear 的 [DESIGN-android.md](https://github.com/Meliwat/awesome-ios-design-md/blob/main/design-md/productivity/linear/DESIGN-android.md)。

## 为什么不用 Gradle

整条构建链跑在手机上的 Ubuntu 容器里：aapt2 是 x86_64 二进制，用 qemu-user 模拟执行；
javac / d8 / apksigner 走 JDK。`build.sh` 五步出包，改一行代码到 APK 大约十几秒。

## 构建

```sh
./build.sh
```

依赖：
- JDK 17
- `/opt/android/android-35/android.jar`（platform）
- `/opt/android/android-15/`（build-tools：aapt2、zipalign、d8.jar、apksigner.jar）
- `/opt/qemu/qemu-x86_64-static` + `/opt/x86root`（x86_64 运行库，供 aapt2 使用）

### 签名

构建需要正式签名，否则一装不上更新、二升级要卸载。仓库根目录放这两样（都不进 git）：

```
release.keystore            正式签名，RSA 4096，别名 terminator
ks.env                      只有一行：KS_PASS=<密码>
```

也可以直接用环境变量：`KS_PASS=xxx ./build.sh`。

**keystore 丢了就再也签不出一致的包**，务必在别处存一份副本。
签名一旦更换，旧版本必须先卸载才能装新的，卸载会清掉 App 私有目录里的备份。

## 安装

```sh
adb install -r build/Terminator.apk
adb shell appops set com.xianxian.screentime GET_USAGE_STATS allow
```

第一次打开若停在引导页，去「设置 → 使用情况访问」里给 Terminator 打开权限。

## 目录

```
app/AndroidManifest.xml
app/res/                     图标、主题
app/assets/fonts/Inter.ttf   包装在内的 Inter
app/src/com/xianxian/screentime/
  MainActivity.java          入口
  Painter.java               所有绘制，只依赖 android.graphics
  Data.java                  读系统事件、折叠成会话
  Store.java                 SQLite 本地存档 + 每日闹钟
  UI.java                    整屏一个 View，自己滚
  DailyReceiver.java         每天 23:50 抄一次
  BootReceiver.java          开机重排闹钟
desktop/                     用 Java2D 跑同一份绘制代码出预览图
```

## 已知限制

系统只保留最近几天的事件（AOSP 默认 10 天，部分机型更短，小米实测只有当天）。
所以 Terminator 自己存一份：打开应用时增量落库，每天 23:50 再兜底一次。
