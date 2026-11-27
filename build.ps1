<#
TaCZ creative-tab fix -- build script (offline, no Gradle).

Usage:
  powershell -ExecutionPolicy Bypass -File build.ps1 -Asm "C:\path\asm-9.6.jar"

Produces build\tacz-creativetabfix-1.0.0.jar
#>
param(
    [Parameter(Mandatory = $true)][string]$Asm,
    [string]$Jdk
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$out = Join-Path $root 'build'
$classes = Join-Path $out 'classes'
$tools = Join-Path $out 'tools'
$asmExtract = Join-Path $out 'asm'

if (-not (Test-Path $Asm)) { throw "asm jar not found: $Asm" }

$javac = 'javac'
$jar = 'jar'
$java = 'java'
if ($Jdk) {
    $javac = Join-Path $Jdk 'bin\javac.exe'
    $jar = Join-Path $Jdk 'bin\jar.exe'
    $java = Join-Path $Jdk 'bin\java.exe'
}

Remove-Item -Recurse -Force $out -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $classes, $tools, $asmExtract | Out-Null

# 1) the class that gets injected into TaCZ
& $javac -d $classes -encoding UTF-8 --release 17 `
    (Join-Path $root 'src\com\tacz\guns\client\resource\CreativeTabRefresher.java')
if ($LASTEXITCODE -ne 0) { throw 'javac (refresher) failed' }

# 2) the patcher tool
& $javac -d $tools -encoding UTF-8 --release 17 -cp $Asm (Join-Path $root 'src\PatchTool.java')
if ($LASTEXITCODE -ne 0) { throw 'javac (PatchTool) failed' }

# 3) unzip ASM so it can be bundled
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::ExtractToDirectory($Asm, $asmExtract)

# 4) package: tool classes + refresher (fixed path) + asm + manifest
$target = Join-Path $out 'tacz-creativetabfix-1.0.0.jar'
$stage = Join-Path $out 'stage'
New-Item -ItemType Directory -Force -Path $stage | Out-Null
Copy-Item "$tools\*" $stage -Recurse -Force
Copy-Item (Join-Path $asmExtract 'org') (Join-Path $stage 'org') -Recurse -Force

$refresherDir = Join-Path $stage 'com\tacz\guns\client\resource'
New-Item -ItemType Directory -Force -Path $refresherDir | Out-Null
Copy-Item (Join-Path $classes 'com\tacz\guns\client\resource\CreativeTabRefresher.class') $refresherDir -Force

# drop modules / license files that would confuse a fat jar
Remove-Item (Join-Path $stage 'module-info.class') -ErrorAction SilentlyContinue

& $jar --create --file $target --main-class PatchTool -C $stage .
if ($LASTEXITCODE -ne 0) { throw 'jar failed' }

$item = Get-Item $target
$hash = (Get-FileHash $target -Algorithm SHA256).Hash
Write-Host ''
Write-Host "built : $($item.FullName)"
Write-Host "size  : $($item.Length) bytes"
Write-Host "sha256: $hash"
Write-Host ''
Write-Host 'smoke test (needs a TaCZ 1.20.1 jar):'
Write-Host "  & '$java' -jar '$target' <tacz.jar> <out.jar>"
