// SPDX-License-Identifier: MIT
package works.emucore.pcfx

import com.anyconsole.retro.LibretroCoreService
import java.io.File

/** PC-FX through Beetle PC-FX (libretro). Needs the PC-FX BIOS (pcfx.rom). */
class PcfxCoreService : LibretroCoreService() {
    override val coreLibrary = "libmednafen_pcfx_libretro.so"

    // Without the BIOS the core just rejects the game, without saying why.
    override fun prepareSystem() {
        super.prepareSystem()
        val bios = File(systemDir, "pcfx.rom")
        check(bios.isFile) {
            "Falta a BIOS do PC-FX (pcfx.rom). No app, toque em Adicionar e escolha o arquivo da BIOS."
        }
    }
}
