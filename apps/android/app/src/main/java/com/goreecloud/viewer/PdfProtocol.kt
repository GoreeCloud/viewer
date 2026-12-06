// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

internal object PdfProtocol {
    const val RENDER = 1
    const val MAGIC = 0x47565034 // GVP4
    const val HEADER_BYTES = 28
    data class Header(val width: Int, val height: Int, val page: Int, val total: Int, val uid: Int, val pid: Int) {
        val rowBytes get() = width * 4
    }
    fun validate(values: IntArray, expectedPage: Int, appUid: Int, appPid: Int): Header {
        require(values.size == 7 && values[0] == MAGIC) { "Invalid renderer response." }
        val h = Header(values[1], values[2], values[3], values[4], values[5], values[6])
        require(h.width in 1..PdfPreview.MAX_SIDE && h.height in 1..PdfPreview.MAX_SIDE)
        require(h.total in 1..PdfPreview.MAX_PAGES && h.page == expectedPage && h.page in 0 until h.total)
        require(h.uid > 0 && h.uid != appUid && h.pid > 0 && h.pid != appPid)
        return h
    }
}
