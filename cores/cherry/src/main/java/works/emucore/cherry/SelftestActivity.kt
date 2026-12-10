// SPDX-License-Identifier: GPL-3.0-or-later
package works.emucore.cherry

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Process
import android.util.Log
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.FrameLayout
import android.widget.TextView
import dev.nxnative.android.Native
import java.io.File

/**
 * Can this phone run Cherry's hosts? No game needed: Cherry's readiness check
 * (Vulkan facts) and its graphics selftest (a texture cleared in placed guest
 * memory, read back and presented for ~10 s), in a process of its own.
 *
 *   adb shell am start -n works.emucore.cherry/.SelftestActivity [--es driver system]
 *
 * Results in logcat (tag cherry-selftest) and on screen.
 */
class SelftestActivity : Activity(), SurfaceHolder.Callback {

    private lateinit var text: TextView
    private var env = emptyArray<String>()
    @Volatile private var ready = false
    @Volatile private var ran = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val surface = SurfaceView(this).apply { holder.addCallback(this@SelftestActivity) }
        text = TextView(this).apply {
            setTextColor(Color.WHITE)
            setBackgroundColor(0x99000000.toInt())
            textSize = 13f
            gravity = Gravity.TOP
            setPadding(24, 24, 24, 24)
        }
        setContentView(FrameLayout(this).apply { addView(surface); addView(text) })
        val system = intent.getStringExtra("driver") == "system"
        Thread({ setup(system) }, "cherry-selftest").start()
    }

    private fun setup(system: Boolean) {
        try {
            val host = CherryRelease.switch2Hosts(this).firstOrNull() ?: "0100000000000000"
            Native.load(host)
            val log = File(filesDir, "logs/selftest.log").apply { parentFile?.mkdirs() }
            say("Cherry ${CherryRelease.tag(this)}, host $host")
            check(Native.openLog(log.path) == 0) { "cannot open $log" }
            val driver = if (system) null else GpuDrivers.ensure(this)
            say("driver: ${driver ?: "system"}")
            env = driver?.let { arrayOf("DM_VK_DRIVER=$it") } ?: emptyArray()
            val facts = Native.readiness(env)
            if (facts == null) say("readiness: not in this host") else {
                val wanted = listOf("vk.instance", "vk.api", "ext.VK_KHR_map_memory2", "ext.VK_EXT_map_memory_placed", "feature.memoryMapPlaced", "error", "unchecked")
                facts.lines().filter { l -> wanted.any { l.startsWith("$it=") } || l.startsWith("gpu.") || l.startsWith("driver.") }.forEach(::say)
                Log.i(TAG, "readiness:\n$facts")
            }
            say("selftest in host: ${Native.hasSelftest()}")
            Native.selftestEnv(env)
            ready = true
            runSelftest()
        } catch (e: Throwable) {
            say("FAILED: $e")
            Log.e(TAG, "selftest", e)
        }
    }

    private var holder: SurfaceHolder? = null

    @Synchronized private fun runSelftest() {
        val h = holder ?: return
        if (!ready || ran) return
        ran = true
        Thread({
            say("graphics selftest (10 s)...")
            val rc = Native.selftest(h.surface, 600)
            say(if (rc == 0) "PASS" else "FAIL ($rc)")
            Thread.sleep(3_000)
            finish()
            Process.killProcess(Process.myPid())
        }, "cherry-selftest-run").start()
    }

    override fun surfaceCreated(h: SurfaceHolder) {
        holder = h
        runSelftest()
    }

    override fun surfaceChanged(h: SurfaceHolder, format: Int, width: Int, height: Int) {
        if (ran) Native.setSurface(h.surface)
    }

    override fun surfaceDestroyed(h: SurfaceHolder) {
        holder = null
        if (ran) Native.setSurface(null)
    }

    private fun say(line: String) {
        Log.i(TAG, line)
        runOnUiThread { text.append(line + "\n") }
    }

    private companion object {
        const val TAG = "cherry-selftest"
    }
}
