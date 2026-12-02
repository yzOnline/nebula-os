# 星云 OS Android 2.0.2

## 版本

- 版本号：2.0.2
- versionCode：38
- 包名：`com.nebula.nebulaos`
- minSdk 24 / targetSdk 33 / compileSdk 33
- ABI：`arm64-v8a`、`armeabi-v7a`

## 本次更新

- **引擎卡片防连点**：320ms 内的重复点击直接忽略，避免快速点两下触发重复切换、动态壁纸重载和图标解码。
- **引擎侧边滚轮**：拖动映射从 1:1 改为 0.85:1，滚轮不再一碰就滑到底，长列表更容易停在想要的位置。
- **选中态加强**：当前引擎卡片底色和描边透明度提高，一眼能看出哪一档在用。
- **账户页输入框边界**：用户名/密码输入框滚动出窗口可视区时自动隐藏，不再浮到标题栏或窗口底部外面。
- **更新弹窗延后**：进入桌面后的检查从 2.6 秒改为 4.2 秒，避开开机动画和桌面首帧，减少“刚进来就弹窗”的打扰。
- **保留 2.0.1**：Python 初始化仍在后台线程，引擎评分异步刷新；Python 异常不会阻塞桌面主线程。

## 构建

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_NDK_HOME=/path/to/android-ndk-r25b
./gradlew assembleDebug assembleRelease
```

## 验收状态

- Java、C++ 双 ABI、Chaquopy Python 打包均通过。
- Release APK 约 37 MB，V2 + V3 签名校验通过。
- 当前环境没有 Android 真机/模拟器，未完成实际点击、滚轮拖动和冷启动验收；首轮反馈请附 `adb logcat -s NebulaPython NebulaEngine AndroidRuntime`。
