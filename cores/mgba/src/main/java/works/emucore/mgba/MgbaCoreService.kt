// SPDX-License-Identifier: MIT
package works.emucore.mgba

import com.anyconsole.retro.LibretroCoreService

/** Game Boy Advance, Game Boy and Game Boy Color through mGBA (libretro). */
class MgbaCoreService : LibretroCoreService() {
    override val coreLibrary = "libmgba_libretro.so"
}
