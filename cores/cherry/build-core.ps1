# SPDX-License-Identifier: GPL-3.0-or-later
# Native parts of the Cherry Native core, taken from Cherry Native's own
# release APK (github.com/skoghostz/cherry-native), pinned by tag and SHA-256.
#
# Cherry builds its hosts on a Mac (zsh, .NET 10, one host per game title), so
# rebuilding them here is not worth it: the release APK already carries every
# piece we need, built from the commit in its tag.
#   lib/arm64-v8a/*.so   the game hosts (libnxhost_<title ID>.so and their JNI
#                        shims libnxlaunch_<title ID>.so, _s1 for Switch 1),
#                        the shader translator, the packer and CPython
#   assets/pack          python.zip and tools.zip, for preparing a game
#   assets/fonts         the shared-font stand-in the host serves to games
#   assets/profiles      per-game profiles (Switch 1's generic host)
#
#   pwsh cores/cherry/build-core.ps1
param(
    [string]$Tag = "v1.1.1-330",
    [string]$Asset = "CherryNative-1.1.1-330.apk",
    [string]$Sha256 = "512a4a263e1d5dd4216a04b7c2060253679c15e6d5e8e206ded6dbb5cc32f463"
)
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

$main = Join-Path $PSScriptRoot "src/main"
$libs = Join-Path $main "jniLibs/arm64-v8a"
$assets = Join-Path $main "assets"
$work = Join-Path ([IO.Path]::GetTempPath()) "cherry-core"
New-Item -ItemType Directory -Force $work | Out-Null
$apk = Join-Path $work $Asset

if (-not (Test-Path $apk) -or (Get-FileHash -Algorithm SHA256 $apk).Hash.ToLowerInvariant() -ne $Sha256) {
    $url = "https://github.com/skoghostz/cherry-native/releases/download/$Tag/$Asset"
    Write-Host "downloading $url"
    Invoke-WebRequest -UseBasicParsing $url -OutFile $apk
}
$got = (Get-FileHash -Algorithm SHA256 $apk).Hash.ToLowerInvariant()
if ($got -ne $Sha256) { throw "SHA-256 of $Asset is $got, expected $Sha256" }

Remove-Item -Recurse -Force $libs, $assets -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $libs, $assets | Out-Null

$keep = @("assets/pack/", "assets/fonts/", "assets/profiles/", "assets/advanced/", "assets/digest/", "assets/notices/")
$zip = [IO.Compression.ZipFile]::OpenRead($apk)
try {
    $count = 0
    foreach ($e in $zip.Entries) {
        $name = $e.FullName
        if ($name.EndsWith("/")) { continue }
        $dst = $null
        if ($name -like "lib/arm64-v8a/*.so") { $dst = Join-Path $libs ($name.Substring("lib/arm64-v8a/".Length)) }
        elseif ($keep | Where-Object { $name.StartsWith($_) }) { $dst = Join-Path $assets ($name.Substring("assets/".Length)) }
        if (-not $dst) { continue }
        New-Item -ItemType Directory -Force (Split-Path -Parent $dst) | Out-Null
        [IO.Compression.ZipFileExtensions]::ExtractToFile($e, $dst, $true)
        $count++
    }
    Write-Host "$count files from $Asset"
} finally {
    $zip.Dispose()
}

# The tag the files came from, for the core's About and logs.
Set-Content -Encoding utf8 (Join-Path $assets "cherry-release.txt") "$Tag $Sha256"
