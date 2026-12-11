// SPDX-License-Identifier: MIT
package works.emucore.vb

import com.anyconsole.retro.LibretroCoreService

/** Virtual Boy through Beetle VB (libretro). */
class VbCoreService : LibretroCoreService() {
    override val coreLibrary = "libmednafen_vb_libretro.so"
}
