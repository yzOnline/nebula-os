@echo off
chcp 65001 >nul
setlocal
set "SRC=%~dp0"
set "DEST=%LOCALAPPDATA%\NebulaOS"
if exist "%DEST%" rd /s /q "%DEST%"
mkdir "%DEST%" >nul 2>&1
xcopy "%SRC%python" "%DEST%\python" /E /I /Y /Q >nul
xcopy "%SRC%app" "%DEST%\app" /E /I /Y /Q >nul
copy /Y "%SRC%NebulaOS.ico" "%DEST%\NebulaOS.ico" >nul
copy /Y "%SRC%NebulaOS.bat" "%DEST%\NebulaOS.bat" >nul
copy /Y "%SRC%Uninstall.bat" "%DEST%\Uninstall.bat" >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%SRC%shortcut.ps1" "%DEST%"
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /v DisplayName /d "星云 OS 1.0.0" /f >nul
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /v DisplayVersion /d "1.0.0" /f >nul
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /v Publisher /d "Yotta Zero Studio" /f >nul
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /v InstallLocation /d "%DEST%" /f >nul
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /v UninstallString /d "\"%DEST%\Uninstall.bat\"" /f >nul
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /v DisplayIcon /d "%DEST%\NebulaOS.ico" /f >nul
start "" "%DEST%\NebulaOS.bat"
exit /b 0
