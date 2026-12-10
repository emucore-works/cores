// SPDX-License-Identifier: GPL-3.0-or-later
package dev.nxnative.android;

import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/**
 * AnyConsole's way into Cherry's {@link Nup} reader (package-private), for a `.nup` that arrives as a descriptor.
 * <p>
 * The shell opens the file and hands the plugin a descriptor, never a path. Cherry handles a file picked with the system picker the same way
 * (its PickedNup): the game gets a stand-in path in app storage, where nothing exists, and every read of that path goes through the descriptor.
 * The host and the packer get the descriptor as {@code fd:<n>/<name>} and {@code DM_NUP_FD=<n>:<stand-in path>}.
 */
public final class CherryNup {
    private CherryNup() {}

    /** One stand-in path and its descriptor per process: the plugin runs one game per process. */
    public static synchronized void use(File standIn, ParcelFileDescriptor pfd) {
        final String path = standIn.getAbsolutePath();
        Nup.opener = new Nup.Opener() {
            @Override public boolean owns(File f) { return f.getAbsolutePath().equals(path); }

            @Override public Nup.Source open(File f) throws IOException {
                ParcelFileDescriptor d = pfd.dup();
                FileInputStream in = new FileInputStream(d.getFileDescriptor());
                return new Nup.Source(in.getChannel(), d.getStatSize(), path + "|" + d.getStatSize(), () -> { in.close(); d.close(); });
            }
        };
    }

    /** The game's program ID, "%016X" (the base's main.npdm, else the newest update's). */
    public static String titleId(File standIn) throws IOException {
        return Nup.open(standIn).programId();
    }

    /** The newest update's NCM version, or 0 when the file holds only the base. */
    public static long newestVersion(File standIn) throws IOException {
        Nup n = Nup.open(standIn);
        Nup.Pkg p = n.newest();
        return p == null || p.kind != Nup.UPDATE ? 0 : p.version;
    }

    /** The selector of a version: "base" for 0, else "update/&lt;version&gt;". */
    public static String selector(long version) {
        return Nup.versionSelector(version);
    }
}
