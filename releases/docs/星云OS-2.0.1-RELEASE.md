# 星云 OS Android 2.0.1

## 版本

- 版本号：2.0.1
- versionCode：37
- 包名：`com.nebula.nebulaos`
- minSdk 24 / targetSdk 33 / compileSdk 33
- ABI：`arm64-v8a`、`armeabi-v7a`

## 本次更新

- **冷启动不再等 Python**：2.0.0 在 `onCreate` 里同步启动 Chaquopy，CPython 首次加载会拖慢桌面出现；2.0.1 把 Python 初始化移到后台线程，先显示桌面，再补齐 Python 状态。
- **引擎评分异步刷新**：Python 就绪后回调 UI，按当前 Java 堆占用重新计算五档评分；未就绪时卡片显示 `评分 --`，不再显示旧值或卡住。
- **修正 Python 版本标识**：Chaquopy 运行时实际是 CPython 3.10，关于页由 3.12 改为 3.10。
- **保留三语言架构**：Java 外壳 + C++ / JNI + Python 3.10 引擎评分。
- **保留 2.0.0 功能**：六级权限、开发者模式、更新检测、账户页滚动、搜索框置顶、游戏修复。

## 构建

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_NDK_HOME=/path/to/android-ndk-r25b
./gradlew assembleDebug assembleRelease
```

## 验收状态

- Java 编译、C++ 双 ABI 编译、Chaquopy Python 打包均通过。
- Release APK 约 37 MB，V2 + V3 签名校验通过。
- 当前环境没有 Android 真机/模拟器，未完成实际安装与冷启动计时；首轮反馈请附 `adb logcat -s NebulaPython NebulaEngine AndroidRuntime`。
