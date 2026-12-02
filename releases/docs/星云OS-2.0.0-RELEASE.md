# 星云 OS Android 2.0.0

## 版本

- 版本号：2.0.0
- versionCode：36
- 包名：`com.nebula.nebulaos`
- minSdk 24 / targetSdk 33 / compileSdk 33
- ABI：`arm64-v8a`、`armeabi-v7a`

## 三语言架构

Android 2.0.0 在 1.0.4 的 Java + C++ 基础上接入 Python 计算层：

- **Java**：Activity 生命周期、Canvas 自绘界面、窗口管理、输入、账户、更新检测。
- **C++ / JNI**：`libnebula.so` 提供原生版本信息、ABI 和基准测试，NDK r25b 构建。
- **Python 3.10**：Chaquopy 17.2 内置 CPython，`nebula_engine.py` 提供五档引擎评分和应用目录数据；Java 通过 `PythonBridge` 同步调用。

## 新增与调整

- 引擎中心每张卡片新增 `Python 评分`：轻核 56、流光 72、静海 78、极光 88、星云 95；负载升高时由 Python 按档位扣分。
- 「关于系统」增加 Python 状态行，显示 Python 版本/引擎评分层是否已接管。
- 版本标识从 1.0.4 更新为 2.0.0；安装包文件名、关于页和引擎页同步更新。
- 保留 1.0.4 的六级用户权限、开发者模式、更新检测、账户页滚动、搜索框固定置顶和游戏修复。
- 保留 V2 + V3 签名；minSdk 24 下 V1 不再作为必需校验项。

## 构建

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_NDK_HOME=/path/to/android-ndk-r25b
./gradlew assembleDebug assembleRelease
```

Chaquopy 首次构建会从 Maven Central 下载 CPython 运行时；离线环境需要预先缓存 `com.chaquo.python:gradle:17.2.0` 及对应 ABI 运行时。

## 验收状态

- Java 编译通过；C++ NDK 两个 ABI 编译通过；Python 模块在 CPython 3.12 下逻辑测试通过。
- Release APK 已用 V2 + V3 签名并通过 `apksigner verify`。
- 当前构建环境没有 Android 真机/模拟器，未完成实际安装、启动、引擎卡片点击与滚动验收。首轮真机反馈需要附 `adb logcat` 中 `NebulaPython` / `NebulaEngine` 相关日志。
