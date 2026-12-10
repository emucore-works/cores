// SPDX-License-Identifier: GPL-3.0-or-later
package dev.nxnative.android;

/** The console's user selector (found by name from Cherry's nxlaunch.c): always the preselected user. */
public final class UserPicker {
    private UserPicker() {}

    /** names: one per line (UTF-8); offered: which may be picked; def: the preselected index. Returns the pick, -1 cancels. */
    public static int ask(byte[] names, int[] offered, int def) {
        if (def >= 0) return def;
        for (int i = 0; offered != null && i < offered.length; i++) if (offered[i] != 0) return i;
        return -1;
    }
}