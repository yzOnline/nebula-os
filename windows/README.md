# 星云 OS Windows 桌面版

## 2.0.0（当前）

星云 OS 2.0.0 使用 **C# + C++ + Java** 三种语言构建，安装包内置 Java 8 JRE，支持 Windows 7 SP1 / 10 / 11 64 位。

- 目录：`windows/2.0.0/`
- 安装包：`windows/2.0.0/NebulaOS-2.0.0-Setup.exe`（约 27 MB）
- 便携包：`windows/2.0.0/NebulaOS-2.0.0-Portable.zip`（约 39 MB）
- 源码包：`windows/2.0.0/NebulaOS-2.0.0-Source.zip`（约 1.3 MB）
- 源码目录：`windows/2.0.0/source/`
- 说明：`windows/2.0.0/RELEASE.md`
- SHA-256：`windows/2.0.0/SHA256SUMS.txt`

语言分工：

- **C# / WinForms**：桌面外壳、任务栏、开始菜单、设置、此电脑 → 资源管理器、记事本、计算器、搜索
- **C++ / NebulaCore.dll**：版本信息、五档引擎评分、FNV-1a 哈希
- **Java / NebulaBridge.jar**：应用目录与引擎元数据桥

主要功能：

- 全屏星云壁纸桌面、底部任务栏、开始菜单、搜索
- 此电脑管理设备与驱动器，资源管理器作为入口
- 引擎中心：五档引擎，C++ 核心评分，Lv.3 起可切换
- 设置：壁纸、Lv.1–Lv.5 用户权限、开发者选项；Lv.6 系统保留
- 关于系统：连续点击图标 3 次开启开发者模式
- 记事本、计算器、应用/文件搜索

> 构建环境为 Linux，安装包与 PE 产物已完成编译、归档校验，但尚未在真实 Windows 机器上做点击/拖动/窗口验收。仅提供 x64；Windows exe/dll 未签名。

## 1.0.0（旧版，保留）

1.0.0 是纯 Python + tkinter 桌面版，32 位安装包，内置 Python 3.8.10 x86 + Tcl/Tk 8.6。

- 安装包：`windows/NebulaOS-1.0.0-Setup.exe`
- 源码：`windows/source/`
- 构建说明：`windows/BUILD.md`
- SHA-256：`windows/SHA256SUMS.txt`

1.0.0 的「此电脑」是设备与驱动器管理入口，「资源管理器」是其中常用位置；「关于系统」图标三击开启开发者模式。
