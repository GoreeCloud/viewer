// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** One row for turning pages. Everything else is in the Options menu above it, so the page keeps the space. */
@Composable
internal fun PageBar(
    page: Int, total: Int, canPrevious: Boolean, canNext: Boolean,
    onPrevious: () -> Unit, onNext: () -> Unit, onPage: (() -> Unit)?, pageEnabled: Boolean,
    options: @Composable ColumnScope.(close: () -> Unit) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    // Large text moves a button to the next line instead of breaking its word.
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onPrevious, enabled = canPrevious) { Text("Previous", softWrap = false) }
        if (onPage != null) TextButton(onClick = onPage, enabled = pageEnabled, modifier = Modifier.semantics { contentDescription = "Page ${page + 1} of $total. Go to page" }) {
            Text("${page + 1} / $total", softWrap = false)
        } else Text("${page + 1} / $total", style = MaterialTheme.typography.labelLarge, softWrap = false,
            modifier = Modifier.padding(horizontal = 12.dp).semantics { contentDescription = "Page ${page + 1} of $total" })
        TextButton(onClick = onNext, enabled = canNext) { Text("Next", softWrap = false) }
        Box {
            TextButton(onClick = { open = true }) { Text("Options", softWrap = false) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) { options { open = false } }
        }
    }
}

@Composable
internal fun Option(label: String, enabled: Boolean = true, state: String? = null, onClick: () -> Unit) = DropdownMenuItem(
    text = { Text(label, style = MaterialTheme.typography.bodyLarge) }, onClick = onClick, enabled = enabled,
    trailingIcon = state?.let { { Text(it, style = MaterialTheme.typography.labelLarge) } }
)

/** Stays open while zooming, so several steps need one visit to the menu. */
@Composable
internal fun ZoomOption(zoom: Float, onZoom: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Zoom ${(zoom * 100).roundToInt()}%", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite })
        IconButton(onClick = { onZoom(ReadingLayout.stepZoom(zoom, up = false)) }, enabled = zoom > 1f) {
            Text("\u2212", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { contentDescription = "Zoom out" })
        }
        IconButton(onClick = { onZoom(ReadingLayout.stepZoom(zoom, up = true)) }, enabled = zoom < 2f) {
            Text("+", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { contentDescription = "Zoom in" })
        }
    }
}
