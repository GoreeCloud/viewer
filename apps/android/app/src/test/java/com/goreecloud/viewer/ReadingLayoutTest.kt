// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import org.junit.Assert.*
import org.junit.Test

class ReadingLayoutTest {
    @Test fun sharpDoesNotChangeDisplayGeometry() {
        val standard = ReadingLayout.page(800f, 600f, 800, 1600, true, 2f)
        val sharp = ReadingLayout.page(800f, 600f, 1200, 2400, true, 2f)
        assertEquals(standard.width, sharp.width, 0.01f)
        assertEquals(standard.height, sharp.height, 0.01f)
        assertThrows(IllegalArgumentException::class.java) { ReadingLayout.page(800f, 600f, 2401, 2400, true, 1f) }
    }
    @Test fun portraitFitsBothAxes() {
        val s = ReadingLayout.page(800f, 600f, 1000, 1500, false, 1f)
        assertEquals(400f, s.width, 0.01f)
        assertEquals(600f, s.height, 0.01f)
        val w = ReadingLayout.page(800f, 600f, 1000, 1500, true, 1f)
        assertEquals(800f, w.width, 0.01f)
        assertEquals(1200f, w.height, 0.01f)
    }
    @Test fun landscapeAndZoom() {
        val s = ReadingLayout.page(600f, 900f, 1500, 1000, false, 2f)
        assertEquals(1200f, s.width, 0.01f)
        assertEquals(800f, s.height, 0.01f)
    }
    @Test fun pathologicalAspectAndInvalidInputs() {
        val s = ReadingLayout.page(1080f, 1600f, 1, 1600, true, 2f)
        assertTrue(s.height <= ReadingLayout.MAX_DISPLAY_SIDE)
        assertTrue(s.width >= 1)
        assertThrows(IllegalArgumentException::class.java) { ReadingLayout.page(0f, 600f, 1, 1, false, 1f) }
        assertThrows(IllegalArgumentException::class.java) { ReadingLayout.page(800f, Float.POSITIVE_INFINITY, 1, 1, true, 1f) }
        assertThrows(IllegalArgumentException::class.java) { ReadingLayout.page(800f, 600f, 1, 1, true, 3f) }
    }
}
