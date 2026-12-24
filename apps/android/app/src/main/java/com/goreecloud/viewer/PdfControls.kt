// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Turning pages takes one floating bar. Everything else is in the options sheet, so the page keeps the space. */
@Composable
internal fun PageBar(
    page: Int, total: Int, working: Boolean, canPrevious: Boolean, canNext: Boolean, onPrevious: () -> Unit, onNext: () -> Unit,
    onPage: (() -> Unit)?, onOptions: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier
) = FloatingBar(modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.padding(4.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        RoundButton(Icons.previous, "Previous page", canPrevious, onClick = onPrevious)
        Box(Modifier.widthIn(min = 96.dp).heightIn(min = 56.dp).clip(CircleShape)
            .then(if (onPage != null && !working) Modifier.clickable(role = Role.Button, onClick = onPage) else Modifier).padding(horizontal = 4.dp), Alignment.Center) {
            if (working) WorkingBar(scheme.surfaceVariant, scheme.primary, "Reading page")
            else Text("${page + 1} of $total", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, maxLines = 1,
                modifier = Modifier.semantics { contentDescription = "Page ${page + 1} of $total" + if (onPage != null) ". Go to page" else "" })
        }
        RoundButton(Icons.next, "Next page", canNext, onClick = onNext)
        if (working) RoundButton(Icons.close, "Stop reading this page", onClick = onCancel)
        else RoundButton(Icons.options, "Reading options", onClick = onOptions)
    }
}

/** A short message above the bar, with one way to act on it. */
@Composable
internal fun BarMessage(text: String, action: String? = null, onAction: () -> Unit = {}) =
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 6.dp) {
        Row(Modifier.heightIn(min = 48.dp).padding(start = 20.dp, end = if (action == null) 20.dp else 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false).padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite })
            if (action != null) TextButton(onAction) { Text(action) }
        }
    }

/** Rises from the bottom edge. The page above stays visible, so a change shows at once. */
@Composable
internal fun BoxScope.OptionsSheet(open: Boolean, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(open, onClose)
    if (open) Box(Modifier.matchParentSize().clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClose)
        .semantics { contentDescription = "Close the options" })
    BoxWithConstraints(Modifier.matchParentSize(), Alignment.BottomCenter) {
        val most = maxHeight * 0.9f
        AnimatedVisibility(open, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            Surface(Modifier.widthIn(max = 560.dp).fillMaxWidth(), RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
                MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 12.dp) {
                Column(Modifier.heightIn(max = most).verticalScroll(rememberScrollState()).navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 12.dp), content = content)
            }
        }
    }
}

/** One choice of the sheet. With [on] it is a switch, otherwise it does something and closes the sheet. */
@Composable
internal fun Option(icon: ImageVector, label: String, enabled: Boolean = true, on: Boolean? = null, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    HorizontalDivider(color = scheme.outlineVariant)
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
        .then(if (on != null) Modifier.toggleable(on, enabled, Role.Switch) { onClick() } else Modifier.clickable(enabled, role = Role.Button, onClick = onClick)),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(24.dp), tint = scheme.primary)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
        if (on != null) Switch(on, null, enabled = true, colors = SwitchDefaults.colors(
            checkedThumbColor = scheme.onPrimary, checkedTrackColor = scheme.primary,
            uncheckedThumbColor = scheme.outline, uncheckedBorderColor = scheme.outline, uncheckedTrackColor = Color.Transparent))
    }
}

@Composable
internal fun ZoomOption(zoom: Float, onZoom: (Float) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val percent = (zoom * 100).roundToInt()
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "Zoom $percent%"; liveRegion = LiveRegionMode.Polite }) {
            Text("Zoom", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics {})
            Text("$percent%", style = MaterialTheme.typography.headlineMedium, color = scheme.onSurface, modifier = Modifier.clearAndSetSemantics {})
        }
        if (zoom != 1f) TextButton({ onZoom(1f) }, Modifier.semantics { contentDescription = "Reset zoom" }) { Text("Reset") }
        RoundButton(Icons.minus, "Zoom out", zoom > 1f) { onZoom(ReadingLayout.stepZoom(zoom, up = false)) }
        RoundButton(Icons.plus, "Zoom in", zoom < 2f, lit = true) { onZoom(ReadingLayout.stepZoom(zoom, up = true)) }
    }
}

/** Small pictures of five pages at a time. */
@Composable
internal fun PagesScreen(
    name: String, total: Int, current: Int, group: IntRange, previews: Map<Int, PdfPreview.Page>, failed: Set<Int>,
    onGroup: (Int) -> Unit, onOpen: (Int) -> Unit, onClose: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(look.desk)) {
        DocumentBar("All pages", name, "Close all pages", onClose)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(sides).padding(horizontal = 24.dp, vertical = 28.dp),
                Arrangement.spacedBy(26.dp), Alignment.CenterHorizontally) {
                for (row in group.chunked(3)) Row(Modifier.widthIn(max = 480.dp).fillMaxWidth(), Arrangement.spacedBy(18.dp)) {
                    for (index in row) Thumbnail(index, index == current, previews[index], index in failed, Modifier.weight(1f)) { onOpen(index) }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().windowInsetsPadding(sides).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically) {
            RoundButton(Icons.previous, "Earlier pages", group.first > 0, lit = group.first > 0) { onGroup(group.first - 1) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (group.first == group.last) "${group.first + 1} of $total" else "${group.first + 1} to ${group.last + 1} of $total",
                    style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                if (current !in group) TextButton({ onGroup(current) }) { Text("Back to page ${current + 1}", textAlign = TextAlign.Center) }
            }
            RoundButton(Icons.next, "Later pages", group.last + 1 < total, lit = group.last + 1 < total) { onGroup(group.last + 1) }
        }
    }
}

@Composable
private fun Thumbnail(index: Int, here: Boolean, page: PdfPreview.Page?, failed: Boolean, modifier: Modifier, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onOpen)
        .semantics(mergeDescendants = true) { selected = here; contentDescription = "Page ${index + 1}" + if (here) ", current page" else "" }
        .padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 7.dp).aspectRatio(102f / 132f), Alignment.Center) {
            val ratio = page?.let { it.bitmap.width.toFloat() / it.bitmap.height } ?: (102f / 132f)
            Box(Modifier.aspectRatio(ratio.coerceIn(0.05f, 20f), matchHeightConstraintsFirst = ratio < 102f / 132f).drawBehind {
                if (here) {
                    val out = 5.dp.toPx()
                    drawRect(scheme.primary, Offset(-out, -out), Size(size.width + out * 2, size.height + out * 2), style = Stroke(4.dp.toPx()))
                }
            }.background(if (page == null) scheme.surfaceVariant else Color.White), Alignment.Center) {
                if (page != null) Image(page.bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else if (failed) Text("Can’t be shown", Modifier.padding(6.dp), color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }
        Text("${index + 1}", style = MaterialTheme.typography.bodyMedium, fontWeight = if (here) FontWeight.Bold else null,
            color = if (here) scheme.onPrimaryContainer else scheme.onSurface,
            modifier = Modifier.clip(CircleShape).background(if (here) scheme.primaryContainer else Color.Transparent).padding(horizontal = 16.dp, vertical = 4.dp))
    }
}

@Composable
internal fun PageDialog(page: Int, total: Int, onClose: () -> Unit, onGo: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var input by remember { mutableStateOf((page + 1).toString()) }
    val target = PdfPreview.pageIndex(input, total)
    AlertDialog(
        onDismissRequest = onClose, containerColor = scheme.surfaceContainer,
        title = { Text("Go to page", style = MaterialTheme.typography.headlineMedium) },
        text = {
            OutlinedTextField(input, { if (it.length <= 5 && it.all { c -> c in '0'..'9' }) input = it }, Modifier.fillMaxWidth(), singleLine = true,
                textStyle = MaterialTheme.typography.headlineMedium, label = { Text("Page 1 to $total") }, isError = input.isNotEmpty() && target == null,
                shape = MaterialTheme.shapes.medium, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { if (target != null) onGo(target) }))
        },
        confirmButton = { Button({ if (target != null) onGo(target) }, Modifier.heightIn(min = 48.dp), enabled = target != null) { Text("Go") } },
        dismissButton = { TextButton(onClose, Modifier.heightIn(min = 48.dp)) { Text("Cancel") } })
}
