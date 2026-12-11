// SPDX-License-Identifier: MIT
package works.emucore.pokemini

import com.anyconsole.retro.LibretroCoreService

/** Pokémon mini through PokeMini (libretro). */
class PokeMiniCoreService : LibretroCoreService() {
    override val coreLibrary = "libpokemini_libretro.so"
}
