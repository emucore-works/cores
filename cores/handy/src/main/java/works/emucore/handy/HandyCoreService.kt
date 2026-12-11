// SPDX-License-Identifier: MIT
package works.emucore.handy

import com.anyconsole.retro.LibretroCoreService
import java.io.File

/** Atari Lynx through Handy (libretro). Needs the Atari Lynx BIOS (lynxboot.img). */
class HandyCoreService : LibretroCoreService() {
    override val coreLibrary = "libhandy_libretro.so"

    // Without the BIOS the core just rejects the game, without saying why.
    override fun prepareSystem() {
        super.prepareSystem()
        val bios = File(systemDir, "lynxboot.img")
        check(bios.isFile) {
            "Falta a BIOS do Atari Lynx (lynxboot.img). No app, toque em Adicionar e escolha o arquivo da BIOS."
        }
    }
}
