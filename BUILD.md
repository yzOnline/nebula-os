# 构建说明

## 环境

- JDK 17
- Android SDK：compileSdk 33、build-tools 37.0.0
- NDK：r25b（25.1.8937393）
- Gradle：仓库自带 wrapper 8.14.3

## 签名

仓库不提交 keystore。复制 `keystore.properties.example` 到 `source/Java/keystore.properties`，填入自己的路径和密码；或设置：

```bash
export NEBULA_KEYSTORE=/absolute/path/to/your.jks
export NEBULA_STORE_PASSWORD=...
export NEBULA_KEY_ALIAS=...
export NEBULA_KEY_PASSWORD=...
```

## 构建

```bash
cd source/Java
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_NDK_HOME=/path/to/android-ndk-r25b
./gradlew assembleRelease
```

产物在 `app/build/outputs/apk/release/`。正式包需自行用 `apksigner` 验证 V1/V2/V3。
