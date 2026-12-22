// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

/** Fixed one-response frame from the isolated GoreeMark worker. */
internal object GoreeMarkProtocol {
    const val PREVIEW = 1
    const val MAGIC = 0x474d4431 // GMD1
    const val HEADER_BYTES = 20
    const val MAX_SOURCE = 256 * 1024
    const val MAX_MODEL = 4 * 1024 * 1024
    const val REFUSED = 0
    data class Header(val length: Int, val uid: Int, val pid: Int)
    fun validate(values: IntArray, appUid: Int, appPid: Int): Header {
        require(values.size == 5 && values[0] == MAGIC) { "Invalid viewer response." }
        val h = Header(values[1], values[2], values[3])
        require(h.length in REFUSED..MAX_MODEL) { "Invalid viewer response." }
        require(h.uid > 0 && h.uid != appUid && h.pid > 0 && h.pid != appPid) { "Isolation check failed." }
        require(values[4] == PdfProtocol.REQUIRED_FLAGS) { "Isolation check failed." }
        return h
    }
}
