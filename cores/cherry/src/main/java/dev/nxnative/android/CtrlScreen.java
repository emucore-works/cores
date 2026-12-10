// SPDX-License-Identifier: GPL-3.0-or-later
package dev.nxnative.android;

/**
 * The controller applet's join screen (found by name from Cherry's nxlaunch.c). AnyConsole's pad is already player 1,
 * so the screen is confirmed as soon as it opens. changed() must return at once: OK is pressed from another thread.
 */
public final class CtrlScreen {
    private CtrlScreen() {}

    public static void changed(boolean open) {
        if (!open) return;
        Thread t = new Thread(() -> {
            try { Thread.sleep(200); } catch (InterruptedException e) { return; }
            Native.ctrlButton(1);
        }, "cherry-ctrl");
        t.setDaemon(true);
        t.start();
    }
}