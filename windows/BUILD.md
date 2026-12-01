# Windows 安装包构建说明

本项目在 Linux 云主机上交叉构建 Windows 安装包，不需要 Wine / NSIS / MinGW。

## 组成

- `source/app.py`：桌面版主程序
- `source/wallpapers/`：内置壁纸
- Python 3.8.10 x86 embeddable：`python-3.8.10-embed-win32.zip`
- Tcl/Tk 8.6 x86：从 Python 官方 `win32/tcltk.msi` 提取 `_tkinter.pyd`、`tcl86t.dll`、`tk86t.dll`、`tcl/`
- 7-Zip SFX 安装器模块：LZMA SDK 的 `bin/7zSD.sfx`
- `install.bat` / `Uninstall.bat` / `shortcut.ps1`：当前用户安装、快捷方式、卸载注册表

## 目录

```text
stage/NebulaOS/
  python/            Python 运行时 + Lib/tkinter + tcl/
  app/app.py         桌面版
  NebulaOS.bat       启动脚本
  install.bat        安装脚本
  Uninstall.bat      卸载脚本
  shortcut.ps1       创建快捷方式
```

## 打包

```bash
7zz a -t7z -m0=lzma2 -mx=9 payload.7z .
cat 7zSD.sfx sfx-config.txt payload.7z > NebulaOS-1.0.0-Setup.exe
```

`sfx-config.txt` 使用 `RunProgram="install.bat"`，安装器解压到临时目录后执行安装脚本，脚本把文件复制到 `%LOCALAPPDATA%\NebulaOS` 并创建快捷方式。

## 注意

- 仓库不提交 Python 运行时、keystore 或构建缓存，只提交源码、脚本和最终安装包。
- Windows 7 需要 SP1 + 通用 C 运行库；Windows 10/11 自带。
