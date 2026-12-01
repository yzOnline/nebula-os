# 星云 OS 1.0.1 修复版 · 说明

> 1.0.1 是针对 1.0.0 反馈的 Android 修复版。Windows 安装包仍是 1.0.0，不受影响。

## 版本

| 项目 | 内容 |
| --- | --- |
| 版本 | 1.0.1（versionCode 32） |
| 包名 | `com.nebula.nebulaos` |
| 最低系统 | Android 7.0（API 24） |
| ABI | `arm64-v8a`、`armeabi-v7a` |
| 签名 | V1 + V2 + V3 |

## 修复内容

1. **「关于系统」点不开**
   1.0.0 的窗口初始 x 固定为 120dp，而关于窗口宽 460dp（小屏会被夹到屏幕宽减 40dp）。在 360–420dp 宽的手机上，窗口右侧大幅超出屏幕，看起来像没有打开。
   1.0.1 让所有新窗口的初始位置按屏幕边界夹取；关于系统窗口改为屏幕居中。

2. **桌面图标没有按动效果**
   按下时图标缩小 10%，增加青色描边、外圈高亮和投影；松开后恢复。单击打开、长按菜单、拖动排序逻辑不变。

## 安装

1. 下载 `NebulaOS-1.0.1-release.apk`；
2. 直接覆盖安装 1.0.0，签名和包名一致；
3. 需要看日志或调试，可改用 `NebulaOS-1.0.1-debug.apk`，它与正式包同证书、带 debuggable。

## 文件与校验

| 文件 | SHA-256 |
| --- | --- |
| `NebulaOS-1.0.1-release.apk` | `0dd807a32e9c4b549175e5b63a7d9b7ab98872f5de40ffd0b36a0b205af58a90` |
| `NebulaOS-1.0.1-debug.apk` | `09f8eb2d213fb0022d29c5321a3038023c462908160ad20edd818f570d043519` |
| `NebulaOS-1.0.1-source.zip` | `02d4744ec6b7b927b819018670de93e495676a5f8969f620e9d9abf718713fd3` |

## 已知

- 没有真机/模拟器，1.0.1 只完成编译、V1+V2+V3 签名和清单校验，未做真机点击验收。
- 默认 `apksigner verify` 因 APK 的 minSdk 是 24 会显示 V1=false；用 `apksigner verify --min-sdk-version 21` 可看到 V1/V2/V3 全为 true。
