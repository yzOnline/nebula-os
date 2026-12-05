<p align="center">
  <img src="docs/assets/nebula-icon.png" width="144" height="144" alt="星云 OS 应用图标">
</p>

<h1 align="center">星云 OS（NebulaOS）</h1>


星云 OS 是一个 Android 桌面系统外壳：Java 自绘界面与窗口管理，C++ 原生层做加速，2.0.0 起接入 Python 计算层。当前版本：Android **4.0.0 / versionCode 41**；Windows 桌面版 **3.0.0**。

> 本仓库用于保存星云 OS 的源代码、更新日志和历次构建 APK。仓库中的 APK 均为测试/公测构建，正式分发前请自行确认签名和内容。

> **开源许可**
>
> 从 3.0.0 最终版起，星云 OS 的代码、构建脚本和文档以 **MIT License** 完全开源，允许自由使用、复制、修改、合并、发布、再发布、商用和分发，只需保留版权声明与许可证文本。完整条款见根目录 `LICENSE`。
>
> 第三方组件、字体、JRE、第三方图片/素材仍归各自作者和原许可证所有，不因本项目的 MIT 许可证而改变授权。

## 4.0.0 更新：星云安全管家联动

- **安装检测**：星云 OS 启动、回到桌面时检查 `com.nebula.guard` 是否已安装，并通过 Android 11+ 的 `<queries>` 声明获得包可见性。
- **桌面图标**：检测到星云安全后，桌面和开始菜单自动增加“星云安全管家”，使用薄荷绿盾牌图标；未安装时不显示。
- **点击联动**：点击图标通过 `getLaunchIntentForPackage("com.nebula.guard")` 直接打开星云安全，不在星云 OS 内另开空窗口。
- **动态刷新**：安装或卸载星云安全后回到星云 OS，图标会自动出现或移除，不需要重启系统。

## 当前版本

- 包名：`com.nebula.nebulaos`
- minSdk 24 / targetSdk 33 / compileSdk 33
- ABI：`arm64-v8a`、`armeabi-v7a`
- 4.0.0 APK：`releases/星云OS-4.0.0-release.apk`（GitHub Release 同步提供）
- 三语言：Java + C++ / NDK + Python 3.10（Chaquopy 17.2）
- 签名：V2 + V3
- Windows 桌面版 3.0.0：`windows/3.0.0/NebulaOS-3.0.0-Setup.exe`（C# + C++ + Java，Windows 7 SP1 / 10 / 11 x64）
- Windows 1.0.0 旧版：`windows/NebulaOS-1.0.0-Setup.exe`（Python + tkinter，32 位）
- 项目图标 / 社交预览：`docs/assets/nebula-icon.png`、`docs/assets/social-preview.png`

## 目录

```text
source/Java/                当前 4.0.0 Android 工程（Java + C++ + Python，可直接导入 Android Studio）
windows/                    Windows 桌面版；2.0.0 三语言版在 windows/2.0.0/，1.0.0 Python 版保留在根目录
source/Java/gradlew         Gradle Wrapper（8.14.3）
legacy/Python/              早期 Python/tkinter 桌面原型
legacy/Python-v4.4/         纯 Python 桌面版 v4.4（v4.0–v4.4 的 zip 在 archive/）
archive/java-source/        0.2.0–0.10.0 Java 源码快照（清理签名材料后）
archive/hybrid-java-native/ 0.6.0 起接入的 C++ / JNI 原生层
archive/python-pure/        纯 Python 桌面版 v4.0–v4.4
archive/python-android/     Python/Kivy + Buildozer 的 0.1.0 Android 工程
releases/                   0.1 至 1.0.4 的历史 APK
releases/docs/              公测说明与更新日志
releases/SHA256SUMS.txt
third_party/                参考过的 GitHub 项目与许可证说明
keystore.properties.example
```

## 构建

需要 JDK 17、Android SDK（compileSdk 33、build-tools 37.0.0）、NDK r25b，以及 GitHub 可访问的 Maven Central（Chaquopy 首次构建会下载 CPython 运行时）。

```bash
cd source/Java
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
export ANDROID_NDK_HOME=/path/to/android-ndk-r25b

# 可选：本地 keystore 配置（不要提交）
cp ../../keystore.properties.example keystore.properties
# 或使用环境变量
export NEBULA_KEYSTORE=/absolute/path/to/nebula-release.jks
export NEBULA_STORE_PASSWORD=...
export NEBULA_KEY_ALIAS=nebula
export NEBULA_KEY_PASSWORD=...

./gradlew assembleRelease
```

仓库**不包含**签名 keystore、密码或 `local.properties`。构建 release 时必须提供自己的签名材料。

## 版本历史

| 版本 | versionCode | 主要内容 |
| --- | --- | --- |
| 4.0.0 | 41 | 星云安全管家联动：检测 `com.nebula.guard`，桌面/开始菜单动态显示并直接启动 |
| 3.0.0 | 40 | 三语言最终版：Java + C++ / NDK + Python，窗口管理、五引擎与权限等级 |
| 2.0.2 | 38 | 引擎卡片防连点、侧边滚轮 0.85 映射、选中态加强、账户输入框边界、更新弹窗延后 |
| 2.0.1 | 37 | 冷启动把 Python 初始化移到后台，引擎评分异步刷新；修正 Python 3.10 标识 |
| 2.0.0 | 36 | Android 三语言版：Java 外壳 + C++ / JNI + Python 3.10 引擎评分与目录层；引擎卡片显示 Python 评分 |
| 2.0.0-desktop | — | Windows 桌面版重写：C# WinForms 外壳 + C++ NebulaCore.dll + Java NebulaBridge.jar，内置 JRE，Lv.1–Lv.6 权限、开发者模式、引擎中心 |
| 1.0.4 | 35 | 六级用户权限（Lv.6 系统保留）、账户设置可滚动、搜索结果可滚动且搜索框固定置顶 |
| 1.0.3 | 34 | Lint 0 errors、API 24–26 刘海属性兼容、Manifest debug 控制修正、无障碍 performClick |
| 1.0.2 | 33 | GitHub Releases 新版检测、可取消更新弹窗、6 小时检查缓存 |
| 1.0.1 | 32 | 关于系统窗口居中/不再点不开、桌面图标按压反馈、V1+V2+V3 重签 |
| 1.0.0 | 31 | 开发者模式（关于图标三击）、此电脑 → 资源管理器层级、游戏触控/开始界面修复、Windows 桌面版 |
| 0.13.2-beta | 29 | 引擎中心打开回到顶部、点击日志 |
| 0.13.1-beta | 28 | 引擎中心滚动命中修复、高级卡片可点 |
| 0.13.0-beta | 27 | 五引擎、动态壁纸、A/B 图标 |
| 0.12.1-beta | 26 | 个性化主题闪退修复 |
| 0.12.0-beta | 25 | 四款游戏重做 |
| 0.11.0-beta | 24 | 输入法闪退修复、星云弹球 |
| 0.10.3-beta | — | 全局滚动、V1+V2+V3 签名 |
| 0.9.0-beta | — | 早期公测构建 |
| 0.1–0.8 | — | 早期原型/调试构建，见 `releases/` |

## 历史版本归档

三条历史线全部收在 `archive/`：

- **纯 Python 桌面版**：`archive/python-pure/` 有 v4.0、v4.1、v4.2、v4.3、v4.4 五个完整源码包；v4.4 另解包在 `legacy/Python-v4.4/`。
- **Python/Kivy Android 版**：`archive/python-android/` 有 0.1.0 的 `main.py`、`buildozer.spec`、素材、截图和构建日志；APK 是 `releases/星云OS-0.1.0-debug.apk`。
- **Java 版**：`archive/java-source/` 有 0.2.0 到 0.10.0 共 18 个源码快照；0.10.1–0.13.3 的 APK 在 `releases/`，最终源码在 `source/Java/`。
- **Java + C++ 混合版**：0.6.0 起接入 JNI；`archive/hybrid-java-native/` 单独保存了 v0.6.0 和 current 的 `Android.mk`、`Application.mk`、`nebula_native.cpp`，完整工程见同版本 `java-source/`。

历史 zip 里的 keystore、`local.properties` 和明文签名密码已在上传前删除或替换，详见 `archive/README.md`。

## 2.0.2 Android 交互修复

- 引擎卡片 320ms 防连点；侧边滚轮改为 0.85 映射；选中态加强。
- 账户页输入框滚出窗口时隐藏；更新检查延后到 4.2 秒。

## 2.0.1 Android 启动优化

- Python 初始化移到后台线程，桌面先显示，再异步补齐评分。
- 引擎评分按当前 Java 堆占用计算，未就绪显示 `评分 --`。
- Python 运行时标识修正为 3.10。

## 2.0.0 Android 三语言版

- **Java**：Activity、Canvas 自绘界面、窗口管理、账户、更新检测。
- **C++ / JNI**：`libnebula.so` 提供原生版本、ABI、基准测试；NDK r25b 构建两个 ABI。
- **Python 3.10**：Chaquopy 17.2 内置 CPython；`nebula_engine.py` 负责五档引擎评分和应用目录，Java 通过 `PythonBridge` 调用。
- **引擎评分**：轻核 56、流光 72、静海 78、极光 88、星云 95；设备负载升高时按档位扣分。
- **构建**：`cd source/Java && ./gradlew assembleDebug assembleRelease`；首次构建需要联网下载 Chaquopy 运行时。

## 2.0.0 Windows 桌面版

- **语言栈**：C# WinForms 负责桌面外壳、任务栏、开始菜单、设置、此电脑/资源管理器、记事本、计算器、搜索；C++ `NebulaCore.dll` 提供版本、五档引擎评分与 FNV-1a 哈希；Java `NebulaBridge.jar` 提供应用目录与引擎元数据。
- **系统要求**：Windows 7 SP1 / 10 / 11，x64；.NET Framework 4.8；安装包内置 Java 8 JRE。
- **权限**：Lv.1–Lv.5 用户可设置，Lv.6 系统保留；Lv.3 起可切换引擎，Lv.5 起可用开发者选项。
- **开发者模式**：关于系统图标连续点击 3 次开启，设置中出现开发者选项。
- **安装**：`windows/2.0.0/NebulaOS-2.0.0-Setup.exe`，安装到 `%LOCALAPPDATA%\NebulaOS`；另有 Portable ZIP 和 Source ZIP。
- **构建说明**：`windows/2.0.0/source/BUILD.md`。

## 1.0.4 用户权限与滚动修复

- **六级用户权限**：Lv.1 访客、Lv.2 标准用户、Lv.3 信任用户、Lv.4 管理员、Lv.5 超级管理员、Lv.6 系统级。Lv.6 由系统保留，用户界面最多只能设置到 Lv.5。
- **权限门槛**：Lv.3 起可切换 NebulaCore 引擎；Lv.4 起可打开任务管理器；Lv.5 起可使用开发者选项。
- **账户设置可滚动**：账户页内容超出窗口时可上下拖动，用户名/密码输入框跟随滚动，底部保存按钮不再卡在窗口外。
- **搜索可滚动**：搜索结果不再截断为 7 条；所有匹配应用和文件都可滚动查看、点击打开。
- **搜索框置顶**：搜索框保持原生控件固定在标题栏下方，结果列表只在下方的独立裁剪区滚动，不会覆盖搜索框。
- **构建**：versionCode 35 / 1.0.4；正式包 V1 + V2 + V3，另发 debug 包；Lint 0 errors / 21 warnings。

## 1.0.3 正式版审核

- **Android Lint**：0 errors / 21 warnings；剩余警告为图标形状、WebView JS、DrawAllocation 等设计性提示。
- **API 24–26**：`windowLayoutInDisplayCutoutMode` 从基础 `values/styles.xml` 移到 `values-v27/styles.xml`，Android 7/8 不再解析未知属性。
- **调试开关**：Manifest 不再硬编码 `debuggable=false`，由 release/debug build type 自动控制。
- **无障碍**：`NebulaView` 补 `performClick()`，图标点击时同步触发。

## 1.0.2 更新检测

- **自动检查**：登录进入桌面 2.6 秒后，在后台访问 `https://github.com/yzOnline/nebula-os/releases/latest`，读取 302 跳转的 tag。
- **弹窗提示**：仅当远端 tag 高于当前 `versionName` 时显示「发现新版本」，列出当前版本和最新版本。
- **可取消**：「稍后」或标题栏关闭只取消本次提示；同一版本 24 小时内不再重复弹。点「去 GitHub 更新」跳到 Release 页面，由用户自行下载。
- **不阻塞**：网络请求在独立线程，失败只写 `NebulaUpdate` 日志，不影响桌面；成功检查后 6 小时内不重复请求。

## 1.0.1 修复要点

- **关于系统点不开**：小屏上 460dp 宽的窗口初始 x 固定 120dp，右侧超出屏幕；现在所有新窗口按屏幕边界夹取，关于系统窗口直接居中。
- **图标按动反馈**：桌面图标按下时缩小、加青色描边和投影，松开恢复；单击打开、长按菜单和拖动排序保持原逻辑。

## 1.0.0 更新要点

- **开发者模式**：在「关于系统」连续点击左上角系统图标 3 次开启；开启后「设置」出现「开发者选项」，可切换布局边界、触摸坐标，并运行原生基准。
- **此电脑 / 资源管理器**：此电脑改为「设备与驱动器 + 常用位置」的电脑管理入口；资源管理器作为常用位置进入，负责浏览 C:/D:/云盘、桌面、文档、下载、图片等层级。
- **游戏修复**：游戏窗口不再参与页面滚动，开始界面固定在窗口内，点击「开始游戏」后由独立帧循环驱动；避免拖动被页面滚动吞掉导致画面像静态图片。
- **Windows**：从纯 Python v4.4 桌面版打包 Windows 7/10/11 安装包；安装到用户目录，不要求管理员权限。

## 第三方参考

本项目参考了以下开源项目的思路；**没有把 GPL 代码直接并入本仓库**。Apache-2.0 项目可用于代码级参考，GPL 项目仅用于研究交互和架构，避免许可证污染。详见 `third_party/REFERENCES.md`。

## 许可证

本项目采用 **MIT License**，是 OSI 认可的开源许可证：允许使用、复制、修改、发布、再发布、商用和分发，只需在所有副本或重要部分中保留版权声明和许可证文本。完整条款见根目录 `LICENSE`。第三方项目代码、字体、JRE 和图片素材仍归其各自作者与许可证所有。
