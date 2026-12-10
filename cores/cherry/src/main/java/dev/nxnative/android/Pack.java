// SPDX-License-Identifier: GPL-3.0-or-later
// From Cherry Native's Pack.java: only what Nup.java calls (the program ID in a main.npdm).
package dev.nxnative.android;

import java.io.IOException;
import java.util.Locale;

final class Pack {
    private Pack() {}

    /** The program ID in a main.npdm's ACI0 section, "%016X"; name says which file in an error */
    static String programId(byte[] npdm, String name) throws IOException {
        if (npdm.length < 0x80 || npdm[0] != 'M' || npdm[1] != 'E' || npdm[2] != 'T' || npdm[3] != 'A') throw new IOException(name + ": not an NPDM");
        long off = le32(npdm, 0x70);
        if (off + 0x18 > npdm.length) throw new IOException(name + ": no ACI0 section");
        byte[] aci = java.util.Arrays.copyOfRange(npdm, (int) off, (int) off + 0x18);
        if (aci[0] != 'A' || aci[1] != 'C' || aci[2] != 'I' || aci[3] != '0') throw new IOException(name + ": no ACI0 section");
        long id = le32(aci, 0x10) | (le32(aci, 0x14) << 32);
        return String.format(Locale.ROOT, "%016X", id);
    }

    private static long le32(byte[] b, int o) {
        return (b[o] & 0xffL) | (b[o + 1] & 0xffL) << 8 | (b[o + 2] & 0xffL) << 16 | (b[o + 3] & 0xffL) << 24;
    }
}