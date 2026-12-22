// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File

/** Checks run inside a disposable isolated worker before it parses anything. */
internal object IsolatedBoundary {
    fun check(input: ParcelFileDescriptor, sizes: LongRange, privateDir: String?, packageName: String) {
        // Verify the received descriptor is read-only and a bounded regular snapshot.
        val flags = Os.fcntlInt(input.fileDescriptor, OsConstants.F_GETFL, 0)
        val stat = Os.fstat(input.fileDescriptor)
        require(flags and OsConstants.O_ACCMODE == OsConstants.O_RDONLY)
        require(OsConstants.S_ISREG(stat.st_mode) && stat.st_size in sizes)
        // Do not read any private file. A read-open of the app-private directory
        // must be denied by the isolated worker's OS permissions.
        val directory = requireNotNull(privateDir)
        require(File(directory).name == packageName &&
            (directory == "/data/data/$packageName" ||
             Regex("/data/user/[0-9]+/" + Regex.escape(packageName)).matches(directory)))
        val denied = try {
            val fd = Os.open(directory, OsConstants.O_RDONLY, 0)
            Os.close(fd)
            false
        } catch (e: ErrnoException) {
            // Android may hide the app directory entirely in the isolated mount namespace.
            e.errno == OsConstants.EACCES || e.errno == OsConstants.EPERM || e.errno == OsConstants.ENOENT
        }
        require(denied)
    }
}
