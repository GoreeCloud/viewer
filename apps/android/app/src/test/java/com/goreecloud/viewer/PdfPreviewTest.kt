// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer
import org.junit.Assert.*
import org.junit.Test
class PdfPreviewTest {
    @Test fun directPageInput() {
        assertEquals(0, PdfPreview.pageIndex("1", 2))
        assertEquals(1, PdfPreview.pageIndex("2", 2))
        assertEquals(9999, PdfPreview.pageIndex("10000", 10000))
        for (s in listOf("", "0", "3", "-1", "+1", "1.0", " 1", "１", "999999")) {
            assertNull(s, PdfPreview.pageIndex(s, 2))
        }
        assertNull(PdfPreview.pageIndex("1", 0))
        assertNull(PdfPreview.pageIndex("1", 10001))
    }
    @Test fun bounds() {
        assertEquals(800 to 1600, PdfPreview.dimensions(100, 200))
        assertEquals(1600 to 1, PdfPreview.dimensions(Int.MAX_VALUE, 1))
        assertThrows(IllegalArgumentException::class.java) { PdfPreview.dimensions(0, 1) }
    }
    @Test fun headersAndSize() {
        assertArrayEquals("%PDF-1.4".toByteArray(), PdfPreview.read("%PDF-1.4".byteInputStream()))
        assertThrows(IllegalArgumentException::class.java) { PdfPreview.read("hello".byteInputStream()) }
        assertThrows(IllegalArgumentException::class.java) { PdfPreview.read(ByteArray(PdfPreview.MAX_BYTES+1){65}.inputStream()) }
    }
}
