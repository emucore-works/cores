// SPDX-License-Identifier: MIT
package works.emucore.fceumm

import com.anyconsole.retro.LibretroCoreService

/** NES and Famicom through FCEUmm (libretro). */
class FceummCoreService : LibretroCoreService() {
    override val coreLibrary = "libfceumm_libretro.so"
}
