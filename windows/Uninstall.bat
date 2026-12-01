@echo off
chcp 65001 >nul
del /q "%USERPROFILE%\Desktop\星云 OS.lnk" >nul 2>&1
del /q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\星云 OS.lnk" >nul 2>&1
del /q "%APPDATA%\Microsoft\Windows\Start Menu\Programs\卸载星云 OS.lnk" >nul 2>&1
reg delete "HKCU\Software\Microsoft\Windows\CurrentVersion\Uninstall\NebulaOS" /f >nul 2>&1
set "DEST=%LOCALAPPDATA%\NebulaOS"
(
echo @echo off
echo timeout /t 2 ^>nul
echo rd /s /q "%DEST%"
) > "%TEMP%\nebula_uninstall.bat"
start "" /min "%TEMP%\nebula_uninstall.bat"
exit /b 0
