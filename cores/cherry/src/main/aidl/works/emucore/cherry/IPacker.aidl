// SPDX-License-Identifier: GPL-3.0-or-later
package works.emucore.cherry;

import android.os.ParcelFileDescriptor;

// The plugin's :pack process (PackerService), where Cherry's tools run in an
// embedded CPython that must never share a process with the game's host.
// Calls block until the tool ends; one tool at a time.
interface IPacker {
    // Makes the pack of a .nup: code rewritten for this phone, no shader
    // library (the shader layer builds the shaders while the game plays).
    // standIn: the stand-in path that names the .nup (CherryNup); version: the
    // NCM version to pack (0 = base). Exit code, 0 = done; logPath gets the
    // tools' output, "progress <done> <total> <stage>" lines included.
    int prepare(in ParcelFileDescriptor nup, String standIn, String titleId, long version, String packDir, String workDir, String logPath);

    // Builds the shaders the running game asked for (req/*.ctl in layerRoot)
    // into the layer library the host maps. Exit code.
    int buildLayer(in ParcelFileDescriptor nup, String standIn, String titleId, String layerRoot, long maxBytes, String logPath);

    // Stops the running tool (it returns 130).
    void interrupt();
}
