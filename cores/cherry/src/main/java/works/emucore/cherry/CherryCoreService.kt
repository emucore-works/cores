// SPDX-License-Identifier: GPL-3.0-or-later
package works.emucore.cherry

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.Process
import android.util.Log
import android.view.Surface
import com.anyconsole.core.CallerCheck
import com.anyconsole.core.ICore
import com.anyconsole.core.InputChannel
import java.io.File

/**
 * Switch and Switch 2 games (`.nup`) through Cherry Native's hosts.
 *
 * What the contract gets and what it does not:
 * - Video, sound and the pad: yes, in the host's own way (Vulkan into the
 *   shell's Surface, AAudio, the pad as Android gamepads).
 * - Save states, rewind, run-ahead, cheats, reset, speed: no. The game's code
 *   runs natively in this process; there is no machine state to snapshot.
 * - One game per process: the process ends when the shell lets go.
 */
class CherryCoreService : Service() {

    private val caller by lazy { CallerCheck(this) }
    private val game by lazy { CherryGame(this) }

    @Volatile private var romName: String? = null
    @Volatile private var driver = "auto"
    /** The shell picked the driver (setGpuDriver): [shellDriver], null = the phone's own. */
    @Volatile private var shellChose = false
    @Volatile private var shellDriver: File? = null

    private val binder = object : ICore.Stub() {
        override fun getApiVersion(): Int {
            caller.enforce()
            return ICore.API_VERSION
        }

        override fun setOption(key: String?, value: String?) {
            caller.enforce()
            when (key) {
                ICore.OPTION_ROM_NAME -> romName = value
                ICore.OPTION_AUDIO -> game.setAudio(value != "off")
                OPTION_DRIVER -> driver = if (value == "system") "system" else "auto"
            }
        }

        override fun loadGame(rom: ParcelFileDescriptor?) {
            caller.enforce()
            game.start(requireNotNull(rom), romName) {
                when {
                    shellChose -> shellDriver
                    driver == "system" -> null
                    else -> GpuDrivers.ensure(this@CherryCoreService)
                }
            }
        }

        override fun setGpuDriver(id: String?, zip: ParcelFileDescriptor?): Boolean {
            caller.enforce()
            shellDriver = if (zip == null || id.isNullOrEmpty()) {
                zip?.close()
                null
            } else {
                // A zip that does not unpack falls back to the phone's own driver.
                runCatching { GpuDrivers.fromShell(this@CherryCoreService, id, zip) }
                    .onFailure { Log.w("CherryCore", "GPU driver $id", it) }
                    .getOrNull()
                    ?.let(GpuDrivers::usable)
            }
            shellChose = true
            return true
        }

        override fun setSurface(surface: Surface?) {
            caller.enforce()
            game.setSurface(surface)
        }

        override fun setInputChannel(channel: ParcelFileDescriptor?) {
            caller.enforce()
            channel?.use { pfd -> InputChannel.open(pfd)?.let(game::setInput) }
        }

        override fun getOptions(): String {
            caller.enforce()
            // With the shell's choice (Settings > GPU driver) this one does not apply.
            if (shellChose) return "[]"
            return """[{"key":"$OPTION_DRIVER","desc":"GPU driver (next start)","value":"$driver","values":["auto","system"]}]"""
        }

        override fun getStats(): String {
            caller.enforce()
            return game.stats()
        }

        // What Cherry's hosts do not have.
        override fun saveState(): ByteArray = ByteArray(0).also { caller.enforce() }
        override fun loadState(state: ByteArray?) = caller.enforce()
        override fun saveStateTo(file: ParcelFileDescriptor?): Boolean { caller.enforce(); file?.close(); return false }
        override fun loadStateFrom(file: ParcelFileDescriptor?): Boolean { caller.enforce(); file?.close(); return false }
        override fun addFile(name: String?, file: ParcelFileDescriptor?) { caller.enforce(); file?.close() }
        override fun reset(): Boolean { caller.enforce(); return false }
        override fun getRumble(port: Int): Int { caller.enforce(); return -1 }
        override fun getDiscs(): String { caller.enforce(); return "{}" }
        override fun setDisc(index: Int): Boolean { caller.enforce(); return false }
        override fun setCheats(codes: Array<out String?>?): Boolean { caller.enforce(); return false }
        override fun pollCheevos(): String { caller.enforce(); return "{}" }
        override fun answerCheevos(id: Int, status: Int, body: ByteArray?) = caller.enforce()
        override fun getCheevos(): String { caller.enforce(); return "{}" }
        override fun netplayStart(
            players: Int, localPlayer: Int, inputDelay: Int, window: Int,
            state: ParcelFileDescriptor?, sendState: Boolean,
        ): Boolean { caller.enforce(); state?.close(); return false }
        override fun netplayStop() = caller.enforce()
        override fun netplayPush(lines: String?) = caller.enforce()
        override fun netplayPull(): String { caller.enforce(); return "" }
        override fun streamAudioStart(): Int { caller.enforce(); return 0 }
        override fun streamAudioPull(): ByteArray { caller.enforce(); return ByteArray(0) }
        override fun streamAudioStop() = caller.enforce()
    }

    override fun onBind(intent: Intent?): IBinder = binder

    // Cherry's host cannot be stopped or started again: the game ends with the process.
    override fun onUnbind(intent: Intent?): Boolean {
        Process.killProcess(Process.myPid())
        return false
    }

    private companion object {
        /**
         * Only when the shell does not pick the driver (an older shell):
         * "auto", the recommended custom driver (downloaded on an Adreno
         * phone), or "system", the phone's own.
         */
        const val OPTION_DRIVER = "cherry.driver"
    }
}
