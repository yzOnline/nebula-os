# 星云 OS Android 3.0.0 最终版

这是星云 OS Android 端的最终版本，发布后停止功能更新与版本迭代。

## 本次变更
- 版本号 3.0.0 / versionCode 40。
- 功能冻结：进入桌面后不再检查 GitHub 新版本，也不会再弹更新提示。
- 保留 2.0.3 的窗口居中、多窗口阶梯错位、图标按压动画修复。
- 运行时仍为 Java + C++/JNI + Python 3.10（Chaquopy），正式版 V2 + V3 签名。
- 项目许可证改为 MIT：允许自由使用、修改、再发布和商用。

## 产物
- `NebulaOS-3.0.0-release.apk`：最终正式版。
- `NebulaOS-3.0.0-debug.apk`：最终调试版。

## 验收说明
已通过 Gradle 编译、`apksigner` 校验和 `aapt` 版本检查。云主机没有 Android 真机或模拟器，安装与触控仍建议在真机做最后确认。
