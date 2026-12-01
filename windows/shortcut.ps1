param([string]$Dest)
$ws = New-Object -ComObject WScript.Shell
$desktop = [Environment]::GetFolderPath('Desktop') + '\星云 OS.lnk'
$s = $ws.CreateShortcut($desktop)
$s.TargetPath = Join-Path $Dest 'NebulaOS.bat'
$s.WorkingDirectory = $Dest
$s.IconLocation = Join-Path $Dest 'NebulaOS.ico'
$s.WindowStyle = 7
$s.Description = '星云 OS 1.0.0'
$s.Save()
$menu = Join-Path $env:APPDATA 'Microsoft\Windows\Start Menu\Programs'
$s2 = $ws.CreateShortcut((Join-Path $menu '星云 OS.lnk'))
$s2.TargetPath = Join-Path $Dest 'NebulaOS.bat'
$s2.WorkingDirectory = $Dest
$s2.IconLocation = Join-Path $Dest 'NebulaOS.ico'
$s2.WindowStyle = 7
$s2.Description = '星云 OS 1.0.0'
$s2.Save()
$s3 = $ws.CreateShortcut((Join-Path $menu '卸载星云 OS.lnk'))
$s3.TargetPath = Join-Path $Dest 'Uninstall.bat'
$s3.WorkingDirectory = $Dest
$s3.IconLocation = Join-Path $Dest 'NebulaOS.ico'
$s3.WindowStyle = 7
$s3.Description = '卸载星云 OS'
$s3.Save()
