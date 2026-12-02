星云 OS 2.0.0 · Windows Desktop
================================

语言栈
- C#：桌面外壳、窗口管理、设置、资源管理器、记事本、计算器、搜索
- C++：NebulaCore 原生核心（引擎评分、哈希、版本）
- Java：NebulaBridge 应用/引擎元数据桥

运行要求
- Windows 7 SP1 / 10 / 11，64 位
- .NET Framework 4.8（Windows 10/11 通常已内置）
- 安装包已内置 Java 8 JRE，无需单独安装 Java

安装
双击 NebulaOS-2.0.0-Setup.exe，按提示安装到当前用户目录，不需要管理员权限。

文件说明
- NebulaOS.exe           C# 主程序
- NebulaCore.dll         C++ 原生核心
- java\NebulaBridge.jar  Java 元数据桥
- jre\                  内置 Java 8 运行时
- assets\               壁纸与图标
- config.ini             位于 %APPDATA%\NebulaOS\config.ini

卸载
开始菜单「卸载星云 OS」，或控制面板 → 程序和功能 → 星云 OS 2.0.0。
