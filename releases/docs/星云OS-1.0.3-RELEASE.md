# 星云 OS 1.0.3 正式版

> 1.0.3 是在 1.0.2 基础上做代码审核和兼容性修复的正式版，Android 端发布。

## 版本

| 项目 | 内容 |
| --- | --- |
| 版本 | 1.0.3（versionCode 34） |
| 包名 | `com.nebula.nebulaos` |
| 最低系统 | Android 7.0（API 24） |
| ABI | `arm64-v8a`、`armeabi-v7a` |
| 签名 | V1 + V2 + V3 |

## 本次审核与修复

1. **Lint 从 2 errors 降到 0 errors**
   - 基础 `values/styles.xml` 不再直接使用 API 27 的 `windowLayoutInDisplayCutoutMode`。
   - 新增 `values-v27/styles.xml`，只在 Android 8.1+ 启用 shortEdges，Android 7/8 不会解析未知框架属性。

2. **Manifest 调试开关修正**
   - 移除硬编码的 `android:debuggable="false"`。
   - release 由 build type 保持不可调试，debug 由 build type 自动设为可调试，避免 debug 包行为漂移。

3. **无障碍点击修正**
   - `NebulaView` 补 `performClick()`，桌面图标点击时同步调用，解决自定义 View 重写 `onTouchEvent` 但未实现 `performClick` 的告警。

4. **更新检测保留**
   - 1.0.2 的 GitHub Releases 检测、可取消弹窗和 6 小时缓存继续保留。
   - 已安装 1.0.2 的设备会在 v1.0.3 发布后检测到新版本并弹窗；1.0.3 自身不会对自己弹。

## 文件与校验

| 文件 | SHA-256 |
| --- | --- |
| `NebulaOS-1.0.3-release.apk` | `3d57d3ab1a3991ab37535592e7fa3516a1718be201a53a25006044e946feadf7` |
| `NebulaOS-1.0.3-debug.apk` | `dbba97832942c33f086f6aee6b25501615d09e4ca41c8955d8d292a04070d31d` |
| `NebulaOS-1.0.3-source.zip` | `c925ca6396a02428611bea473294dc4d198d6ca75a9181af7bb88caeacb1aa00` |

## 已知

- 没有真机/模拟器，1.0.3 只完成编译、Lint、V1+V2+V3 签名和清单校验；未做真机安装与点击验收。
- 默认 `apksigner verify` 因 minSdk 24 会显示 V1=false；用 `--min-sdk-version 21` 可看到 V1/V2/V3 全为 true。
- Windows 1.0.0 安装包本次不变；1.0.3 是 Android 正式版。
