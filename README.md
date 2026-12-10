# cores

Plugin cores for Android: each folder under `cores/` is an Android plugin APK that
runs one emulator behind the `ICore` plugin contract (an AIDL service) and
declares which consoles and file extensions it opens in its manifest.

| Console | Folder | Emulator | Module license | Status |
|---|---|---|---|---|
| Switch, Switch 2 (`.nup`) | [`cores/cherry`](cores/cherry) | [Cherry Native](https://github.com/skoghostz/cherry-native) game hosts | GPL-3.0-or-later | prototype |
| 3DS | [`cores/azahar`](cores/azahar) | [Azahar](https://github.com/azahar-emu/azahar) (its libretro target) | MIT (the emulator keeps its own license) | experimental |

Each module keeps its own license file and notes in its folder. The emulators
are not versioned here: each module's `build-core.ps1` fetches or builds them
(the Cherry hosts come from Cherry Native's own release APK).

The scripts in `cores/` (`core-common.ps1`, `source-core.ps1`, `source-files.ps1`)
are shared by the build recipes.

## Building

The modules depend on the contract module (`:core-api`) and, for libretro cores,
on `:libretro-host`, which are not in this repository yet: a standalone build
setup is still to be added. Until then the modules build inside the project that
provides those two.
