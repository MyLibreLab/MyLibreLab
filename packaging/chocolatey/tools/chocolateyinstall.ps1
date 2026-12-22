$ErrorActionPreference = 'Stop'

$toolsDir = Split-Path -Parent $MyInvocation.MyCommand.Definition
$exe = Join-Path $toolsDir 'MyLibreLab.exe'

# Version and checksums are filled in by pack.ps1
$version = '__VERSION__'
$assets = @{
    'x64'   = '__SHA256_X64__'
    'arm64' = '__SHA256_ARM64__'
}

if (-not [Environment]::Is64BitOperatingSystem) { throw 'MyLibreLab requires a 64-bit version of Windows.' }
$arch = if ($env:PROCESSOR_ARCHITECTURE -eq 'ARM64' -or $env:PROCESSOR_ARCHITEW6432 -eq 'ARM64') { 'arm64' } else { 'x64' }

$download = @{
    PackageName    = $env:ChocolateyPackageName
    FileFullPath   = $exe
    Url64bit       = "https://github.com/MyLibreLab/MyLibreLab/releases/download/v$version/MyLibreLab-$version-windows-$arch.exe"
    Checksum64     = $assets[$arch]
    ChecksumType64 = 'sha256'
}
Get-ChocolateyWebFile @download

# Do not keep the console waiting for the application
New-Item -ItemType File -Force -Path "$exe.gui" | Out-Null

$shortcut = Join-Path ([Environment]::GetFolderPath('CommonPrograms')) 'MyLibreLab.lnk'
Install-ChocolateyShortcut -ShortcutFilePath $shortcut -TargetPath $exe -Description 'MyLibreLab'
