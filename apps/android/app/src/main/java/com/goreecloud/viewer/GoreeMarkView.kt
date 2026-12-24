// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
    BoxWithConstraints(modifier.windowInsetsPadding(sides), Alignment.TopCenter) {
        val column = 96.dp * LocalDensity.current.fontScale
        val width = minOf(maxWidth, 728.dp)
        val room = width - 48.dp
        val foot = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 32.dp
        SelectionContainer {
            LazyColumn(Modifier.width(width).fillMaxHeight(), contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = foot)) {
                itemsIndexed(entries, key = { index, _ -> index }) { _, entry ->
                    when (entry) {
                        is Whole -> Box(Modifier.fillMaxWidth().padding(vertical = 8.dp)) { BlockView(entry.block) }
                        is TableRow -> TableRowView(entry, wide = room >= column * entry.table.headers.size)
                    }
                }
            }
        }
        BottomFade(MaterialTheme.colorScheme.background, 24.dp)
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

/** The engine writes a checklist line as "• [x] words" or "• [ ] words". Null for any other line. */
internal fun ticked(text: String): Boolean? = when {
    text.startsWith("• [x] ", ignoreCase = true) -> true
    text.startsWith("• [ ] ") -> false
    else -> null
}
private const val TICK_MARK = 6

@Composable
private fun Title(text: String) {
    if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
}

/** Groups a title with its content using space only. */
@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) { Title(title); content() }
}

/** A soft field marks an aside. The written label carries the same meaning without color. */
@Composable
private fun Aside(label: String, ground: Color, ink: Color, text: AnnotatedString) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(ground).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = ink, modifier = Modifier.semantics { heading() })
        Text(text, style = MaterialTheme.typography.bodyLarge, color = ink)
    }
}

/** A line of a checklist, for reading only. */
@Composable
private fun CheckLine(done: Boolean, text: AnnotatedString) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { stateDescription = if (done) "Done" else "Not done" }, Arrangement.spacedBy(14.dp)) {
        val shape = RoundedCornerShape(8.dp)
        // Centered on the first line, also with large text.
        val line = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() }
        Box(Modifier.padding(top = ((line - 24.dp) / 2).coerceAtLeast(0.dp)).size(24.dp).clip(shape).then(if (done) Modifier.background(scheme.primary) else Modifier.border(2.dp, scheme.outline, shape)),
            Alignment.Center) {
            if (done) Icon(Icons.tick, null, Modifier.size(18.dp), tint = scheme.onPrimary)
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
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
        if (header && table.title.isNotEmpty()) Title(table.title)
        if (wide) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                cells.forEachIndexed { index, cell ->
                    Text(
                        styled(cell.runs), style = if (header) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyLarge,
                        color = if (header) scheme.onSurfaceVariant else scheme.onSurface,
                        textAlign = when (table.align[index]) {
                            GoreeMarkDocument.Align.Right -> TextAlign.End
                            GoreeMarkDocument.Align.Center -> TextAlign.Center
                            else -> TextAlign.Start
                        },
                        modifier = Modifier.weight(1f).padding(vertical = if (header) 10.dp else 7.dp).semantics { contentDescription = spoken(table, index, cell, header) }
                    )
                }
            }
            HorizontalDivider(color = scheme.outlineVariant)
        } else if (!header || table.rows.isEmpty()) {
            Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                cells.forEachIndexed { index, cell ->
                    val label = table.headers[index].text
                    Text(
                        buildAnnotatedString {
                            if (!header && label.isNotEmpty()) withStyle(SpanStyle(color = scheme.onSurfaceVariant)) { append("$label: ") }
                            append(styled(cell.runs))
                        },
                        style = MaterialTheme.typography.bodyLarge, fontWeight = if (header) FontWeight.Bold else null,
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
    val scheme = MaterialTheme.colorScheme
    val body = MaterialTheme.typography.bodyLarge
    when (block) {
        is GoreeMarkDocument.Text -> when (block.kind) {
            "heading" -> Text(styled(block.runs), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 10.dp).semantics { heading() })
            // The flat tint shows where code starts and ends, including its spaces.
            "code" -> Text(block.text.trimEnd('\n'), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(scheme.surfaceContainer).padding(18.dp))
            "text" -> ticked(block.text)?.let { CheckLine(it, styled(block.runs).run { subSequence(TICK_MARK, length) }) } ?: Text(styled(block.runs), style = body)
            "warning" -> Aside("Warning", look.warning, look.onWarning, trimmed(block.runs))
            "tip" -> Aside("Tip", look.tip, look.onTip, trimmed(block.runs))
            "note" -> Aside("Note", scheme.primaryContainer, scheme.onPrimaryContainer, trimmed(block.runs))
            else -> Aside(block.kind.replaceFirstChar { it.uppercase() }, scheme.surfaceVariant, scheme.onSurface, trimmed(block.runs))
        }
        GoreeMarkDocument.Rule -> HorizontalDivider(color = scheme.outlineVariant)
        is GoreeMarkDocument.Form -> Section(block.title) { Text("Interactive form. Not available in this Android preview.", style = body) }
        is GoreeMarkDocument.Table -> error("Table rows are separate entries.")
        is GoreeMarkDocument.Chart -> Section(block.title) {
            val largest = maxOf(1L, block.bars.maxOfOrNull { it.value } ?: 1L)
            for (bar in block.bars) Measure(bar.label + ": " + bar.value, bar.value, largest)
        }
        is GoreeMarkDocument.Progress -> Section(block.title) { Measure("${block.value} of ${block.max}", block.value, block.max) }
        is GoreeMarkDocument.Quiz -> Section(block.title) {
            var revealed by rememberSaveable { mutableStateOf(false) }
            block.choices.forEachIndexed { index, choice -> Text("${index + 1}. $choice", style = body) }
            FilledTonalButton(onClick = { revealed = !revealed }, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (revealed) "Hide answer" else "Show answer") }
            if (revealed) {
                Text("Answer: " + block.choices[block.answer], style = body, fontWeight = FontWeight.SemiBold)
                if (block.explanation.isNotEmpty()) Text(block.explanation, style = body)
            }
        }
        is GoreeMarkDocument.Layout -> Section(block.title) {
            for (panel in block.panels) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (panel.title.isNotEmpty()) Text(panel.title, style = MaterialTheme.typography.titleMedium)
                for (paragraph in panel.paragraphs) Text(paragraph, style = body)
            }
        }
        is GoreeMarkDocument.Picture -> Section("") {
            Text("Image: " + block.alt, style = body)
            if (block.caption.isNotEmpty()) Text(block.caption, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        is GoreeMarkDocument.Calculation -> Section(block.title) { for (value in block.values) Text(value, style = body) }
    }
}

@Composable
private fun Measure(label: String, value: Long, max: Long) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = label }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(scheme.surfaceVariant)) {
            Box(Modifier.fillMaxWidth((value.toFloat() / max).coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(scheme.primary))
        }
        Text(label, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}
