// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt

/** Zoom level and position of one PDF page. A zoom change keeps the chosen point of the page in place. */
@Stable
internal class PageZoom {
    var zoom by mutableFloatStateOf(1f); private set
    var fitWidth by mutableStateOf(false); private set
    var across by mutableStateOf(Position()); private set
    var down by mutableStateOf(Position()); private set
    private var viewWidth = 0f; private var viewHeight = 0f
    private var imageWidth = 0; private var imageHeight = 0

    /** A new scroll state starts at its place in the same frame as the new size, so the page does not jump. */
    class Position(private val exact: Float = 0f) {
        val scroll = ScrollState(exact.roundToInt())
        // Slow pinches move less than a pixel at a time. Keep the fraction until the page is scrolled.
        val value get() = if (scroll.value == exact.roundToInt()) exact else scroll.value.toFloat()
    }
    fun measured(viewWidth: Int, viewHeight: Int, image: Bitmap) {
        this.viewWidth = viewWidth.coerceAtLeast(1).toFloat(); this.viewHeight = viewHeight.coerceAtLeast(1).toFloat()
        imageWidth = image.width; imageHeight = image.height
    }
    fun size(at: Float = zoom) = ReadingLayout.page(viewWidth, viewHeight, imageWidth, imageHeight, fitWidth, at)
    /** Moves the page point under [from] to [to] while the zoom changes by [factor]. */
    fun pinch(factor: Float, from: Offset, to: Offset) {
        if (!factor.isFinite() || factor <= 0f) return
        change((zoom * factor).coerceIn(1f, 2f), from, to)
    }
    /** The menu zooms around the middle of the visible part. */
    fun change(next: Float, from: Offset = Offset(viewWidth / 2, viewHeight / 2), to: Offset = from) {
        if (imageWidth == 0) { zoom = next; return }
        val old = size(); val new = size(next)
        val x = ReadingLayout.scrollAfterZoom(across.value, viewWidth, old.width, new.width, from.x, to.x)
        val y = ReadingLayout.scrollAfterZoom(down.value, viewHeight, old.height, new.height, from.y, to.y)
        zoom = next; across = Position(x); down = Position(y)
    }
    fun toTop() { across = Position(); down = Position() }
    fun toggleFit() { fitWidth = !fitWidth; zoom = 1f; toTop() }
    fun reset() { fitWidth = false; zoom = 1f; toTop() }
}

@Composable
internal fun PdfPageView(image: Bitmap, description: String, view: PageZoom, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.pointerInput(view) {
        awaitEachGesture {
            do {
                // Two fingers are read before the scrolling below sees them. One finger is left alone.
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    val from = event.calculateCentroid(useCurrent = false); val to = event.calculateCentroid()
                    if (from.isSpecified && to.isSpecified) view.pinch(event.calculateZoom(), from, to)
                    event.changes.forEach { it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }) {
        view.measured(constraints.maxWidth, constraints.maxHeight, image)
        val size = view.size()
        val area = maxWidth to maxHeight
        val (w, h) = with(LocalDensity.current) { size.width.toDp() to size.height.toDp() }
        Box(Modifier.fillMaxSize().horizontalScroll(view.across.scroll).verticalScroll(view.down.scroll)) {
            Box(Modifier.size(maxOf(area.first, w), maxOf(area.second, h)), contentAlignment = Alignment.Center) {
                Image(image.asImageBitmap(), contentDescription = description, modifier = Modifier.size(w, h), contentScale = ContentScale.Fit)
            }
        }
    }
}
