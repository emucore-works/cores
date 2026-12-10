# Cherry Native (Switch plugin)

Plugin core for Nintendo Switch and Switch 2 games in the `.nup` format,
running [Cherry Native](https://github.com/skoghostz/cherry-native)'s game hosts
as a core for AnyConsole-compatible frontends: the game gets the frontend's
library, menu and controls, and Cherry's own app is not needed.

**Prototype.** Status and limits:
- No save states: Cherry runs the game's own code natively in the plugin's
  process, with its GPU state in Vulkan, so there is no compact machine state
  to snapshot. The game's own saves work.
- One game per process: Cherry's host cannot be restarted, so the plugin's
  process ends with the game.
- Needs Android 13+ and Vulkan 1.3. `VK_EXT_map_memory_placed` is better;
  stock Adreno drivers lack it and the host falls back to aliasing the memory
  through a file descriptor.
- GPU driver: the one picked in the frontend's settings (ICore API 8,
  `setGpuDriver`), unpacked in the plugin's files and loaded through
  libadrenotools. With an older shell, the plugin downloads Cherry's
  recommended driver itself (the `cherry.driver` option turns that off).

## How it works

- `build-core.ps1` takes the native parts from Cherry Native's release APK,
  pinned by tag and SHA-256: the hosts (`libnxhost_<title ID>.so` for each
  Switch 2 title it supports, `libnxhost_s1.so` for Switch 1), their JNI shims
  (`libnxlaunch_*.so`), the packer (CPython, `tools.zip`) and fonts.
- `dev.nxnative.android.Native` declares the same JNI methods as Cherry's
  launcher, so the shims bind to it. `TextInput`, `UserPicker` and
  `CtrlScreen` are the callback classes the shim looks up by name.
- `CherryCoreService` is the `ICore` service: it hands the shell's Surface to
  the host, turns the shared-memory pad into a gamepad the host knows, and
  starts the host on the `.nup` and its prepared pack.

## Licenses

- Cherry Native's Android build (its launcher and `libnxhost`, which links
  LSFG, and the shader translator) is **GPL-3.0-or-later** as a whole; see its
  [NOTICE](https://github.com/skoghostz/cherry-native/blob/main/android/NOTICE.md).
  The plugin APK ships those libraries unmodified, from the release named in
  `build-core.ps1`; their source is that repository at that tag.
- This module (Java, Kotlin, manifest, scripts) is GPL-3.0-or-later too, see
  [LICENSE](LICENSE), because it carries code from Cherry's launcher.
- The plugin talks to the shell only through the AIDL contract, in another
  process; the shell is not a derivative work of Cherry Native.

## Building

Only on CI (the APK is over 250 MB). Outside CI:

```powershell
pwsh -File cores/cherry/build-core.ps1
```
