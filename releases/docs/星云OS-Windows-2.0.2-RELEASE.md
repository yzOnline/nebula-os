# 星云 OS 电脑版 2.0.2（预发布）

## 本次更新
- 新增 GitHub 版本检测：启动 4.5 秒后检查 `desktop-v*` Release，发现新版本弹窗提示；用户点“否”即可取消，不会强制更新。
- 修复 Java 桥兼容性：`NebulaBridge.jar` 改为 `--release 8` 编译，匹配内置 Java 8 JRE，任务栏 JAVA 状态恢复在线。
- 增加字体回退，修复无 `Microsoft YaHei` 环境下 WinForms 启动崩溃。
- 替换 Wine 不支持的图标字符，桌面图标不再显示方框。
- 版本号 2.0.2。

## 产物
- `NebulaOS-2.0.2-Setup.exe`：x64 安装包，安装到 `%LOCALAPPDATA%\NebulaOS`。
- `NebulaOS-2.0.2-Portable.zip`：便携版，解压后运行 `NebulaOS.exe`。

## 已知限制
当前没有真实 Windows 机器，安装包通过交叉编译与 Wine 启动验证；安装、快捷方式和更新弹窗仍需 Windows 实机最终验收。
