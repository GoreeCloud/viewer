// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer
import org.junit.Assert.*
import org.junit.Test
class PdfProtocolTest {
    private fun good() = intArrayOf(PdfProtocol.MAGIC, 1231, 1600, 0, 2, 99001, 234)
    @Test fun validFrame() { assertEquals(4924, PdfProtocol.validate(good(), 0, 10123, 123).rowBytes) }
    @Test fun rejectInvalidDimensions() {
        for (value in listOf(0, -1, 1601, Int.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { PdfProtocol.validate(good().apply { this[1] = value }, 0, 10123, 123) }
        }
    }
    @Test fun rejectInvalidIdentityPageAndMagic() {
        for ((index, value) in listOf(0 to 0, 3 to 1, 4 to 0, 4 to 10001, 5 to 10123, 6 to 123)) {
            assertThrows(IllegalArgumentException::class.java) { PdfProtocol.validate(good().apply { this[index] = value }, 0, 10123, 123) }
        }
    }
}
