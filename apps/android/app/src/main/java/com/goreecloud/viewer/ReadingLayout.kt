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
}
