# 星云 OS 2.0.0 Windows 桌面版构建说明

本工程在 Linux 上交叉构建 Windows 安装包，不需要真实 Windows 机器。产物为 x64 Windows PE 和 7-Zip SFX 安装器。

## 工具链

| 工具 | 用途 | 本次使用版本 |
| --- | --- | --- |
| .NET SDK | 编译 C# / WinForms，目标 .NET Framework 4.8 | 8.0.428 |
| Zig | 交叉编译 Windows x64 C++ DLL | 0.13.0 |
| JDK | 编译 Java 8 兼容 jar | 17.0.21 |
| 7-Zip | 生成 SFX 安装包 | 7zz |
| Java 8 Windows JRE | 随安装包内置 | Temurin 8u514 |

## 1. 编译 C++ 核心

```bash
zig c++ -target x86_64-windows-gnu -shared -O2 \
  -static-libgcc -static-libstdc++ \
  cpp/NebulaCore.cpp -o dist/NebulaCore.dll
```

## 2. 编译 Java 桥

```bash
javac --release 8 -encoding UTF-8 -d build/java java/NebulaBridge.java
jar cfe dist/NebulaBridge.jar NebulaBridge -C build/java .
```

## 3. 编译 C# 桌面程序

```bash
dotnet build -c Release
# 输出：bin/Release/net48/NebulaOS.exe
```

`NebulaOS.csproj` 固定 `PlatformTarget=x64`，因为 `NebulaCore.dll` 是 x64。目标框架为 `net48`，因此 Windows 7 SP1 可用，但需要 .NET Framework 4.8。

## 4. 组装 stage

```text
stage/NebulaOS/
  NebulaOS.exe
  NebulaCore.dll
  java/NebulaBridge.jar
  jre/                     Java 8 Windows JRE
  assets/wallpaper.png
  assets/NebulaOS.ico
  install.bat
  Uninstall.bat
  shortcut.ps1
  NebulaOS.bat
  README.txt
```

## 5. 生成安装包

```bash
cd stage/NebulaOS
7zz a -t7z -m0=lzma2 -mx=9 payload.7z .
cd ../..
cat 7zSD.sfx sfx-config.txt stage/NebulaOS/payload.7z > dist/NebulaOS-2.0.0-Setup.exe
```

`install.bat` 会检查 .NET Framework 4.8，复制到 `%LOCALAPPDATA%\NebulaOS`，创建快捷方式并写入卸载注册表。安装包不包含签名证书和私钥。
