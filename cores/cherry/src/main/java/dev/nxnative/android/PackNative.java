// SPDX-License-Identifier: GPL-3.0-or-later
// From Cherry Native (github.com/skoghostz/cherry-native), android/app/src/ondevice/java/dev/nxnative/android/PackEngine.java (class PackNative),
// trimmed: no fake engine, the Switch 1 tree is chosen by the caller. The native methods must match libnxpack.so's JNI names.
package dev.nxnative.android;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * libnxpack.so with libpython3.14.so: Cherry's tools in an embedded CPython. Only in the plugin's :pack process, never with libnxhost.
 * <ul>
 * <li>{@link #run} runs one tool to its end on the calling thread and returns its exit code. {@code tool} is a path in Cherry's repository
 *     ({@code scripts/pack_android.py}, {@code dm/gfx/tools/shader_layer.py}); it runs by {@code runpy.run_path} with {@code sys.argv = [tool] + argv},
 *     stdout and stderr appended to {@code logPath}. Python reads only the environment passed with each run. One call at a time per process.</li>
 * <li>The first run unpacks {@code assets/pack/python.zip} and {@code tools.zip} to {@code filesDir/pack/<version>/} and starts Python, once per process.</li>
 * </ul>
 */
public final class PackNative {
    private static final String TAG = "cherry-pack";
    /** Exit code of a tool stopped by {@link #interrupt} (128 + SIGINT). */
    public static final int INTERRUPTED = 130;
    private static File root;
    private static volatile boolean loaded;

    private PackNative() {}

    static native int init0(String pythonHome);

    static native int run0(String tool, String[] args, String[] env, String logPath);

    static native int interrupt0();

    /** Runs a tool of Cherry's Switch 2 tree (repo/), or of the Switch 1 tree (repo/s1/). */
    public static synchronized int run(Context c, boolean switch1, String tool, String[] argv, Map<String, String> env, String logPath) {
        File r;
        try {
            r = start(c);
        } catch (IOException | RuntimeException | UnsatisfiedLinkError e) {
            Log.e(TAG, "the packer did not start", e);
            log(logPath, "[RED] the packer did not start: " + e + "\n");
            return 1;
        }
        String[] e = env.entrySet().stream().map(x -> x.getKey() + "=" + x.getValue()).toArray(String[]::new);
        // every tool runs through scripts/pack_run.py, which runs it from the tree of its console
        File repo = new File(r, "repo"), tree = switch1 ? new File(repo, "s1") : repo;
        String[] a = new String[argv.length + 1];
        a[0] = new File(tree, tool).getPath();
        System.arraycopy(argv, 0, a, 1, argv.length);
        return run0(new File(repo, "scripts/pack_run.py").getPath(), a, e, logPath);
    }

    /** Asks the running tool to stop (a KeyboardInterrupt at its next bytecode); nothing when none runs. */
    public static void interrupt() {
        if (!loaded) return;
        Thread t = new Thread(() -> Log.i(TAG, "interrupt: " + (interrupt0() > 0 ? "sent" : "no tool running")), "cherry-pack-interrupt");
        t.setDaemon(true);
        t.start();
    }

    private static synchronized File start(Context c) throws IOException {
        if (root != null) return root;
        Context app = c.getApplicationContext();
        String version;
        try (BufferedReader b = new BufferedReader(new InputStreamReader(app.getAssets().open("pack/version.txt"), StandardCharsets.UTF_8))) {
            version = b.readLine().trim();
        }
        if (!version.matches("[0-9a-f]{16}")) throw new IOException("assets/pack/version.txt: " + version);
        File base = new File(app.getFilesDir(), "pack"), dir = new File(base, version);
        if (!dir.isDirectory()) {
            long t0 = System.nanoTime();
            File tmp = new File(base, version + ".tmp");
            deleteTree(tmp);
            unzip(app, "pack/python.zip", new File(tmp, "python"));
            unzip(app, "pack/tools.zip", new File(tmp, "repo"));
            File[] bins = new File(tmp, "python/bin").listFiles();
            if (bins != null) for (File f : bins) { f.setReadable(true, false); f.setExecutable(true, false); }
            if (!tmp.renameTo(dir)) throw new IOException("cannot rename " + tmp + " to " + dir);
            Log.i(TAG, "unpacked the packer " + version + " in " + (System.nanoTime() - t0) / 1_000_000 + " ms");
        }
        File[] old = base.listFiles();
        if (old != null) for (File f : old) if (!f.getName().equals(version)) deleteTree(f);
        if (!loaded) {
            System.loadLibrary("nxpack");
            loaded = true;
        }
        int rc = init0(new File(dir, "python").getPath());
        if (rc != 0) throw new IOException("Python did not start (home " + new File(dir, "python") + ", dm_pack_init " + rc + ")");
        root = dir;
        return root;
    }

    private static void unzip(Context app, String asset, File to) throws IOException {
        String top = to.getCanonicalPath() + File.separator;
        byte[] buf = new byte[1 << 16];
        try (InputStream in = app.getAssets().open(asset); ZipInputStream z = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                File f = new File(to, e.getName());
                if (!f.getCanonicalPath().startsWith(top)) throw new IOException(asset + ": entry outside its folder: " + e.getName());
                if (e.isDirectory()) { f.mkdirs(); continue; }
                f.getParentFile().mkdirs();
                try (OutputStream out = new FileOutputStream(f)) {
                    int n;
                    while ((n = z.read(buf)) > 0) out.write(buf, 0, n);
                }
            }
        }
    }

    static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        File[] kids = java.nio.file.Files.isSymbolicLink(f.toPath()) ? null : f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        f.delete();
    }

    private static void log(String path, String text) {
        try {
            Files.write(new File(path).toPath(), text.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            Log.w(TAG, "log " + path + ": " + e);
        }
    }
}
