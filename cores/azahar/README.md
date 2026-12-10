# Azahar (3DS libretro plugin)

Plugin core for Nintendo 3DS, using the
[Azahar](https://github.com/azahar-emu/azahar) libretro core through the `libretro-host` module.
Azahar merged the main Citra forks after Citra was taken down; its libretro core
lives in the same repository and is the one the libretro buildbot ships.

- Decrypted games only (`.3ds`, `.cci`, `.cxi`, `.3dsx`, `.app` and the
  compressed `z*` forms). Some games need system data (Mii, shared font) dumped
  from the user's own 3DS; no BIOS ships with the plugin.
- Both screens come in one frame; a finger outside the touch controls is the
  touch screen. Save states work.

## Licenses

- The code in this module (Kotlin, manifest, scripts) is MIT, see [LICENSE](LICENSE).
- Azahar belongs to its authors, under the **GNU General Public License 3.0 or later**
  (GPL-3.0-or-later). The APK ships `libazahar_libretro.so`, built without
  modifications from <https://github.com/azahar-emu/azahar> at release `2127.1`
  (commit `b354888d38e94d3d0df487ffa8be5759b1741ff4`, pinned in `build-core.ps1`).
  Anyone distributing the APK must offer the corresponding source code (that
  address and commit) and keep this notice.
- The core runs in a separate process and talks to the shell only through the
  AIDL contract; the shell is not a derivative work of Azahar.

## Building

A large build (submodules, heavy C++, NDK 29): it runs on GitHub CI and the `.so`
comes out in the `core-azahar` artifact of the Android workflow. Outside CI:
git, Android NDK 29.0.14206865, CMake 3.30+, Ninja and PowerShell 7.

```powershell
pwsh -File cores\azahar\build-core.ps1 -Jobs 4
```
