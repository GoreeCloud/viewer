// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** Native, read-only presentation in document order. */
@Composable
internal fun GoreeMarkView(document: GoreeMarkDocument, modifier: Modifier = Modifier) {
    SelectionContainer(modifier) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            itemsIndexed(document.blocks, key = { index, _ -> index }) { _, block -> BlockView(block) }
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

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Title(title); content() }
    }
}

@Composable
private fun BlockView(block: GoreeMarkDocument.Block) {
    when (block) {
        is GoreeMarkDocument.Text -> when (block.kind) {
            "heading" -> Text(styled(block.runs), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            "code" -> Section("") { Text(block.text.trimEnd('\n'), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium) }
            "text" -> Text(styled(block.runs), style = MaterialTheme.typography.bodyLarge)
            else -> Section(block.kind.replaceFirstChar { it.uppercase() }) { Text(trimmed(block.runs), style = MaterialTheme.typography.bodyLarge) }
        }
        GoreeMarkDocument.Rule -> HorizontalDivider()
        is GoreeMarkDocument.Form -> Section(block.title) { Text("Interactive form. Not available in this Android preview.", style = MaterialTheme.typography.bodyMedium) }
        is GoreeMarkDocument.Table -> Section(block.title) {
            block.rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider()
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    row.forEachIndexed { cell, value -> Text(block.headers[cell] + ": " + value, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
        is GoreeMarkDocument.Chart -> Section(block.title) {
            val largest = maxOf(1L, block.bars.maxOfOrNull { it.value } ?: 1L)
            for (bar in block.bars) Measure(bar.label + ": " + bar.value, bar.value, largest)
        }
        is GoreeMarkDocument.Progress -> Section(block.title) { Measure("${block.value} of ${block.max}", block.value, block.max) }
        is GoreeMarkDocument.Quiz -> Section(block.title) {
            var revealed by rememberSaveable { mutableStateOf(false) }
            block.choices.forEachIndexed { index, choice -> Text("${index + 1}. $choice", style = MaterialTheme.typography.bodyMedium) }
            TextButton(onClick = { revealed = !revealed }) { Text(if (revealed) "Hide answer" else "Show answer") }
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
