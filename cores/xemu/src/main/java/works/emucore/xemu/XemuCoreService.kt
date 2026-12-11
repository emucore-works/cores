// SPDX-License-Identifier: MIT
package works.emucore.xemu

import com.anyconsole.retro.LibretroCoreService

/** Original Xbox through xemu (libretro), with Vulkan. Needs the MCPX boot ROM and flash BIOS in system/xemu. */
class XemuCoreService : LibretroCoreService() {
    override val coreLibrary = "libxemu_libretro.so"
}
