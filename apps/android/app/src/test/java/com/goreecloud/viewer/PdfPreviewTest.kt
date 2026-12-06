// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer
import org.junit.Assert.*
import org.junit.Test
class PdfPreviewTest {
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
