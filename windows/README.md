# 星云 OS Windows 桌面版 1.0.0

这是星云 OS 的 Windows 版本，基于纯 Python + tkinter 的 v4.4 桌面版移植，打包为单文件安装包。

## 安装包

- 文件：`NebulaOS-1.0.0-Setup.exe`
- 大小：约 13 MB
- 安装位置：`%LOCALAPPDATA%\NebulaOS`（当前用户目录，不需要管理员权限）
- 快捷方式：桌面「星云 OS」、开始菜单「星云 OS」、开始菜单「卸载星云 OS」
- 卸载：开始菜单「卸载星云 OS」，或控制面板 → 程序和功能 → 星云 OS 1.0.0
- SHA-256：`14299c0be8ff499045f5e19982f45301a6c8ca41a5085ffd720512394c4e4e59`

## 系统要求

| 项目 | 要求 |
| --- | --- |
| 系统 | Windows 7 SP1 / Windows 10 / Windows 11 |
| 架构 | 32 位安装包，可在 32/64 位 Windows 上运行 |
| 运行时 | 已内置 Python 3.8.10 x86 + Tcl/Tk 8.6；无需单独安装 Python |
| 依赖 | Windows 7 需要已安装通用 C 运行库（KB2999226，通常随 Windows Update 安装） |

## 1.0.0 桌面版改动

- 「此电脑」改为管理电脑本身：设备与驱动器（C:/D:/云盘）+ 常用位置；资源管理器是其中入口，不再和此电脑混为一层。
- 「关于系统」左上角系统图标连续点击 3 次开启开发者模式；开启后「设置」出现「开发者选项」，可关闭开发者模式。
- 版本号统一为 1.0.0。

## 从源码运行

```bat
python app.py
```

只需要 Python 3.8+ 与 tkinter；`wallpapers/` 目录内是内置壁纸，`Pillow` 可选（不装则使用 tkinter 原生渲染）。

## 构建安装包

见 `BUILD.md`。安装包使用 7-Zip SFX 模块 + `install.bat`，不依赖 NSIS 或 PyInstaller。
