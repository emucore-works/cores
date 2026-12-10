// SPDX-License-Identifier: GPL-3.0-or-later
package works.emucore.cherry

import android.content.Context
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import com.anyconsole.core.GpuDriverCheck
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Custom Vulkan drivers for Cherry's host, in the AdrenoTools layout (a zip
 * with the driver's .so and a meta.json whose "libraryName" names it), unpacked
 * into the plugin's own files, gpu_drivers/<name>/: a library can only be
 * loaded from there. The host gets the folder as DM_VK_DRIVER and loads it
 * through libadrenotools (vka_driver.c).
 *
 * Two sources: the driver the user picked in AnyConsole, which the shell
 * hands over through ICore.setGpuDriver ([fromShell], folder "app-<id>"), and,
 * when the shell says nothing (an older shell), the build Cherry recommends,
 * 891.14 of StevenMXZ/Adreno-Tools-Drivers, downloaded here and pinned by
 * SHA-256 ([ensure]).
 *
 * Why: Cherry wants VK_EXT_map_memory_placed, which stock Adreno drivers lack
 * (an Adreno 740 on Android 16 has Vulkan 1.3 without it). Without it the
 * host falls back to aliasing memory through a file descriptor, which also
 * works (the self-test passes on the stock driver).
 */
object GpuDrivers {
    const val RECOMMENDED = "v891.14"
    private const val URL = "https://github.com/StevenMXZ/Adreno-Tools-Drivers/releases/download/v891.14/v891.14.zip"
    private const val SHA256 = "d4e885027a69219994d8ad577d890ab90c3855889b2aa81ecbc1e785a7b89398"
    private const val META = "meta.json"
    private const val CHECK = ".anyconsole-check"
    private const val TAG = "cherry-driver"

    fun root(context: Context) = File(context.filesDir, "gpu_drivers")

    /** The recommended driver's folder, if it is installed. */
    fun installed(context: Context): File? =
        File(root(context), RECOMMENDED).takeIf { library(it) != null }

    /**
     * The driver package the shell sent, unpacked into gpu_drivers/app-<id>.
     * The same [id] is the same file, so an unpacked copy is reused and [zip]
     * is not read again. Closes [zip].
     */
    fun fromShell(context: Context, id: String, zip: ParcelFileDescriptor): File {
        val name = "app-" + id.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
        val dir = File(root(context), name)
        if (library(dir) != null) {
            zip.close()
            return dir
        }
        return ParcelFileDescriptor.AutoCloseInputStream(zip).use { unpack(context, it, name) }
    }

    private fun library(dir: File): File? = runCatching {
        val name = JSONObject(File(dir, META).readText()).optString("libraryName")
        File(dir, name).takeIf { name.isNotEmpty() && it.isFile }
    }.getOrNull()

    /** Adreno GPUs: the drivers above are Adreno builds. */
    val adreno: Boolean get() = Build.SOC_MANUFACTURER.equals("QTI", ignoreCase = true)

    /**
     * The driver folder for the host: an installed one, else the recommended
     * one downloaded now on an Adreno phone; null = the phone's own driver.
     */
    fun ensure(context: Context): File? {
        installed(context)?.let { return usable(it) }
        if (!adreno) return null
        return usable(install(context))
    }

    /**
     * [dir] if its driver can load on this phone, else null (the phone's own
     * driver). A driver built for a newer vendor needs libraries this one lacks
     * (891.14 on an Android 13 vendor: allocator-V2-ndk, libmapperutils), and
     * AdrenoTools would fall back to the stock driver anyway. The answer is kept
     * in the folder until the next system update.
     */
    fun usable(dir: File): File? {
        val lib = library(dir)?.name ?: return null
        val stamp = File(dir, CHECK)
        val build = Build.FINGERPRINT
        val known = runCatching { stamp.readLines() }.getOrNull()
        val missing = if (known != null && known.firstOrNull() == build) known.drop(1) else {
            GpuDriverCheck.missing(dir, lib).also { stamp.writeText((listOf(build) + it).joinToString("\n")) }
        }
        if (missing.isEmpty()) return dir
        Log.w(TAG, "${dir.name} does not load on this phone, missing ${missing.joinToString()}: using the phone's own driver")
        return null
    }

    private fun install(context: Context): File {
        val zip = File(context.cacheDir, "$RECOMMENDED.zip")
        Log.i(TAG, "downloading $URL")
        val conn = URL(URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        try {
            check(conn.responseCode == 200) { "GPU driver download failed: HTTP ${conn.responseCode}" }
            conn.inputStream.use { input -> zip.outputStream().use { input.copyTo(it) } }
        } finally {
            conn.disconnect()
        }
        val sha = MessageDigest.getInstance("SHA-256").digest(zip.readBytes()).joinToString("") { "%02x".format(it) }
        check(sha == SHA256) { zip.delete(); "GPU driver download is damaged (SHA-256 $sha)" }
        return try {
            zip.inputStream().use { unpack(context, it, RECOMMENDED) }
        } finally {
            zip.delete()
        }
    }

    /** Unpacks a driver zip into gpu_drivers/[name], replacing what was there. */
    private fun unpack(context: Context, input: InputStream, name: String): File {
        val root = root(context).apply { mkdirs() }
        val tmp = File(root, ".installing").apply { deleteRecursively(); mkdirs() }
        val top = tmp.canonicalPath + File.separator
        ZipInputStream(input).use { z ->
            generateSequence { z.nextEntry }.forEach { e ->
                val f = File(tmp, e.name)
                check(f.canonicalPath.startsWith(top)) { "GPU driver zip: entry outside its folder: ${e.name}" }
                if (e.isDirectory) f.mkdirs() else {
                    f.parentFile?.mkdirs()
                    f.outputStream().use { z.copyTo(it) }
                }
            }
        }
        // meta.json at the zip's root, or one folder down.
        val home = if (File(tmp, META).isFile) tmp else tmp.listFiles().orEmpty().firstOrNull { File(it, META).isFile }
        checkNotNull(home) { tmp.deleteRecursively(); "GPU driver zip has no $META" }
        val dir = File(root, name).apply { deleteRecursively() }
        check(home.renameTo(dir)) { "cannot install the GPU driver in $dir" }
        tmp.deleteRecursively()
        checkNotNull(library(dir)) { dir.deleteRecursively(); "GPU driver $name: the library its $META names is missing" }
        Log.i(TAG, "installed $name in $dir")
        return dir
    }
}
