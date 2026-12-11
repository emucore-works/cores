// SPDX-License-Identifier: MIT
package works.emucore.dolphin

import com.anyconsole.retro.LibretroCoreService

/** Wii through Dolphin (libretro). Same .so as the GameCube; the service only changes the console. */
class DolphinWiiCoreService : LibretroCoreService() {
    override val coreLibrary = "libdolphin_libretro.so"

    override val hasSystemAssets = true
}
