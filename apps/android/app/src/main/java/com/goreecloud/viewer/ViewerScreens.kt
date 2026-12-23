// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal enum class Format(val title: String, val detail: String) {
    GoreeMark("GoreeMark", ".gmd files up to 256 KB"),
    Text("Text", "Plain text up to 2 MB"),
    Pdf("PDF", "Files you trust, up to 16 MB")
}

/** Start screen: the title above, the document types within thumb reach below. */
@Composable
internal fun HomeScreen(message: String, problem: Boolean, loading: Boolean, onCancel: (() -> Unit)?, onOpen: (Format) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Viewer", style = MaterialTheme.typography.displayMedium, modifier = Modifier.semantics { heading() })
                Text("Read only. Files stay on this device.", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
            }
            Column(Modifier.padding(top = 32.dp)) {
                if (message.isNotEmpty()) Text(
                    message, style = MaterialTheme.typography.bodyLarge, color = if (problem) scheme.error else scheme.onSurface,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }
                )
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp))
                if (onCancel != null) TextButton(onClick = onCancel, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Cancel") }
                Text("Open a document", style = MaterialTheme.typography.titleMedium, color = scheme.primary,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp).semantics { heading() })
                Format.entries.forEach { format ->
                    HorizontalDivider(Modifier.padding(horizontal = 24.dp), color = scheme.outlineVariant)
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = !loading, onClickLabel = "Choose a file", role = Role.Button) { onOpen(format) }
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        FormatGlyph(format)
                        Column {
                            Text(format.title, style = MaterialTheme.typography.titleLarge)
                            Text(format.detail, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

/** An original page symbol. The marks on the page tell the types apart, not the color alone. */
@Composable
private fun FormatGlyph(format: Format) {
    val scheme = MaterialTheme.colorScheme
    val page = if (format == Format.GoreeMark) scheme.primary else scheme.primaryContainer
    val marks = if (format == Format.GoreeMark) scheme.onPrimary else scheme.onPrimaryContainer
    Canvas(Modifier.size(36.dp, 46.dp)) {
        val u = size.width / 36f
        fun bar(x: Float, y: Float, w: Float, h: Float) = drawRoundRect(marks, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(1.5f * u))
        drawPath(Path().apply {
            moveTo(6 * u, 0f); lineTo(24 * u, 0f); lineTo(36 * u, 12 * u); lineTo(36 * u, 40 * u)
            quadraticTo(36 * u, 46 * u, 30 * u, 46 * u); lineTo(6 * u, 46 * u)
            quadraticTo(0f, 46 * u, 0f, 40 * u); lineTo(0f, 6 * u); quadraticTo(0f, 0f, 6 * u, 0f); close()
        }, page)
        drawPath(Path().apply { moveTo(24 * u, 0f); lineTo(24 * u, 8 * u); quadraticTo(24 * u, 12 * u, 28 * u, 12 * u); lineTo(36 * u, 12 * u); close() }, marks, alpha = .45f)
        when (format) {
            // Heading, a small table and a progress bar.
            Format.GoreeMark -> {
                bar(7f, 10f, 12f, 3f)
                for (row in 0..1) for (column in 0..1) bar(7f + column * 12, 19f + row * 7, 10f, 5f)
                bar(7f, 35f, 15f, 3f)
            }
            Format.Text -> for ((row, width) in listOf(12f, 22f, 22f, 22f, 14f).withIndex()) bar(7f, 10f + row * 6.5f, width, 2.6f)
            // A fixed page: picture area with a caption.
            Format.Pdf -> { bar(7f, 17f, 22f, 13f); bar(7f, 34f, 22f, 2.6f); bar(7f, 39f, 13f, 2.6f) }
        }
    }
}

/** Slim bar above an open document. */
@Composable
internal fun DocumentBar(name: String, detail: String, onCancel: (() -> Unit)?, onClose: () -> Unit, closeEnabled: Boolean) {
    Column {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name.ifEmpty { "Document" }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onCancel != null) TextButton(onClick = onCancel) { Text("Cancel") }
            TextButton(onClick = onClose, enabled = closeEnabled) { Text("Close") }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** Flat controls along the bottom edge. */
@Composable
internal fun ToolStrip(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), content = content)
    }
}

/** The provider's file name, for display only. Never used as a path or to choose a format. */
internal fun documentName(resolver: ContentResolver, uri: Uri): String = runCatching {
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
}.getOrNull().orEmpty().let(::displayName)

/** Drops control and text-direction characters that could disguise a name, and bounds its length. */
internal fun displayName(name: String): String = name.filterNot {
    it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() || it == '\u2028' || it == '\u2029'
}.trim().take(200)
