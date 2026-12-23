// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

/** Display geometry only: never changes the renderer resolution or source. */
internal object ReadingLayout {
    const val MAX_DISPLAY_SIDE = 4096f
    data class Size(val width: Float, val height: Float)
    fun page(viewWidth: Float, viewHeight: Float, imageWidth: Int, imageHeight: Int,
             fitWidth: Boolean, zoom: Float): Size {
        require(viewWidth.isFinite() && viewHeight.isFinite() && viewWidth > 0 && viewHeight > 0)
        require(imageWidth in 1..PdfPreview.SHARP_SIDE && imageHeight in 1..PdfPreview.SHARP_SIDE)
        require(zoom.isFinite() && zoom in 1f..2f)
        val base = if (fitWidth) viewWidth / imageWidth
                   else minOf(viewWidth / imageWidth, viewHeight / imageHeight)
        val scale = minOf(base * zoom, MAX_DISPLAY_SIDE / maxOf(imageWidth, imageHeight))
        return Size(maxOf(1f, imageWidth * scale), maxOf(1f, imageHeight * scale))
    }
    /**
     * Scroll position on one axis after a zoom, so the page point under [from] ends up under [to].
     * A page smaller than the view is centered. The result stays inside the page.
     */
    fun scrollAfterZoom(scroll: Float, view: Float, old: Float, new: Float, from: Float, to: Float): Float {
        require(view > 0 && old > 0 && new > 0)
        val point = (scroll + from - maxOf(0f, (view - old) / 2)) / old
        return (maxOf(0f, (view - new) / 2) + point * new - to).coerceIn(0f, maxOf(0f, new - view))
    }
    /** The next quarter step up or down, also from a level set with two fingers. */
    fun stepZoom(zoom: Float, up: Boolean): Float {
        val quarters = zoom / .25f
        val next = if (up) kotlin.math.floor(quarters + .01f) + 1 else kotlin.math.ceil(quarters - .01f) - 1
        return (next * .25f).coerceIn(1f, 2f)
    }
}
