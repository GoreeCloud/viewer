// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer
import org.junit.Assert.*
import org.junit.Test
class PdfPreviewTest {
    @Test fun sharpProfile() {
        assertTrue(PdfPreview.validSide(PdfPreview.SHARP_SIDE))
        assertEquals(1200 to 2400, PdfPreview.dimensions(100, 200, PdfPreview.SHARP_SIDE))
        assertEquals(2400 to 1200, PdfPreview.dimensions(200, 100, PdfPreview.SHARP_SIDE))
        assertFalse(PdfPreview.validSide(2401))
        assertThrows(IllegalArgumentException::class.java) { PdfPreview.dimensions(100, 200, 2401) }
    }
    @Test fun rollingReadingWindow() {
        assertEquals(0..1, PdfPreview.readingWindow(0, 7))
        assertEquals(1..3, PdfPreview.readingWindow(2, 7))
        assertEquals(5..6, PdfPreview.readingWindow(6, 7))
        assertEquals(0..0, PdfPreview.readingWindow(0, 1))
        assertEquals(listOf(2, 1, 3), PdfPreview.readingOrder(2, 7))
        assertEquals(listOf(9999, 9998), PdfPreview.readingOrder(9999, 10000))
        assertThrows(IllegalArgumentException::class.java) { PdfPreview.readingWindow(-1, 7) }
    }
    @Test fun boundedReadingGroups() {
        assertEquals(0..1, PdfPreview.readingGroup(1, 2))
        assertEquals(0..2, PdfPreview.readingGroup(2, 7))
        assertEquals(3..5, PdfPreview.readingGroup(3, 7))
        assertEquals(6..6, PdfPreview.readingGroup(6, 7))
        assertEquals(9999..9999, PdfPreview.readingGroup(9999, 10000))
        assertThrows(IllegalArgumentException::class.java) { PdfPreview.readingGroup(7, 7) }
    }
    @Test fun thumbnailGroupsAndDimensions() {
        assertEquals(0..1, PdfPreview.pageGroup(1, 2))
        assertEquals(5..9, PdfPreview.pageGroup(7, 10000))
        assertEquals(9995..9999, PdfPreview.pageGroup(9999, 10000))
        assertEquals(5..6, PdfPreview.pageGroup(6, 7))
        assertEquals(120 to 240, PdfPreview.dimensions(100, 200, 240))
        assertThrows(IllegalArgumentException::class.java) { PdfPreview.dimensions(100, 200, 241) }
        assertThrows(IllegalArgumentException::class.java) { PdfPreview.pageGroup(2, 2) }
    }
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
