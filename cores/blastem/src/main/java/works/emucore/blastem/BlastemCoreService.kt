// SPDX-License-Identifier: MIT
package works.emucore.blastem

import com.anyconsole.retro.LibretroCoreService

/** Mega Drive / Genesis through BlastEm (libretro). */
class BlastemCoreService : LibretroCoreService() {
    override val coreLibrary = "libblastem_libretro.so"
}
