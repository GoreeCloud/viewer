// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer
import org.junit.Assert.*
import org.junit.Test
class TextPreviewTest {
    @Test fun unicodeAndEmpty() { assertEquals("日本語\n", TextPreview.decode("日本語\n".byteInputStream())); assertEquals("", TextPreview.decode(byteArrayOf().inputStream())) }
    @Test fun invalidInputs() {
        for (bytes in listOf(byteArrayOf(0), byteArrayOf(0xc0.toByte(),0xaf.toByte()), "%PDF-1.7".toByteArray(), ByteArray(TextPreview.MAX_BYTES+1){65})) {
            assertThrows(IllegalArgumentException::class.java) { TextPreview.decode(bytes.inputStream()) }
        }
    }
    @Test fun exactLimit() { assertEquals(TextPreview.MAX_BYTES, TextPreview.decode(ByteArray(TextPreview.MAX_BYTES){65}.inputStream()).length) }
    @Test fun displayNameIsPlainAndBounded() {
        assertEquals("notes.gmd", displayName(" notes.gmd\n"))
        // Direction and zero-width characters could make one name look like another.
        assertEquals("fdp.exe", displayName("\u202Efdp\u202C.\u200Bexe\u0000"))
        assertEquals("Café 日本語.pdf", displayName("Café 日本語.pdf"))
        assertEquals(200, displayName("a".repeat(5000)).length)
        assertEquals("", displayName("\u2066\u2069"))
    }
}
