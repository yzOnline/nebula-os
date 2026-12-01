# 星云 OS（NebulaOS）

星云 OS 是一个以 Java 自绘为主、C++ 原生层做加速插件的 Android 桌面系统外壳：自绘桌面、窗口管理、登录/账户、浏览器、输入法、四款原生小游戏，以及五档 NebulaCore 引擎。当前版本 **0.13.3-beta / versionCode 30**。

> 本仓库用于保存星云 OS 的源代码、更新日志和历次构建 APK。仓库中的 APK 均为测试/公测构建，正式分发前请自行确认签名和内容。

> **版权与使用声明（重要）**
>
> 本仓库公开源代码，是为了展示、版本存档和学习参考；**公开不等于授权抄袭，也不等于可以搬走**。
>
> - 未经作者书面许可，不得复制、搬运、修改后重新发布、上架应用商店、商用，或把源码/素材/APK 片段并入其他项目。
> - GitHub 的 fork 功能只代表平台层面的副本，不代表作者授权你二次发布或改名分发。
> - 本仓库没有授予 OSI 开源许可证，默认保留所有权利；第三方项目仍归各自作者和许可证所有。
> - 可以阅读、提 Issue、指出问题；要引用代码或素材，请先联系作者取得许可。

## 当前版本

- 包名：`com.nebula.nebulaos`
- minSdk 24 / targetSdk 33 / compileSdk 33
- ABI：`arm64-v8a`、`armeabi-v7a`
- 当前 APK：`releases/星云OS-0.13.3-beta-release.apk`
- SHA-256：`94f6f44e698dcc4d8604990693639bb5455779ec3c21f668cb2400518b1a37ba`

## 目录

```text
source/Java/                当前 Java 工程（可直接导入 Android Studio）
source/Java/gradlew         Gradle Wrapper（8.14.3）
legacy/Python/              早期 Python/tkinter 桌面原型
legacy/Python-v4.4/         纯 Python 桌面版 v4.4（v4.0–v4.4 的 zip 在 archive/）
archive/java-source/        0.2.0–0.10.0 Java 源码快照（清理签名材料后）
archive/hybrid-java-native/ 0.6.0 起接入的 C++ / JNI 原生层
archive/python-pure/        纯 Python 桌面版 v4.0–v4.4
archive/python-android/     Python/Kivy + Buildozer 的 0.1.0 Android 工程
releases/                   0.1 至 0.13.3 的 34 个历史 APK
releases/docs/              公测说明与更新日志
releases/SHA256SUMS.txt
third_party/                参考过的 GitHub 项目与许可证说明
keystore.properties.example
```

## 构建

需要 JDK 17、Android SDK（compileSdk 33、build-tools 37.0.0）和 NDK r25b。

```bash
cd source/Java
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_NDK_HOME=/path/to/android-ndk-r25b

# 可选：本地 keystore 配置（不要提交）
cp ../../keystore.properties.example keystore.properties
# 或使用环境变量
export NEBULA_KEYSTORE=/absolute/path/to/nebula-release.jks
export NEBULA_STORE_PASSWORD=...
export NEBULA_KEY_ALIAS=nebula
export NEBULA_KEY_PASSWORD=...

./gradlew assembleRelease
```

仓库**不包含**签名 keystore、密码或 `local.properties`。构建 release 时必须提供自己的签名材料。

## 版本历史

| 版本 | versionCode | 主要内容 |
| --- | --- | --- |
| 0.13.3-beta | 30 | 四款游戏开始界面、游戏循环 token 修复 |
| 0.13.2-beta | 29 | 引擎中心打开回到顶部、点击日志 |
| 0.13.1-beta | 28 | 引擎中心滚动命中修复、高级卡片可点 |
| 0.13.0-beta | 27 | 五引擎、动态壁纸、A/B 图标 |
| 0.12.1-beta | 26 | 个性化主题闪退修复 |
| 0.12.0-beta | 25 | 四款游戏重做 |
| 0.11.0-beta | 24 | 输入法闪退修复、星云弹球 |
| 0.10.3-beta | — | 全局滚动、V1+V2+V3 签名 |
| 0.9.0-beta | — | 早期公测构建 |
| 0.1–0.8 | — | 早期原型/调试构建，见 `releases/` |

## 历史版本归档

三条历史线全部收在 `archive/`：

- **纯 Python 桌面版**：`archive/python-pure/` 有 v4.0、v4.1、v4.2、v4.3、v4.4 五个完整源码包；v4.4 另解包在 `legacy/Python-v4.4/`。
- **Python/Kivy Android 版**：`archive/python-android/` 有 0.1.0 的 `main.py`、`buildozer.spec`、素材、截图和构建日志；APK 是 `releases/星云OS-0.1.0-debug.apk`。
- **Java 版**：`archive/java-source/` 有 0.2.0 到 0.10.0 共 18 个源码快照；0.10.1–0.13.3 的 APK 在 `releases/`，最终源码在 `source/Java/`。
- **Java + C++ 混合版**：0.6.0 起接入 JNI；`archive/hybrid-java-native/` 单独保存了 v0.6.0 和 current 的 `Android.mk`、`Application.mk`、`nebula_native.cpp`，完整工程见同版本 `java-source/`。

历史 zip 里的 keystore、`local.properties` 和明文签名密码已在上传前删除或替换，详见 `archive/README.md`。

## 第三方参考

本项目参考了以下开源项目的思路；**没有把 GPL 代码直接并入本仓库**。Apache-2.0 项目可用于代码级参考，GPL 项目仅用于研究交互和架构，避免许可证污染。详见 `third_party/REFERENCES.md`。

## 许可证

本仓库**不是** OSI 定义的开源许可项目：源代码公开可见，但未授予复制、修改、再分发或商用许可，默认保留所有权利（All rights reserved）。完整声明见根目录 `LICENSE`。第三方项目代码/素材仍归其各自作者和许可证所有。
