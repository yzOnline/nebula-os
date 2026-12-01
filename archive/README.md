# 历史版本归档

这个目录把星云 OS 的三条历史线都收进来了。APK 在 `../releases/`，源码/工程在各子目录。

## 1. 纯 Python 桌面版（v4.0–v4.4）

`python-pure/` 保存 v4.0、v4.1、v4.2、v4.3、v4.4 的完整源码压缩包，每个包内是 `星云OS/` 目录：

- `仿Windows桌面系统.py`：tkinter 自绘桌面
- `wallpapers/`：壁纸
- `使用说明.txt`、`效果预览.png`

最新 v4.4 另外解包在 `../legacy/Python-v4.4/`，方便直接浏览。更早的 v0.1 原型在 `../legacy/Python/`。

## 2. Python/Kivy Android 版（0.1.0）

`python-android/` 是 Buildozer + Kivy 的 Android 工程源码：

- `main.py`：0.1 内测版，Kivy/GPU 渲染
- `buildozer.spec`、`buildozer.spec.3.12`、`buildozer.spec.bak`
- `assets/`：字体、图标、壁纸
- `preview/`：开始菜单、桌面、计算器、记事本截图
- `logs/`：当时的构建日志
- `星云OS-构建包-锁版本与CI.zip`、`星云OS-构建日志-3.12.8成功.zip`

对应的安装包是 `../releases/星云OS-0.1.0-debug.apk`；更早的完整源码与预览在 `../legacy/星云OS-0.1-源码与预览.zip`（同样已移除 keystore）。

## 3. Java 版（0.2.0–0.10.0 源码快照）

`java-source/` 是按版本保存的 Java 工程压缩包：

- `v0.2.0`、`v0.2.1`、`v0.2.2`、`v0.2.3`
- `v0.3.0`、`v0.3.1`、`v0.3.2`、`v0.3.3`
- `v0.4.0`
- `v0.5.0-beta`、`v0.5.1-beta`、`v0.5.2-beta`
- `v0.6.0-beta`、`v0.7.0-beta`、`v0.8.0-beta`、`v0.8.1-beta`
- `v0.9.0-beta`
- `v0.10.0-beta`
- `星云OS-v1.0.0-源码.zip`（1.0.0 完整 Java 工程，已脱敏）
- `星云OS-v1.0.1-源码.zip`（1.0.1 完整 Java 工程，已脱敏）
- `星云OS-v1.0.2-源码.zip`（1.0.2 完整 Java 工程，已脱敏）
- `星云OS-v1.0.3-源码.zip`（1.0.3 完整 Java 工程，已脱敏）

0.10.1 到 0.13.3 当时没有单独导出源码 zip；这段区间的 APK 都在 `../releases/`。1.0.0 的完整源码在 `../source/Java/`，同时保存了 `java-source/星云OS-v1.0.0-源码.zip` 作为版本快照。

## 4. Java + C++ 混合版（0.6.0 起）

`hybrid-java-native/` 保存 JNI 原生层：

- `v0.6.0/`：第一次接入 C++ 的 `Android.mk`、`Application.mk`、`nebula_native.cpp`
- `current/`：当前 0.13.3 使用的同一套 JNI 文件

0.6.0 之后的 `java-source/` 压缩包里已包含 `app/src/main/jni/`；`hybrid-java-native/` 只是把原生层单独摘出来，方便对照。对应 APK 从 `../releases/星云OS-0.6.0-beta-debug.apk` 开始。

## 5. 安全清理说明

历史 Java 源码包中原本带有 `keystore/nebula-release.jks`、`local.properties` 和硬编码签名密码。上传前已统一处理：

- 删除 keystore、`local.properties`、构建目录和 `.idsig`
- 把 `storePassword` / `keyPassword` 改为读取 `NEBULA_STORE_PASSWORD`、`NEBULA_KEY_PASSWORD`
- 旧的明文密码替换为 `CHANGE_ME`
- 仓库不包含任何可用签名私钥或密码

因此这些历史 zip 是**清理后的源码存档**，不是原始构建目录的逐字节副本；代码内容保持一致。
