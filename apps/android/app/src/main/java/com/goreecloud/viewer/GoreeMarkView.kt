// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.goreecloud.ui.material3.GoreeCloudTheme

/** One entry of the reading page. Table rows are separate entries, so long tables scroll smoothly. */
private sealed interface Entry
private data class Whole(val block: GoreeMarkDocument.Block) : Entry
private data class TableRow(val table: GoreeMarkDocument.Table, val row: Int) : Entry
private const val HEADER = -1

/** Native, read-only presentation in document order: one flat page, without cards. */
@Composable
internal fun GoreeMarkView(document: GoreeMarkDocument, modifier: Modifier = Modifier) {
    val entries = remember(document) {
        document.blocks.flatMap { block ->
            if (block is GoreeMarkDocument.Table) (HEADER until block.rows.size).map { TableRow(block, it) } else listOf(Whole(block))
        }
    }
    BoxWithConstraints(modifier) {
        val column = 96.dp * LocalDensity.current.fontScale
        val room = maxWidth - 32.dp
        SelectionContainer {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                itemsIndexed(entries, key = { index, _ -> index }) { _, entry ->
                    when (entry) {
                        is Whole -> Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { BlockView(entry.block) }
                        is TableRow -> TableRowView(entry, wide = room >= column * entry.table.headers.size)
                    }
                }
            }
        }
    }
}

/** Block text ends with the source line break, which would show as an empty line. */
private fun trimmed(runs: List<GoreeMarkDocument.Run>): AnnotatedString = styled(runs).let { it.subSequence(0, it.text.trimEnd('\n').length) }

internal fun styled(runs: List<GoreeMarkDocument.Run>): AnnotatedString = buildAnnotatedString {
    for (run in runs) withStyle(SpanStyle(
        fontWeight = if (run.bold) FontWeight.Bold else null,
        fontStyle = if (run.italic) FontStyle.Italic else null,
        textDecoration = if (run.strike) TextDecoration.LineThrough else null,
        fontFamily = if (run.code) FontFamily.Monospace else null
    )) { append(run.text) }
}

@Composable
private fun Title(text: String) {
    if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

/** Groups a title with its content using space only. */
@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { Title(title); content() }
}

/** A colored rule marks an aside. The written label carries the same meaning without color. */
@Composable
private fun Aside(label: String, color: Color, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().drawBehind { drawRect(color, size = Size(3.dp.toPx(), size.height)) }.padding(start = 14.dp, top = 2.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = color, modifier = Modifier.semantics { heading() })
        content()
    }
}

/** A grid when every column has room, otherwise each value labeled with its column. */
@Composable
private fun TableRowView(entry: TableRow, wide: Boolean) {
    val table = entry.table
    val header = entry.row == HEADER
    val cells = if (header) table.headers else table.rows[entry.row]
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = if (header) 8.dp else 0.dp, bottom = if (entry.row == table.rows.lastIndex) 8.dp else 0.dp)) {
        if (header && table.title.isNotEmpty()) Box(Modifier.padding(bottom = 8.dp)) { Title(table.title) }
        if (wide) {
            Row(if (header) Modifier.fillMaxWidth().background(scheme.primaryContainer) else Modifier.fillMaxWidth()) {
                cells.forEachIndexed { index, cell ->
                    Text(
                        styled(cell.runs), style = MaterialTheme.typography.bodyMedium,
                        color = if (header) scheme.onPrimaryContainer else scheme.onSurface,
                        fontWeight = if (header) FontWeight.Bold else null,
                        textAlign = when (table.align[index]) {
                            GoreeMarkDocument.Align.Right -> TextAlign.End
                            GoreeMarkDocument.Align.Center -> TextAlign.Center
                            else -> TextAlign.Start
                        },
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 7.dp).semantics { contentDescription = spoken(table, index, cell, header) }
                    )
                }
            }
            HorizontalDivider(color = scheme.outlineVariant)
        } else if (!header || table.rows.isEmpty()) {
            Column(Modifier.padding(vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                cells.forEachIndexed { index, cell ->
                    val label = table.headers[index].text
                    Text(
                        buildAnnotatedString {
                            if (!header && label.isNotEmpty()) withStyle(SpanStyle(color = scheme.onSurfaceVariant)) { append("$label: ") }
                            append(styled(cell.runs))
                        },
                        style = MaterialTheme.typography.bodyMedium, fontWeight = if (header) FontWeight.Bold else null,
                        modifier = Modifier.semantics { contentDescription = spoken(table, index, cell, header) }
                    )
                }
            }
            HorizontalDivider(color = scheme.outlineVariant)
        }
    }
}

/** Every value is announced with its column, in both layouts. */
private fun spoken(table: GoreeMarkDocument.Table, column: Int, cell: GoreeMarkDocument.Cell, header: Boolean): String {
    val label = table.headers[column].text
    return when {
        header -> "Column " + cell.text.ifEmpty { "${column + 1}" }
        label.isEmpty() -> cell.text.ifEmpty { "Empty" }
        else -> label + ": " + cell.text.ifEmpty { "empty" }
    }
}

@Composable
private fun BlockView(block: GoreeMarkDocument.Block) {
    when (block) {
        is GoreeMarkDocument.Text -> when (block.kind) {
            "heading" -> Text(styled(block.runs), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            // The flat tint shows where code starts and ends, including its spaces.
            "code" -> Text(block.text.trimEnd('\n'), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp))
            "text" -> Text(styled(block.runs), style = MaterialTheme.typography.bodyLarge)
            else -> Aside(block.kind.replaceFirstChar { it.uppercase() }, when (block.kind) {
                "warning" -> GoreeCloudTheme.colors.warning
                "tip" -> GoreeCloudTheme.colors.positive
                "note" -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }) { Text(trimmed(block.runs), style = MaterialTheme.typography.bodyLarge) }
        }
        GoreeMarkDocument.Rule -> HorizontalDivider()
        is GoreeMarkDocument.Form -> Section(block.title) { Text("Interactive form. Not available in this Android preview.", style = MaterialTheme.typography.bodyMedium) }
        is GoreeMarkDocument.Table -> error("Table rows are separate entries.")
        is GoreeMarkDocument.Chart -> Section(block.title) {
            val largest = maxOf(1L, block.bars.maxOfOrNull { it.value } ?: 1L)
            for (bar in block.bars) Measure(bar.label + ": " + bar.value, bar.value, largest)
        }
        is GoreeMarkDocument.Progress -> Section(block.title) { Measure("${block.value} of ${block.max}", block.value, block.max) }
        is GoreeMarkDocument.Quiz -> Section(block.title) {
            var revealed by rememberSaveable { mutableStateOf(false) }
            block.choices.forEachIndexed { index, choice -> Text("${index + 1}. $choice", style = MaterialTheme.typography.bodyMedium) }
            TextButton(onClick = { revealed = !revealed }, contentPadding = PaddingValues(end = 12.dp)) { Text(if (revealed) "Hide answer" else "Show answer") }
            if (revealed) {
                Text("Answer: " + block.choices[block.answer], style = MaterialTheme.typography.bodyMedium)
                if (block.explanation.isNotEmpty()) Text(block.explanation, style = MaterialTheme.typography.bodyMedium)
            }
        }
        is GoreeMarkDocument.Layout -> Section(block.title) {
            for (panel in block.panels) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (panel.title.isNotEmpty()) Text(panel.title, style = MaterialTheme.typography.titleSmall)
                for (paragraph in panel.paragraphs) Text(paragraph, style = MaterialTheme.typography.bodyMedium)
            }
        }
        is GoreeMarkDocument.Picture -> Section("") {
            Text("Image: " + block.alt, style = MaterialTheme.typography.bodyMedium)
            if (block.caption.isNotEmpty()) Text(block.caption, style = MaterialTheme.typography.bodySmall)
        }
        is GoreeMarkDocument.Calculation -> Section(block.title) { for (value in block.values) Text(value, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun Measure(label: String, value: Long, max: Long) {
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = label }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        LinearProgressIndicator(progress = { value.toFloat() / max }, modifier = Modifier.fillMaxWidth())
    }
}
