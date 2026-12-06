// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer
import org.junit.Assert.*
import org.junit.Test
class PdfProtocolTest {
    private fun good() = intArrayOf(PdfProtocol.MAGIC, 1231, 1600, 0, 2, 99001, 234, PdfProtocol.REQUIRED_FLAGS)
    @Test fun thumbnailFrameBounds() {
        val thumb = good().apply { this[1] = 120; this[2] = 240 }
        assertEquals(480, PdfProtocol.validate(thumb, 0, 10123, 123, 240).rowBytes)
        assertThrows(IllegalArgumentException::class.java) { PdfProtocol.validate(good(), 0, 10123, 123, 240) }
        assertThrows(IllegalArgumentException::class.java) { PdfProtocol.validate(thumb, 0, 10123, 123, 241) }
    }
    @Test fun sharpFrameBounds() {
        val sharp = good().apply { this[1] = 1846; this[2] = 2400 }
        assertEquals(7384, PdfProtocol.validate(sharp, 0, 10123, 123, 2400).rowBytes)
        assertThrows(IllegalArgumentException::class.java) { PdfProtocol.validate(sharp, 0, 10123, 123, 1600) }
        assertThrows(IllegalArgumentException::class.java) { PdfProtocol.validate(good(), 0, 10123, 123, 2400) }
        assertThrows(IllegalArgumentException::class.java) { PdfProtocol.validate(sharp.apply { this[2] = 2401 }, 0, 10123, 123, 2400) }
    }
    @Test fun validFrame() { assertEquals(4924, PdfProtocol.validate(good(), 0, 10123, 123).rowBytes) }
    @Test fun rejectInvalidDimensions() {
        for (value in listOf(0, -1, 1601, Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { PdfProtocol.validate(good().apply { this[1] = value }, 0, 10123, 123) }
        }
    }
    @Test fun rejectInvalidIdentityPageAndMagic() {
        for ((index, value) in listOf(0 to 0, 3 to 1, 4 to 0, 4 to 10001, 5 to 10123, 6 to 123, 7 to 0, 7 to 1, 7 to 2, 7 to 7)) {
            assertThrows(IllegalArgumentException::class.java) { PdfProtocol.validate(good().apply { this[index] = value }, 0, 10123, 123) }
        }
    }
}
