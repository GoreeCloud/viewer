// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

internal object PdfProtocol {
    const val RENDER = 1
    const val MAGIC = 0x47565037 // GVP7
    const val HEADER_BYTES = 32
    const val READ_ONLY_INPUT = 1
    const val PRIVATE_DIRECTORY_DENIED = 2
    const val REQUIRED_FLAGS = READ_ONLY_INPUT or PRIVATE_DIRECTORY_DENIED
    data class Header(val width: Int, val height: Int, val page: Int, val total: Int, val uid: Int, val pid: Int, val flags: Int) {
        val rowBytes get() = width * 4
    }
    fun validate(values: IntArray, expectedPage: Int, appUid: Int, appPid: Int, side: Int = PdfPreview.MAX_SIDE): Header {
        require(PdfPreview.validSide(side))
        require(values.size == 8 && values[0] == MAGIC) { "Invalid renderer response." }
        val h = Header(values[1], values[2], values[3], values[4], values[5], values[6], values[7])
        require(h.width in 1..side && h.height in 1..side)
        if (side == PdfPreview.SHARP_SIDE) require(maxOf(h.width, h.height) == side)
        require(h.total in 1..PdfPreview.MAX_PAGES && h.page == expectedPage && h.page in 0 until h.total)
        require(h.uid > 0 && h.uid != appUid && h.pid > 0 && h.pid != appPid)
        require(h.flags == REQUIRED_FLAGS) { "Renderer boundary check failed." }
        return h
    }
}
