# 星云 OS 1.0.0 正式版 · 说明

> Java 自绘 Android 桌面外壳 + Windows 桌面版。1.0.0 是第一个大版本，Android 与 Windows 同步发布。

## Android

| 项目 | 内容 |
| --- | --- |
| 版本 | 1.0.0（versionCode 31） |
| 包名 | com.nebula.nebulaos |
| 最低系统 | Android 7.0（API 24） |
| 目标系统 | Android 13（API 33） |
| 架构 | Java 外壳 + C++ 原生核心（arm64-v8a / armeabi-v7a） |
| 签名 | Yotta Zero 正式签名；V1 + V2 + V3 |
| 正式包 SHA-256 | `6dfaa730a9ce37a20769c83b4533c809409c2bbbd9f6291710dd35f44fd5f246` |
| Debug 包 SHA-256 | `e9eed81790b1a57840e1e4707e59deb153788c1309706ffe12b476b8a4b526ae` |

安装：

1. 下载 `星云OS-1.0.0-release.apk`；
2. 允许「安装未知来源应用」；
3. 如果手机里是旧调试签名版，先卸载再装正式版；本次 debug 包也用正式 keystore 签名，可覆盖正式版，但保留 debuggable 标记。

## Windows

| 项目 | 内容 |
| --- | --- |
| 文件 | `windows/NebulaOS-1.0.0-Setup.exe` |
| 大小 | 约 13 MB |
| 系统 | Windows 7 SP1 / 10 / 11（32 位安装包，32/64 位系统可用） |
| 安装位置 | `%LOCALAPPDATA%\NebulaOS`，不需要管理员权限 |
| SHA-256 | `15022782c8aa7b5d0ac0000e4a62347cea28b8acd339d2f8273877f333359857` |

Windows 7 需要通用 C 运行库（KB2999226）；Windows 10/11 自带。

## 1.0.0 重点

- 开发者模式：关于系统图标三击开启，设置中出现开发者选项（布局边界、触摸坐标、原生基准、关闭开发者模式）。
- 此电脑 / 资源管理器：此电脑管理设备与驱动器；资源管理器作为常用位置进入，负责文件浏览与返回上级。
- 游戏修复：游戏窗口移出页面滚动层，开始界面固定，点击开始后独立帧循环驱动；打开游戏强制回到开始界面。
- Windows 桌面版：此电脑/资源管理器同样拆分；关于系统图标支持三击开发者模式；版本号 1.0.0。
- 授权：从 1.0.0 起源码公开，但禁止抄袭、二创、再发布；只允许修改后提交原作者审核。

## 签名与校验

```bash
sha256sum 星云OS-1.0.0-release.apk 星云OS-1.0.0-debug.apk
apksigner verify --verbose --min-sdk-version 21 星云OS-1.0.0-release.apk
```

正式包已确认 V1 + V2 + V3 三种签名方案。
