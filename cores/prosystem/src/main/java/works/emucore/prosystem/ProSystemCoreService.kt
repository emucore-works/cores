// SPDX-License-Identifier: MIT
package works.emucore.prosystem

import com.anyconsole.retro.LibretroCoreService

/** Atari 7800 through ProSystem (libretro). */
class ProSystemCoreService : LibretroCoreService() {
    override val coreLibrary = "libprosystem_libretro.so"
}
