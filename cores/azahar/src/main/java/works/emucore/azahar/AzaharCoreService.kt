// SPDX-License-Identifier: MIT
package works.emucore.azahar

import com.anyconsole.retro.LibretroCoreService

/** Nintendo 3DS through Azahar (libretro). Both screens come in one frame; the finger is the touch screen. */
class AzaharCoreService : LibretroCoreService() {
    override val coreLibrary = "libazahar_libretro.so"
}
