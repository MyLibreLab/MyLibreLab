$ErrorActionPreference = 'Stop'

$shortcut = Join-Path ([Environment]::GetFolderPath('CommonPrograms')) 'MyLibreLab.lnk'
if (Test-Path $shortcut) { Remove-Item $shortcut -Force }
