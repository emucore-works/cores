// SPDX-License-Identifier: MIT
package works.emucore.melonds

import com.anyconsole.retro.LibretroCoreService

/** Nintendo DS through melonDS (libretro). */
class MelonDsCoreService : LibretroCoreService() {
    override val coreLibrary = "libmelonds_libretro.so"
}
