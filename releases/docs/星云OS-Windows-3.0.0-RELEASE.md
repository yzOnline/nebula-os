# 星云 OS 电脑版 3.0.0 最终版

这是星云 OS Windows 桌面端的最终版本，发布后停止功能更新与版本迭代。

## 本次变更
- 版本号 3.0.0。
- 功能冻结：移除启动后的 GitHub 更新检查，不再弹更新提示。
- 保留 2.0.2 的 Java 8 桥接修复、字体回退、图标字符修复和更新弹窗代码（已停用）。
- 安装包内置 Java 8 JRE，目标 .NET Framework 4.8，Windows x64。
- 项目许可证改为 MIT：允许自由使用、修改、再发布和商用。

## 产物
- `NebulaOS-3.0.0-Setup.exe`：x64 安装包，安装到 `%LOCALAPPDATA%\NebulaOS`。
- `NebulaOS-3.0.0-Portable.zip`：便携版，解压后运行 `NebulaOS.exe`。

## 验收说明
已通过 .NET 编译、Java 8 目标编译、SFX 完整性与 7-Zip 解包校验。当前没有真实 Windows 机器，安装、快捷方式和窗口交互仍需 Windows 实机最终验收。
