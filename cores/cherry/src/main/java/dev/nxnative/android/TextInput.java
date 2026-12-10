// SPDX-License-Identifier: GPL-3.0-or-later
package dev.nxnative.android;

import java.nio.charset.StandardCharsets;

/**
 * The game's software keyboard (Cherry's nxlaunch.c finds this class and its static ask by name). AnyConsole has no
 * keyboard over a running game yet, so it answers at once: the text the game offered, or "Player" when that is too short.
 */
public final class TextInput {
    private TextInput() {}

    /** UTF-8 in and out; null cancels. Called on a thread of the shim while the game waits. */
    public static byte[] ask(byte[] title, byte[] sub, byte[] guide, byte[] initial, int maxChars, int minChars) {
        String text = initial == null ? "" : new String(initial, StandardCharsets.UTF_8);
        if (text.length() < Math.max(1, minChars)) text = "Player";
        if (maxChars > 0 && text.length() > maxChars) text = text.substring(0, maxChars);
        return text.getBytes(StandardCharsets.UTF_8);
    }
}