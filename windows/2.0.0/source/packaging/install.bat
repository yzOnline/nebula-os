@echo off
chcp 65001 >nul
setlocal
set "SRC=%~dp0"
set "DEST=%LOCALAPPDATA%\NebulaOS"

rem 检查 .NET Framework 4.8（Windows 10/11 通常已内置，Windows 7 需安装）
set "REL="
for /f %%a in ('powershell -NoProfile -Command "(Get-ItemProperty 'HKLM:\SOFTWARE\Microsoft\NET Framework Setup\NDP\v4\Full' -ErrorAction SilentlyContinue).Release" 2^>nul') do set "REL=%%a"
if not defined REL goto no_net
if %REL% LSS 528040 goto no_net

if exist "%DEST%" rd /s /q "%DEST%"
mkdir "%DEST%" >nul 2>&1
xcopy "%SRC%." "%DEST%\" /E /I /Y /Q >nul
copy /Y "%SRC%assets\NebulaOS.ico" "%DEST%\NebulaOS.ico" >nul

powershell -NoProfile -ExecutionPolicy Bypass -File "%SRC%shortcut.ps1" "%DEST%"

reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /v DisplayName /d "星云 OS 2.0.0" /f >nul
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /v DisplayVersion /d "2.0.0" /f >nul
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /v Publisher /d "Yotta Zero Studio" /f >nul
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /v InstallLocation /d "%DEST%" /f >nul
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /v UninstallString /d "\"%DEST%\Uninstall.bat\"" /f >nul
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /v DisplayIcon /d "%DEST%\assets\NebulaOS.ico" /f >nul

start "" "%DEST%\NebulaOS.exe"
exit /b 0

:no_net
echo.
echo 星云 OS 2.0.0 需要 Microsoft .NET Framework 4.8。
echo Windows 10/11 通常已内置；Windows 7 SP1 请先安装 .NET Framework 4.8。
echo 正在打开下载页...
start "" "https://dotnet.microsoft.com/download/dotnet-framework/net48"
pause
exit /b 1
