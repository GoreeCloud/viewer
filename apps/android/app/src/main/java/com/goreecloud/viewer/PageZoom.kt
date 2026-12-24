// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
    private var margin = 0f; private var held = Offset.Zero

    /** A new scroll state starts at its place in the same frame as the new size, so the page does not jump. */
    class Position(private val exact: Float = 0f) {
        val scroll = ScrollState(exact.roundToInt())
        // Slow pinches move less than a pixel at a time. Keep the fraction until the page is scrolled.
        val value get() = if (scroll.value == exact.roundToInt()) exact else scroll.value.toFloat()
    }
    /** [margin] is the space around a whole page. A page fitted to the width uses all of it. */
    fun measured(viewWidth: Int, viewHeight: Int, image: Bitmap, margin: Float = 0f) {
        this.margin = margin
        this.viewWidth = viewWidth.coerceAtLeast(1).toFloat(); this.viewHeight = viewHeight.coerceAtLeast(1).toFloat()
        imageWidth = image.width; imageHeight = image.height
    }
    fun size(at: Float = zoom): ReadingLayout.Size {
        val around = if (fitWidth) 0f else margin * 2
        return ReadingLayout.page((viewWidth - around).coerceAtLeast(1f), (viewHeight - around).coerceAtLeast(1f), imageWidth, imageHeight, fitWidth, at)
    }
    /** Two fingers touch the page at [at]. That place of the page stays under them until they lift. */
    fun hold(at: Offset) {
        val now = size()
        held = Offset(ReadingLayout.pointAt(across.value, viewWidth, now.width, at.x), ReadingLayout.pointAt(down.value, viewHeight, now.height, at.y))
    }
    /** Brings the held place under [to] while the zoom changes by [factor]. */
    fun pinch(factor: Float, to: Offset) {
        if (!factor.isFinite() || factor <= 0f) return
        val next = (zoom * factor).coerceIn(1f, 2f); val new = size(next)
        zoom = next
        across = Position(ReadingLayout.scrollTo(held.x, viewWidth, new.width, to.x))
        down = Position(ReadingLayout.scrollTo(held.y, viewHeight, new.height, to.y))
    }
    /** The buttons zoom around the middle of the visible part. */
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
internal fun PdfPageView(image: Bitmap, description: String, view: PageZoom, modifier: Modifier = Modifier,
                         margin: Dp = 0.dp, reserve: Dp = 0.dp, onTap: (() -> Unit)? = null) {
    BoxWithConstraints(modifier.pointerInput(view) {
        awaitEachGesture {
            var holding = false
            do {
                // Two fingers are read before the scrolling below sees them. One finger is left alone.
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    val from = event.calculateCentroid(useCurrent = false); val to = event.calculateCentroid()
                    if (from.isSpecified && to.isSpecified) {
                        if (!holding) { view.hold(from); holding = true }
                        view.pinch(event.calculateZoom(), to)
                    }
                    event.changes.forEach { it.consume() }
                } else holding = false
            } while (event.changes.any { it.pressed })
        }
    }) {
        // The page can pass under the floating bar, and its end can be scrolled clear of it.
        val density = LocalDensity.current
        val wide = maxWidth
        val free = (maxHeight - reserve).coerceAtLeast(1.dp)
        with(density) { view.measured(constraints.maxWidth, free.roundToPx(), image, margin.toPx()) }
        val size = view.size()
        val (w, h) = with(density) { size.width.toDp() to size.height.toDp() }
        Box(Modifier.fillMaxSize().horizontalScroll(view.across.scroll).verticalScroll(view.down.scroll)) {
            Column {
                Box(Modifier.size(maxOf(wide, w), maxOf(free, h)), contentAlignment = Alignment.Center) {
                    Image(image.asImageBitmap(), contentDescription = description, contentScale = ContentScale.Fit, modifier = Modifier.size(w, h)
                        .then(if (onTap == null) Modifier else Modifier.clickable(remember { MutableInteractionSource() }, null,
                            onClickLabel = "Show the controls", onClick = onTap)))
                }
                Spacer(Modifier.height(reserve))
            }
        }
    }
}
