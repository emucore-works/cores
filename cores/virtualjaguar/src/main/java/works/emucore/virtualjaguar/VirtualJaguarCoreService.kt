// SPDX-License-Identifier: MIT
package works.emucore.virtualjaguar

import com.anyconsole.retro.LibretroCoreService

/** Atari Jaguar through Virtual Jaguar (libretro). */
class VirtualJaguarCoreService : LibretroCoreService() {
    override val coreLibrary = "libvirtualjaguar_libretro.so"
}
