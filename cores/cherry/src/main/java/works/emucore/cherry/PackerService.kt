// SPDX-License-Identifier: GPL-3.0-or-later
package works.emucore.cherry

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.Process
import android.util.Log
import dev.nxnative.android.CherryNup
import dev.nxnative.android.PackNative
import java.io.File

/**
 * Cherry's packer in the plugin's own `:pack` process (not exported: only
 * [CherryCoreService] binds it). Python starts once per process and must never
 * be loaded beside the game's host, hence the separate process.
 *
 * The environment and arguments follow Cherry's PackService (Prepare, code-only
 * job) and LayerService (shaders while playing).
 */
class PackerService : Service() {

    private val binder = object : IPacker.Stub() {
        override fun prepare(
            nup: ParcelFileDescriptor, standIn: String, titleId: String, version: Long,
            packDir: String, workDir: String, logPath: String,
        ): Int = nup.use {
            CherryNup.use(File(standIn), it)
            val switch1 = titleId.startsWith("01")
            File(packDir).mkdirs()
            File(workDir).mkdirs()
            val workers = Runtime.getRuntime().availableProcessors().coerceIn(1, 8)
            val env = baseEnv(titleId, switch1, it, standIn) + mapOf(
                "PN_PIPELINE" to if (switch1) "switch1" else "switch2",
                "DM_REWRITE_J" to "1",
                "NX_PACK_JOBS" to workers.toString(),
                "J" to workers.toString(),
                "PN_REWRITE_J" to "1",
                "DM_SPLIT_WORKER" to "",
                "LD_LIBRARY_PATH" to "",
                "DMSH_VK_ZSTD_LEVEL" to "6",
                "NX_PACK_WORK" to workDir,
                "NX_PACK_VERSION" to version.toString(),
            ) + if (switch1) mapOf("DM_NXIMPORT_LIB" to "libnximport_s1.so") else emptyMap()
            val v = version.toString()
            // 1. The game's code rewritten for this phone.
            val rewrite = run(
                switch1, "scripts/pack_android.py",
                arrayOf(standIn, "--version", v, "--out", packDir, "--code-only", "-j", "1", "--in-process"),
                env, logPath,
            )
            if (rewrite != 0) return@use rewrite
            // 2. The pack itself, without a shader library: the layer builds the
            // shaders while the game plays (Cherry's "Prepare without shaders").
            run(
                switch1, "scripts/pack_android.py",
                arrayOf(
                    standIn, "--version", v, "--out", packDir, "--shader-cache", File(workDir, "lib").path,
                    "--keep-code", "-j", "1", "--in-process", "--made-by", "emucore-works", "--optional-shaders",
                ),
                env, logPath,
            )
        }

        override fun buildLayer(
            nup: ParcelFileDescriptor, standIn: String, titleId: String, layerRoot: String, maxBytes: Long, logPath: String,
        ): Int = nup.use {
            CherryNup.use(File(standIn), it)
            val switch1 = titleId.startsWith("01")
            // The game is running: one translator call at a time.
            val env = baseEnv(titleId, switch1, it, standIn) + mapOf(
                "J" to "1",
                "DMSH_VK_XLATE_J" to "1",
                "DMSH_VK_PROCS" to "1",
            )
            run(
                switch1, "dm/gfx/tools/shader_layer.py",
                arrayOf("--game", titleId, "--root", layerRoot, "--build", "--max-bytes", maxBytes.toString()),
                env, logPath,
            )
        }

        override fun interrupt() = PackNative.interrupt()
    }

    private fun baseEnv(titleId: String, switch1: Boolean, nup: ParcelFileDescriptor, standIn: String) = mapOf(
        "DM_GAME" to titleId,
        "XLATE" to if (switch1) "libdmsh_xlate_s1.so" else "libdmsh_xlate.so",
        "SPIRV_VAL" to "libSPIRV-Tools-shared.so",
        "TMPDIR" to cacheDir.path,
        "DM_PACKER_COMMIT" to CherryRelease.tag(this),
        // The tools read the .nup through this descriptor (Cherry's "A .nup used
        // where it is"); it stays open for the call.
        "DM_NUP_FD" to "${nup.fd}:$standIn",
    )

    private fun run(switch1: Boolean, tool: String, argv: Array<String>, env: Map<String, String>, logPath: String): Int {
        File(logPath).parentFile?.mkdirs()
        val t0 = System.currentTimeMillis()
        val rc = PackNative.run(this, switch1, tool, argv, env, logPath)
        Log.i(TAG, "$tool: exit $rc in ${(System.currentTimeMillis() - t0) / 1000} s (log $logPath)")
        return rc
    }

    override fun onBind(intent: Intent?): IBinder = binder

    // Python cannot be restarted: a process the game no longer needs goes.
    override fun onUnbind(intent: Intent?): Boolean {
        Process.killProcess(Process.myPid())
        return false
    }

    private companion object {
        const val TAG = "cherry-pack"
    }
}
