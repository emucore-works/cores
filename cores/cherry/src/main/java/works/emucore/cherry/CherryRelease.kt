// SPDX-License-Identifier: GPL-3.0-or-later
package works.emucore.cherry

import android.content.Context
import java.util.zip.ZipFile

/** What the plugin carries from Cherry Native's release (cores/cherry/build-core.ps1). */
object CherryRelease {

    /** The release tag the native parts came from, e.g. "v1.1.1-330". */
    fun tag(context: Context): String = runCatching {
        context.assets.open("cherry-release.txt").bufferedReader().use { it.readLine().orEmpty() }
            .trim().removePrefix("﻿").substringBefore(' ')
    }.getOrDefault("unknown")

    /**
     * Title IDs with a host of their own in this APK (Switch 2 games), from the
     * APK's lib/ entries: the libraries stay in the APK, mapped in place, so
     * there is no folder to list.
     */
    fun switch2Hosts(context: Context): List<String> =
        ZipFile(context.applicationInfo.sourceDir).use { zip ->
            zip.entries().asSequence()
                .map { it.name }
                .mapNotNull { HOST.matchEntire(it)?.groupValues?.get(1) }
                .sorted()
                .toList()
        }

    private val HOST = Regex("lib/arm64-v8a/libnxhost_([0-9A-F]{16})\\.so")
}
