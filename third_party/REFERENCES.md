# GitHub 参考项目

## 可直接参考代码（Apache-2.0）

### OpenLauncherTeam/openlauncher

- 地址：https://github.com/OpenLauncherTeam/openlauncher
- 许可证：Apache-2.0
- 可借鉴：分页桌面、Dock、拖放、隐藏应用、图标包、搜索入口。
- 注意：项目已停止维护，代码库较旧；适合参考结构，不建议整体替换当前自绘桌面。

### DingMouRen/VideoWallpaper

- 地址：https://github.com/DingMouRen/VideoWallpaper
- 许可证：Apache-2.0
- 可借鉴：把本地 MP4 设置为桌面视频壁纸的封装思路、`SET_WALLPAPER` 权限和生命周期处理。
- 当前星云 OS 使用自己的 `TextureView + MediaPlayer` 桌面背景层，没有直接复制该项目代码。

## 仅作研究参考（GPL-3.0，勿直接并入闭源包）

### LawnchairLauncher/lawnchair

- 地址：https://github.com/LawnchairLauncher/lawnchair
- 许可证：GPL 系（以仓库 LICENSE 为准）
- 可借鉴：现代 Launcher 的桌面/抽屉手势、图标加载、搜索交互。
- 不建议直接复制代码到闭源 APK。

### legendsayantan/Extendroid

- 地址：https://github.com/legendsayantan/Extendroid
- 许可证：GPL-3.0
- 可借鉴：桌面式多窗口、窗口拖拽/缩放、最小化预览。
- 仅参考交互，不直接搬代码。

### maocide/UndeadWallpaper

- 地址：https://github.com/maocide/UndeadWallpaper
- 许可证：GPL-3.0
- 可借鉴：ExoPlayer + OpenGL 视频壁纸管线、循环衔接和 GPU 变换。
- 仅参考架构，不直接搬代码。

## 结论

当前最值得落地的是 OpenLauncher 的**应用抽屉/图标包/隐藏应用**思路，以及 VideoWallpaper 的**独立视频壁纸服务**思路；两者都是 Apache-2.0。GPL 项目只用于理解实现，不进入本仓库源码。
