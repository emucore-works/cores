// SPDX-License-Identifier: MIT
package works.emucore.ngp

import com.anyconsole.retro.LibretroCoreService

/** Neo Geo Pocket and Pocket Color through Beetle NGP (libretro). */
class NgpCoreService : LibretroCoreService() {
    override val coreLibrary = "libmednafen_ngp_libretro.so"
}
