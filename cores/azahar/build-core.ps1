# SPDX-License-Identifier: MIT
# Builds the Azahar (3DS) libretro core for arm64-v8a from source
# (https://github.com/azahar-emu/azahar, release 2127.1 pinned below) and copies
# it into the plugin's jniLibs. Same recipe as Azahar's own libretro workflow
# (.github/workflows/libretro.yml, job libretro-android): NDK 29, android-21,
# -DENABLE_LIBRETRO=ON, target azahar_libretro. It is a big build: it runs on
# GitHub CI (.github/workflows/android.yml), not on the PC.
#
#   pwsh -File cores/azahar/build-core.ps1 -Jobs 4
param(
    [string]$Commit = "b354888d38e94d3d0df487ffa8be5759b1741ff4",
    [int]$Jobs = 1,
    [string]$Deps = ""
)
$ErrorActionPreference = "Stop"
$here = Split-Path -Parent $MyInvocation.MyCommand.Path

& (Join-Path $here "../source-core.ps1") -Name azahar -Repo https://github.com/azahar-emu/azahar.git -Commit $Commit `
    -Module $here -Library libazahar_libretro.so -Jobs $Jobs -Deps $Deps -Submodules `
    -NdkVersion "29.0.14206865" `
    -CMakeArgs @("-DENABLE_LIBRETRO=ON", "-DENABLE_TESTS=OFF") -Target azahar_libretro -Output bin/Release/azahar_libretro.so
