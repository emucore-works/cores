// SPDX-License-Identifier: MIT
package works.emucore.bsnes

import com.anyconsole.retro.LibretroCoreService

/** Super Nintendo through bsnes (libretro). */
class BsnesCoreService : LibretroCoreService() {
    override val coreLibrary = "libbsnes_libretro.so"
}
