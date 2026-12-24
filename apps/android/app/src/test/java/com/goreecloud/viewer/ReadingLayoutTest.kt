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
    @Test fun zoomKeepsThePointUnderTheFingers() {
        // Page as wide as the view, doubled around x = 200: that point was at 200 of 800 and is now at 400 of 1600.
        assertEquals(200f, ReadingLayout.scrollAfterZoom(0f, 800f, 800f, 1600f, 200f, 200f), 0.01f)
        // The same while both fingers move 50 to the right.
        assertEquals(150f, ReadingLayout.scrollAfterZoom(0f, 800f, 800f, 1600f, 200f, 250f), 0.01f)
        // Already scrolled, zooming out again returns to the start.
        assertEquals(0f, ReadingLayout.scrollAfterZoom(200f, 800f, 1600f, 800f, 200f, 200f), 0.01f)
        // A centered page that becomes larger than the view: 100 from its top edge.
        assertEquals(0f, ReadingLayout.scrollAfterZoom(0f, 1000f, 600f, 1200f, 300f, 300f), 0.01f)
        assertEquals(100f, ReadingLayout.scrollAfterZoom(0f, 1000f, 600f, 1200f, 500f, 500f), 0.01f)
        // Many small steps end where one large step ends.
        var scroll = 0f; var size = 800f
        repeat(100) { val next = size * 1.005f; scroll = ReadingLayout.scrollAfterZoom(scroll, 800f, size, next, 300f, 300f); size = next }
        assertEquals(ReadingLayout.scrollAfterZoom(0f, 800f, 800f, size, 300f, 300f), scroll, 0.1f)
    }
    @Test fun aHeldPlaceComesBackAfterTheMargins() {
        // A page narrower than the view stays centered while it grows, then the held place returns under the fingers.
        val held = ReadingLayout.pointAt(0f, 1000f, 800f, 200f)
        assertEquals(0f, ReadingLayout.scrollTo(held, 1000f, 900f, 200f), 0f)
        val scroll = ReadingLayout.scrollTo(held, 1000f, 1600f, 200f)
        assertEquals(200f, held * 1600f - scroll, 0.01f)
    }
    @Test fun zoomNeverLeavesThePage() {
        assertEquals(0f, ReadingLayout.scrollAfterZoom(0f, 800f, 800f, 1000f, 0f, 700f), 0f)
        assertEquals(200f, ReadingLayout.scrollAfterZoom(0f, 800f, 800f, 1000f, 800f, -900f), 0f)
        assertEquals(0f, ReadingLayout.scrollAfterZoom(300f, 800f, 1600f, 700f, 10f, 10f), 0f)
    }
    @Test fun menuStepsFromAnyLevel() {
        assertEquals(1.25f, ReadingLayout.stepZoom(1f, true), 0f)
        assertEquals(1.5f, ReadingLayout.stepZoom(1.37f, true), 0f)
        assertEquals(1.25f, ReadingLayout.stepZoom(1.37f, false), 0f)
        assertEquals(1.25f, ReadingLayout.stepZoom(1.5f, false), 0f)
        assertEquals(2f, ReadingLayout.stepZoom(1.99f, true), 0f)
        assertEquals(2f, ReadingLayout.stepZoom(2f, true), 0f)
        assertEquals(1f, ReadingLayout.stepZoom(1f, false), 0f)
    }
}
