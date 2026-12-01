# 星云 OS 1.0.2 · GitHub 更新检测版

> 1.0.2 新增自动检查 GitHub 新版本；发现更高版本时弹窗提示，用户可以取消。

## 版本

| 项目 | 内容 |
| --- | --- |
| 版本 | 1.0.2（versionCode 33） |
| 包名 | `com.nebula.nebulaos` |
| 最低系统 | Android 7.0（API 24） |
| ABI | `arm64-v8a`、`armeabi-v7a` |
| 签名 | V1 + V2 + V3 |

## 更新检测逻辑

1. 登录进入桌面 2.6 秒后，后台访问 `https://github.com/yzOnline/nebula-os/releases/latest`。
2. 跟随 GitHub 的 302 跳转，从最终地址 `/tag/vX.Y.Z` 读取最新 tag，不调用 GitHub API，避开匿名 API 的 60 次/小时限流。
3. 与当前 `versionName` 做数字段比较；只有远端更高时才弹「发现新版本」。
4. 弹窗提供「稍后」和「去 GitHub 更新」。点「稍后」或标题栏关闭都只取消本次提示，同一版本 24 小时内不再重复弹。
5. 点「去 GitHub 更新」用系统浏览器打开 Release 页面，下载由用户确认。
6. 检查成功后在 `update_check_at` 记时间，6 小时内不重复请求；失败只写 `NebulaUpdate` 日志，不影响桌面。

## 文件与校验

| 文件 | SHA-256 |
| --- | --- |
| `NebulaOS-1.0.2-release.apk` | `fe76267f2c0dbd8da76adc6b99f596d7821a610f7fe08f3f632b12099a2e920b` |
| `NebulaOS-1.0.2-debug.apk` | `4e5f2bea7aebf6179d654d26482036698e7e1373dea01786c53111ae7191e9d5` |
| `NebulaOS-1.0.2-source.zip` | `9e36d15d29f383f654a1fdbb2d9bcb4d55f8e8ed9291e30a56e035a25e0043ac` |

## 已知

- 没有真机/模拟器，1.0.2 只完成编译、V1+V2+V3 签名和清单校验，未做真机网络请求与弹窗点击验收。
- 当前 GitHub 最新 Release 是 v1.0.1；1.0.2 自身不会提示，已安装 1.0.1 的设备会检测到 v1.0.2 并弹窗。
- 默认 `apksigner verify` 因 minSdk 24 会显示 V1=false；用 `--min-sdk-version 21` 可看到 V1/V2/V3 全为 true。
