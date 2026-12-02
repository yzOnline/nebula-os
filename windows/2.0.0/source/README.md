# 星云 OS 2.0.0 · Windows Desktop

星云 OS 桌面版 2.0.0，使用三种语言分工：

- **C#**：桌面外壳、窗口管理、设置、此电脑 / 资源管理器、记事本、计算器、搜索
- **C++**：NebulaCore 原生核心，负责引擎评分、状态哈希和版本信息
- **Java**：NebulaBridge 应用目录与引擎元数据桥

安装包已内置 Java 8 JRE，不依赖系统 Java。

## 安装包

- 文件：`NebulaOS-2.0.0-Setup.exe`
- 大小：约 27 MB
- 安装位置：`%LOCALAPPDATA%\NebulaOS`
- 权限：当前用户安装，不需要管理员权限
- 快捷方式：桌面「星云 OS」、开始菜单「星云 OS」、开始菜单「卸载星云 OS」
- 卸载：开始菜单「卸载星云 OS」，或控制面板 → 程序和功能

## 系统要求

| 项目 | 要求 |
| --- | --- |
| 系统 | Windows 7 SP1 / 10 / 11，64 位 |
| 运行时 | .NET Framework 4.8 |
| Java | 已内置 Java 8 JRE |
| 架构 | x64 |

Windows 10/11 通常已内置 .NET Framework 4.8；Windows 7 SP1 需要单独安装 .NET Framework 4.8。

## 2.0.0 功能

- 全屏星云壁纸桌面，底部任务栏、开始菜单、搜索
- 此电脑：设备与驱动器，资源管理器作为其中入口
- 资源管理器：目录浏览、返回上级、打开文件
- 引擎中心：五档 NebulaCore 引擎，C++ 核心实时评分
- 设置：壁纸预设、Lv.1–Lv.5 权限、开发者选项
- 关于系统：版本与语言栈；连续点击图标 3 次开启开发者模式
- 记事本、计算器、应用/文件搜索
- 权限门槛：Lv.3 可切换引擎，Lv.5 可使用开发者选项

## 源码结构

```text
desktop2.0/
  NebulaOS.csproj        C# 工程
  src/                   C# 源码
  cpp/NebulaCore.cpp     C++ 原生核心
  java/NebulaBridge.java Java 元数据桥
  assets/                壁纸与图标
  stage/NebulaOS/        打包暂存目录（含内置 JRE，不提交仓库）
```

## 构建

见 `BUILD.md`。
