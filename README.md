# cores

Plugin cores for Android: each folder under `cores/` is an Android plugin that
runs one emulator behind the `ICore` plugin contract (an AIDL service) and
declares which consoles and file extensions it opens in its manifest.

| Family | Console (folder) |
|---|---|
| Nintendo | NES ([`fceumm`](cores/fceumm), [`nestopia`](cores/nestopia)), SNES ([`bsnes`](cores/bsnes)), Game Boy / Color ([`sameboy`](cores/sameboy), [`mgba`](cores/mgba)), GBA ([`mgba`](cores/mgba)), DS ([`melonds`](cores/melonds)), 3DS ([`azahar`](cores/azahar)), N64 ([`mupen64plus`](cores/mupen64plus)), GameCube / Wii ([`dolphin`](cores/dolphin)), Wii U ([`cemu`](cores/cemu)), Switch ([`cherry`](cores/cherry)), Virtual Boy ([`vb`](cores/vb)), Pokémon mini ([`pokemini`](cores/pokemini)) |
| Sega | Master System / Game Gear ([`gearsystem`](cores/gearsystem)), Mega Drive ([`blastem`](cores/blastem), [`clownmdemu`](cores/clownmdemu)), Mega CD ([`clownmdemu`](cores/clownmdemu)), Saturn ([`saturn`](cores/saturn), [`yabasanshiro`](cores/yabasanshiro)), Dreamcast ([`flycast`](cores/flycast)) |
| Sony | PlayStation ([`pcsx`](cores/pcsx), [`swanstation`](cores/swanstation)), PlayStation 2 ([`lrps2`](cores/lrps2), [`play`](cores/play), [`armsx2`](cores/armsx2)), PlayStation 3 ([`rpcs3`](cores/rpcs3)), PSP ([`ppsspp`](cores/ppsspp)), PS Vita ([`vita3k`](cores/vita3k)) |
| NEC / SNK / Bandai | PC Engine ([`pcefast`](cores/pcefast)), PC-FX ([`pcfx`](cores/pcfx)), Neo Geo CD ([`neocd`](cores/neocd)), Neo Geo Pocket ([`ngp`](cores/ngp)), WonderSwan ([`wswan`](cores/wswan)) |
| Microsoft | Xbox ([`xemu`](cores/xemu)), Xbox 360 ([`xenia`](cores/xenia)) |
| Atari & others | Atari 2600 ([`stella`](cores/stella)), 7800 ([`prosystem`](cores/prosystem)), Lynx ([`handy`](cores/handy)), Jaguar ([`virtualjaguar`](cores/virtualjaguar)), ColecoVision ([`gearcoleco`](cores/gearcoleco)), Arcade ([`mame`](cores/mame)), DOS ([`dosbox`](cores/dosbox)) |

Each module keeps its own license file and notes (what was tested, BIOS files,
known problems) in its folder. The modules are MIT, except `cherry`
(GPL-3.0-or-later); the emulators keep their own licenses. The emulators are not
versioned here: each module's `build-core.ps1` fetches and builds them at a
pinned commit (the Cherry hosts come from Cherry Native's own release APK).

The scripts in `cores/` (`core-common.ps1`, `source-core.ps1`, `source-files.ps1`)
are shared by the build recipes.

## Core packages

The [Cores workflow](.github/workflows/cores.yml) builds every libretro core for
arm64-v8a, packages each one as a `.zip` (the `.so`, its system files, the
manifest's consoles and options as `core.json`, and its README) with
[`tools/package-cores.ps1`](tools/package-cores.ps1), and publishes them with a
`catalog.json` on the latest release:

```
https://github.com/emucore-works/cores/releases/latest/download/catalog.json
```

Frontends that load libretro cores themselves download the packages listed
there and check each one's SHA-256. `cherry` is not a libretro core and only
ships as a plugin APK.

## Plugin APKs

The modules depend on the contract module (`:core-api`) and, for libretro cores,
on `:libretro-host`, which are not in this repository yet: a standalone build
setup is still to be added. Until then the plugin APKs build inside the project
that provides those two.
