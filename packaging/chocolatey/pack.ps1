<#
.SYNOPSIS
    Creates the Chocolatey package for a published release.
.PARAMETER Version
    The version of the release without the leading "v".
.PARAMETER OutputDirectory
    The directory for the .nupkg file.
#>
param(
    [Parameter(Mandatory)][ValidatePattern('^\d+(\.\d+){1,3}$')][string]$Version,
    [string]$OutputDirectory = (Join-Path $PSScriptRoot '../../application/build/chocolatey')
)
$ErrorActionPreference = 'Stop'

$sums = (Invoke-WebRequest -UseBasicParsing "https://github.com/MyLibreLab/MyLibreLab/releases/download/v$Version/SHA256SUMS.txt").Content
if ($sums -is [byte[]]) { $sums = [Text.Encoding]::UTF8.GetString($sums) }

function Get-Checksum([string]$Arch) {
    $name = [regex]::Escape("MyLibreLab-$Version-windows-$Arch.exe")
    if ($sums -notmatch "(?m)^([0-9a-fA-F]{64})\s+\*?$name\s*$") { throw "SHA256SUMS.txt has no checksum for $Arch" }
    $Matches[1]
}

New-Item -ItemType Directory -Force $OutputDirectory | Out-Null
$OutputDirectory = (Resolve-Path $OutputDirectory).Path
$work = Join-Path $OutputDirectory 'package'
if (Test-Path $work) { Remove-Item -Recurse -Force $work }
New-Item -ItemType Directory $work | Out-Null
Copy-Item (Join-Path $PSScriptRoot 'mylibrelab.nuspec') $work
Copy-Item -Recurse (Join-Path $PSScriptRoot 'tools') $work

$install = Join-Path $work 'tools/chocolateyinstall.ps1'
$text = (Get-Content -Raw $install).Replace('__VERSION__', $Version).Replace('__SHA256_X64__', (Get-Checksum 'x64')).Replace('__SHA256_ARM64__', (Get-Checksum 'arm64'))
Set-Content -Path $install -Value $text -NoNewline

choco pack (Join-Path $work 'mylibrelab.nuspec') --version $Version --output-directory $OutputDirectory
if ($LASTEXITCODE -ne 0) { throw "choco pack failed with exit code $LASTEXITCODE" }
