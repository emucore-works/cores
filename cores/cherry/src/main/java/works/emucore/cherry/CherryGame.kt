// SPDX-License-Identifier: GPL-3.0-or-later
package works.emucore.cherry

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface
import android.widget.Toast
import com.anyconsole.core.ICore
import com.anyconsole.core.InputChannel
import dev.nxnative.android.CherryNup
import dev.nxnative.android.Native
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * One Switch game in this process, the way Cherry's GameActivity starts it:
 * the `.nup` read through its descriptor, the pack made by the packer the
 * first time (code rewritten for this phone), then the host started on it,
 * drawing into the shell's Surface. Cherry's host cannot start twice in a
 * process, so the plugin's process ends with the game.
 */
class CherryGame(private val context: Context) {

    @Volatile private var started = false
    @Volatile private var surfaceGone = false
    private lateinit var nup: ParcelFileDescriptor
    private lateinit var fileName: String
    private lateinit var standIn: File
    private lateinit var titleId: String
    private lateinit var layerRoot: File
    private var packer: IPacker? = null
    private var input: InputThread? = null

    /**
     * Opens, prepares when needed and starts the game. Blocks (minutes on the
     * first start). [driver] gives the GPU driver folder, null for the phone's
     * own; it is asked only once the game is ready to start.
     */
    fun start(rom: ParcelFileDescriptor, romName: String?, driver: () -> File?) {
        check(!started) { "Cherry's host runs one game per process" }
        nup = rom
        fileName = nupName(romName)
        standIn = File(context.filesDir, "picked/${key(fileName, rom.statSize)}/$fileName")
        CherryNup.use(standIn, rom)
        titleId = CherryNup.titleId(standIn)
        val version = CherryNup.newestVersion(standIn)
        val switch1 = titleId.startsWith("01")
        Log.i(TAG, "$fileName: title $titleId, version $version, Cherry ${CherryRelease.tag(context)}")
        if (!switch1 && titleId !in CherryRelease.switch2Hosts(context)) {
            throw IllegalStateException(
                "Cherry Native ${CherryRelease.tag(context)} does not run this game ($titleId). " +
                    "Each Switch 2 game needs a host of its own, and this one has none yet.",
            )
        }
        Native.load(titleId)

        val packDir = File(context.filesDir, "packs/$titleId")
        var pack = readPack(packDir)
        if (pack["version"] != version.toString() || pack["made_by"] != "emucore-works") {
            toast("Preparing $fileName for this phone. The first start takes a few minutes.")
            prepare(packDir, version)
            pack = readPack(packDir)
            check(pack["version"] == version.toString()) { "The prepared pack has no version $version (pack.tsv: ${pack["version"]})" }
        }

        val env = env(pack, packDir, version, driver())
        val logs = File(context.filesDir, "logs").apply { mkdirs() }
        val log = File(logs, "$titleId-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())}.log")
        val cwd = context.getExternalFilesDir(null) ?: context.filesDir
        // The host takes touches only from its own on-screen pad, which AnyConsole draws instead.
        Native.touchControlsEnable(false)
        val rc = Native.start(arrayOf("nxhost", packDir.path), env.toTypedArray(), log.path, cwd.path)
        check(rc == 0) { "Cherry's host did not start ($rc). Log: $log" }
        started = true
        Native.deviceAdded(PAD_DEVICE, "Gamepad", false)
        startLayerWatch()
    }

    private fun env(pack: Map<String, String>, packDir: File, version: Long, driver: File?): List<String> {
        val files = context.filesDir
        // The RomFS of the packed version, read through the descriptor: fd:<n>/<name>:<selector>/romfs.
        val selector = pack["romfs"]?.substringAfterLast(".nup:", "")?.removeSuffix("/romfs")
            ?.takeIf { it.isNotEmpty() } ?: CherryNup.selector(version)
        val save = File(files, "saves/$titleId").apply { mkdirs() }
        val temp = File(files, "temp/$titleId").apply { mkdirs() }
        val root = File(files, "root").apply { mkdirs() }
        val aoc = File(files, "aoc/$titleId").apply { mkdirs() }
        layerRoot = File(packDir, "shaders/layer").apply { mkdirs() }
        val env = mutableListOf(
            "NX_BUILD_TAG=Cherry Native core · Cherry ${CherryRelease.tag(context)}",
            "DM_ROMFS=fd:${nup.fd}/$fileName:$selector/romfs",
            "DM_SAVE=$save",
            "DM_TEMP=$temp",
            "DM_ROOT=$root",
            "DM_AOC_DIR=$aoc",
            "HOME=${context.getExternalFilesDir(null) ?: files}",
            "TMPDIR=${context.cacheDir}",
            "DM_VK_LAYER_DIR=$layerRoot",
        )
        fonts()?.let { env += "DM_FONT_DIR=$it" }
        driver?.let { env += "DM_VK_DRIVER=$it" }
        if (titleId.startsWith("01")) env += switch1Profile()
        return env
    }

    /** The shared-font stand-ins the host serves the game (Cherry's GameFonts). */
    private fun fonts(): File? = runCatching {
        val dir = File(context.filesDir, "fonts").apply { mkdirs() }
        for ((asset, name) in listOf("fonts/NotoSans-Regular-subset.ttf" to "standard.ttf", "fonts/nintendo_ext.ttf" to "nintendo_ext.ttf")) {
            runCatching { context.assets.open(asset).use { i -> File(dir, name).outputStream().use { i.copyTo(it) } } }
        }
        dir.takeIf { File(it, "standard.ttf").isFile }
    }.getOrNull()

    /**
     * Switch 1 runs on Cherry's generic host, which takes the title's profile
     * (assets/profiles). Untested: Cherry's own code for this is not public.
     */
    private fun switch1Profile(): List<String> {
        val dir = File(context.filesDir, "profiles").apply { mkdirs() }
        val out = mutableListOf<String>()
        for ((suffix, key) in listOf(".profile.bin" to "DM_PROFILE_PATH", ".seed" to "DM_PROFILE_SEED")) {
            val name = "$titleId$suffix"
            val copied = runCatching {
                context.assets.open("profiles/$name").use { i -> File(dir, name).outputStream().use { i.copyTo(it) } }
                File(dir, name)
            }.getOrNull()
            if (copied != null) out += "$key=$copied"
        }
        return out
    }

    // ---- Packer (:pack process) ----

    private fun packer(): IPacker {
        packer?.let { return it }
        val latch = CountDownLatch(1)
        var bound: IPacker? = null
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                bound = IPacker.Stub.asInterface(service)
                latch.countDown()
            }
            override fun onServiceDisconnected(name: ComponentName?) { packer = null }
        }
        check(context.bindService(Intent(context, PackerService::class.java), conn, Context.BIND_AUTO_CREATE)) { "cannot start the packer" }
        check(latch.await(30, TimeUnit.SECONDS)) { "the packer did not start" }
        return bound!!.also { packer = it }
    }

    private fun prepare(packDir: File, version: Long) {
        val log = File(context.filesDir, "logs/prepare-$titleId.log").apply { parentFile?.mkdirs(); delete() }
        val t0 = System.currentTimeMillis()
        val rc = packer().prepare(nup, standIn.path, titleId, version, packDir.path, File(context.filesDir, "work/$titleId").path, log.path)
        Log.i(TAG, "prepare: exit $rc in ${(System.currentTimeMillis() - t0) / 1000} s")
        check(rc == 0) { "Preparing the game failed: ${failure(log)}" }
    }

    /** The reason in a tool's log: its last [RED] line, else its last line. */
    private fun failure(log: File): String {
        val lines = runCatching { log.readLines() }.getOrDefault(emptyList()).filter { it.isNotBlank() }
        return (lines.lastOrNull { "[RED]" in it } ?: lines.lastOrNull() ?: "no log").replace("[RED]", "").trim()
    }

    /**
     * Shaders while playing (Cherry's LayerWatch): the host writes a request
     * per missing shader in <layer>/req; the packer builds them into the layer
     * library the host maps.
     */
    private fun startLayerWatch() {
        Thread({
            var asked = 0
            while (true) {
                Thread.sleep(3_000)
                val requests = File(layerRoot, "req").list { _, n -> n.endsWith(".ctl") && n.length == 20 }?.size ?: 0
                if (requests <= asked) continue
                asked = requests
                val log = File(context.filesDir, "logs/layer-$titleId.log")
                val rc = runCatching { packer().buildLayer(nup, standIn.path, titleId, layerRoot.path, LAYER_MAX_BYTES, log.path) }
                    .onFailure { Log.w(TAG, "layer build", it) }.getOrNull()
                Log.i(TAG, "layer build for $requests requests: exit $rc")
            }
        }, "cherry-layer").apply { isDaemon = true }.start()
    }

    // ---- Shell calls ----

    fun setSurface(surface: Surface?) {
        Native.setSurface(surface)
        if (!started) return
        if (surface == null && !surfaceGone) {
            surfaceGone = true
            Native.lifecycle(0)
            Native.lifecycle(1)
        } else if (surface != null && surfaceGone) {
            surfaceGone = false
            Native.lifecycle(2)
            Native.lifecycle(3)
        }
    }

    fun setInput(channel: InputChannel) {
        input?.interrupt()
        input = InputThread(channel).apply { start() }
    }

    fun setAudio(on: Boolean) {
        if (started) Native.audioInterrupt(!on)
    }

    private var runs = 0.0
    private var frames = 0.0
    private var lastStats = 0L

    /** Frames since the start, integrated from the host's rates. */
    @Synchronized fun stats(): String {
        if (!started) return "{}"
        val out = FloatArray(6)
        val now = System.nanoTime()
        if (lastStats != 0L && Native.fps(out)) {
            val dt = (now - lastStats) / 1e9
            runs += out[0] * dt
            frames += out[1] * dt
        }
        lastStats = now
        return "{\"runs\":${runs.toLong()},\"frames\":${frames.toLong()}}"
    }

    // ---- Input: the shell's shared-memory pad as gamepads the host knows ----

    private inner class InputThread(private val channel: InputChannel) : Thread("cherry-input") {
        init { isDaemon = true }

        private val buttons = IntArray(InputChannel.PORTS)
        private val axes = Array(InputChannel.PORTS) { FloatArray(AXES.size) }
        private val connected = BooleanArray(InputChannel.PORTS).also { it[0] = true }

        override fun run() {
            try {
                while (!isInterrupted) {
                    for (port in 0 until InputChannel.PORTS) {
                        if (channel.poll(port)) update(port)
                    }
                    sleep(4)
                }
            } catch (e: InterruptedException) {
                // replaced or the game ended
            } finally {
                channel.close()
            }
        }

        private fun update(port: Int) {
            val device = PAD_DEVICE + port
            val now = channel.buttons
            val values = FloatArray(AXES.size) { channel.axis(it) }
            if (!connected[port]) {
                if (now == 0 && values.all { it == 0f }) return
                connected[port] = true
                Native.deviceAdded(device, "Gamepad ${port + 1}", false)
            }
            val changed = now xor buttons[port]
            if (changed != 0) {
                for ((bit, key) in KEYS) if (changed and bit != 0) Native.key(device, key, now and bit != 0)
                buttons[port] = now
            }
            if (!values.contentEquals(axes[port])) {
                Native.axes(device, AXES, values)
                axes[port] = values
            }
        }
    }

    // ---- Helpers ----

    private fun toast(text: String) = Handler(Looper.getMainLooper()).post {
        Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    }

    private fun readPack(dir: File): Map<String, String> = runCatching {
        File(dir, "pack.tsv").readLines().mapNotNull { l ->
            val tab = l.indexOf('\t')
            if (tab <= 0) null else l.substring(0, tab) to l.substring(tab + 1)
        }.toMap()
    }.getOrDefault(emptyMap())

    private companion object {
        const val TAG = "cherry"
        /** Device IDs no real input device has (Android's are small numbers). */
        const val PAD_DEVICE = 0x41430000
        const val LAYER_MAX_BYTES = 2L shl 30

        /**
         * AnyConsole's buttons by position (A = bottom face), as Android keycodes;
         * the host maps them by position too (an unlabelled pad).
         */
        val KEYS = listOf(
            ICore.BUTTON_A to KeyEvent.KEYCODE_BUTTON_A,
            ICore.BUTTON_B to KeyEvent.KEYCODE_BUTTON_B,
            ICore.BUTTON_X to KeyEvent.KEYCODE_BUTTON_X,
            ICore.BUTTON_Y to KeyEvent.KEYCODE_BUTTON_Y,
            ICore.BUTTON_L1 to KeyEvent.KEYCODE_BUTTON_L1,
            ICore.BUTTON_R1 to KeyEvent.KEYCODE_BUTTON_R1,
            ICore.BUTTON_L2 to KeyEvent.KEYCODE_BUTTON_L2,
            ICore.BUTTON_R2 to KeyEvent.KEYCODE_BUTTON_R2,
            ICore.BUTTON_L3 to KeyEvent.KEYCODE_BUTTON_THUMBL,
            ICore.BUTTON_R3 to KeyEvent.KEYCODE_BUTTON_THUMBR,
            ICore.BUTTON_START to KeyEvent.KEYCODE_BUTTON_START,
            ICore.BUTTON_SELECT to KeyEvent.KEYCODE_BUTTON_SELECT,
            ICore.BUTTON_UP to KeyEvent.KEYCODE_DPAD_UP,
            ICore.BUTTON_DOWN to KeyEvent.KEYCODE_DPAD_DOWN,
            ICore.BUTTON_LEFT to KeyEvent.KEYCODE_DPAD_LEFT,
            ICore.BUTTON_RIGHT to KeyEvent.KEYCODE_DPAD_RIGHT,
        )

        /** InputChannel's axes in order (LX, LY, RX, RY, L2, R2) as MotionEvent axes. */
        val AXES = intArrayOf(
            MotionEvent.AXIS_X, MotionEvent.AXIS_Y, MotionEvent.AXIS_Z, MotionEvent.AXIS_RZ,
            MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_RTRIGGER,
        )

        /** The name the host and the tools see: lower-case ".nup" (they split at ".nup:"). */
        fun nupName(name: String?): String {
            val base = (name ?: "game.nup").substringAfterLast('/').replace(Regex("[^A-Za-z0-9._ ()\\[\\]-]"), "_")
            return if (base.lowercase(Locale.ROOT).endsWith(".nup")) base.dropLast(4) + ".nup" else "$base.nup"
        }

        fun key(name: String, size: Long): String =
            MessageDigest.getInstance("SHA-256").digest("$name|$size".toByteArray())
                .take(8).joinToString("") { "%02x".format(it) }
    }
}
