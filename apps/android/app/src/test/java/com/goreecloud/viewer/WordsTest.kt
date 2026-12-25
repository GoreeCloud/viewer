// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import org.junit.Assert.*
import org.junit.Test

class WordsTest {
    @Test fun onlyPlainReasonsAreShown() {
        assertEquals("It’s empty.", reason(Format.GoreeMark, IllegalArgumentException("It’s empty.")))
        assertEquals("It isn’t a valid GoreeMark document.", reason(Format.GoreeMark, IsolatedGoreeMarkClient.Refused()))
        assertEquals("Viewer can’t show everything in it, so it stays closed.", reason(Format.GoreeMark, IllegalArgumentException("Unsupported viewer model.")))
        assertEquals("GoreeMark files can’t be shown on this device or in this build.", reason(Format.GoreeMark, IllegalStateException("It broke in /data/user/0")))
        assertEquals("It couldn’t be read.", reason(Format.Text, java.io.IOException("It failed at /storage/emulated/0/private.txt")))
        assertEquals("It couldn’t be read.", reason(Format.Text, IllegalArgumentException("Failed requirement.")))
        assertTrue("password" in reason(Format.Pdf, IllegalArgumentException("Select a PDF up to 16 MiB with a supported header.")))
    }
    @Test fun everyRefusedTextFileSaysWhy() {
        fun refused(bytes: ByteArray) = reason(Format.Text, assertThrows(IllegalArgumentException::class.java) { TextPreview.decode(bytes.inputStream()) })
        assertEquals("It’s larger than 2 MB.", refused(ByteArray(TextPreview.MAX_BYTES + 1) { 65 }))
        assertTrue(refused("%PDF-1.7".toByteArray()).startsWith("It isn’t plain text"))
        assertEquals("It isn’t saved as UTF-8 text.", refused(byteArrayOf(0xC3.toByte(), 0x28)))
    }
    @Test fun checklistLinesAreRecognized() {
        assertEquals(true, ticked("• [x] Tent"))
        assertEquals(true, ticked("• [X] Tent"))
        assertEquals(false, ticked("• [ ] First-aid kit"))
        assertNull(ticked("• Tent"))
        assertNull(ticked("[x] Tent"))
        assertNull(ticked("• [y] Tent"))
    }
}
