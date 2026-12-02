param([string]$Dest)
$ws = New-Object -ComObject WScript.Shell
$exe = Join-Path $Dest 'NebulaOS.exe'
$icon = Join-Path $Dest 'assets\NebulaOS.ico'

$desktop = Join-Path ([Environment]::GetFolderPath('Desktop')) '星云 OS.lnk'
$s = $ws.CreateShortcut($desktop)
$s.TargetPath = $exe
$s.WorkingDirectory = $Dest
$s.IconLocation = $icon
$s.WindowStyle = 1
$s.Description = '星云 OS 2.0.0'
$s.Save()

$menu = Join-Path $env:APPDATA 'Microsoft\Windows\Start Menu\Programs'
$s2 = $ws.CreateShortcut((Join-Path $menu '星云 OS.lnk'))
$s2.TargetPath = $exe
$s2.WorkingDirectory = $Dest
$s2.IconLocation = $icon
$s2.WindowStyle = 1
$s2.Description = '星云 OS 2.0.0'
$s2.Save()

$s3 = $ws.CreateShortcut((Join-Path $menu '卸载星云 OS.lnk'))
$s3.TargetPath = Join-Path $Dest 'Uninstall.bat'
$s3.WorkingDirectory = $Dest
$s3.IconLocation = $icon
$s3.WindowStyle = 7
$s3.Description = '卸载星云 OS'
$s3.Save()
