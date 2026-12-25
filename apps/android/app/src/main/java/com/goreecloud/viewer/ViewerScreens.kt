// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class Format(val title: String, val detail: String, val file: String) {
    GoreeMark("GoreeMark", "Files up to 256 KB", "GoreeMark file"),
    Text("Text", "Plain text up to 2 MB", "text file"),
    Pdf("PDF", "Files you trust, up to 16 MB", "PDF")
}

// ---- The indigo page ----

@Composable
internal fun HomeScreen(onOpen: (Format) -> Unit) = IndigoPage("What are you reading?") {
    for (format in Format.entries) PageLine(format.title, format.detail, lit = format == Format.entries.first()) { onOpen(format) }
}

@Composable
internal fun TrustScreen(onChoose: () -> Unit, onBack: () -> Unit) = IndigoPage("Only open PDFs you trust",
    "Viewer reads them in a closed-off space, but it hasn’t been fully tested against harmful files yet. PDFs with a password won’t open.",
    corner = 250.dp, foot = false) {
    PageLine("Choose a PDF", lit = true, onClick = onChoose)
    PageLine("Not now", onClick = onBack)
}

@Composable
internal fun OpeningScreen(format: Format, onCancel: () -> Unit) = IndigoPage("Opening your ${format.file}") {
    PageLine(format.title, if (format == Format.Pdf) "Reading the first page" else "Checking the file", lit = true, working = true)
    PageLine("Cancel", onClick = onCancel)
}

@Composable
internal fun ProblemScreen(format: Format, reason: String, onOpen: (Format) -> Unit) = IndigoPage("That ${format.file} won’t open", reason) {
    PageLine("Try another " + if (format == Format.Text) "text" else format.title, lit = true) { onOpen(format) }
    for (other in Format.entries) if (other != format) PageLine(other.title) { onOpen(other) }
}

/** The icon's page as a screen. What you can press lies in the middle, and the corner is turned at the bottom. */
@Composable
private fun IndigoPage(title: String, detail: String? = null, corner: Dp = 176.dp, foot: Boolean = true, lines: @Composable ColumnScope.() -> Unit) {
    val colors = look
    SystemIcons(colors.home)
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.home)) {
        val room = ((maxHeight - 660.dp) / 2).coerceIn(28.dp, 92.dp)
        val height = maxHeight
        // Text and artwork share one column, so large text pushes the corner down instead of running over it.
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = height), Arrangement.SpaceBetween) {
            Column(Modifier.windowInsetsPadding(sides).statusBarsPadding().padding(top = 20.dp).widthIn(max = 600.dp)) {
                Text(title, color = colors.onHome, style = when {
                    largeText -> MaterialTheme.typography.headlineLarge
                    title.length < 22 -> MaterialTheme.typography.displayMedium
                    else -> MaterialTheme.typography.displaySmall
                }, modifier = Modifier.padding(horizontal = 40.dp).semantics { heading(); liveRegion = LiveRegionMode.Polite })
                if (detail != null) Text(detail, color = colors.onHome, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 40.dp, end = 40.dp, top = 10.dp))
                Spacer(Modifier.height(if (detail == null) room else room * 0.75f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = lines)
            }
            Row(Modifier.fillMaxWidth().padding(top = 24.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
                Box(Modifier.weight(1f).windowInsetsPadding(sides).navigationBarsPadding().padding(start = 40.dp, end = 16.dp, bottom = 20.dp)) {
                    val device = if (LocalConfiguration.current.smallestScreenWidthDp >= 600) "tablet" else "phone"
                    if (foot) Text("Read only. Files stay on this $device.", color = colors.onHome, style = MaterialTheme.typography.bodyMedium)
                }
                TurnedCorner(corner)
            }
        }
    }
}

/** One line of the page. The lit one is the main action. */
@Composable
private fun PageLine(label: String, detail: String? = null, lit: Boolean = false, working: Boolean = false, onClick: (() -> Unit)? = null) {
    val colors = look
    Row(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth().heightIn(min = if (detail != null) 104.dp else 80.dp)
            .clip(RoundedCornerShape(52.dp)).background(if (lit) colors.lit else Color.Transparent)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier.semantics(mergeDescendants = true) {})
            .padding(horizontal = 28.dp, vertical = 12.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            // A long name gets smaller before it would break inside a word.
            Text(label, color = if (lit) colors.onLit else colors.onHome, style = MaterialTheme.typography.headlineLarge,
                maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 32.sp))
            if (detail != null) Text(detail, color = if (lit) colors.onLitSoft else colors.onHome, style = MaterialTheme.typography.bodyMedium)
        }
        if (working) WorkingBar(colors.onLitTrack, colors.onLitAccent, "Working")
        else if (lit) Icon(Icons.go, null, Modifier.size(28.dp), tint = colors.onLitAccent)
    }
}

// ---- Documents ----

/** The name of the open document, what it is, and the way out. */
@Composable
internal fun DocumentBar(name: String, detail: String, closeLabel: String = "Close the document", onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(scheme.background).windowInsetsPadding(sides).statusBarsPadding()
        .padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name.ifEmpty { "Document" }, style = MaterialTheme.typography.titleLarge, color = scheme.onBackground, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        RoundButton(Icons.close, closeLabel, size = 48.dp, onClick = onClose)
    }
}

/** Plain text with exact search. The first match is marked and brought into view. */
@Composable
internal fun TextReader(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val field = remember(text) { TextFieldState() }
    val query = field.text.toString()
    var layout by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
    val match = remember(text, query) { if (query.isEmpty()) -1 else text.indexOf(query) }
    val scroll = rememberScrollState()
    LaunchedEffect(match, layout) {
        val lines = layout
        if (match >= 0 && lines != null) scroll.animateScrollTo((lines.getLineTop(lines.getLineForOffset(match)) - scroll.viewportSize / 4).toInt().coerceAtLeast(0))
    }
    Box(modifier.imePadding()) {
        SelectionContainer {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).windowInsetsPadding(sides).navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = if (largeText) 148.dp else 120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface, onTextLayout = { layout = it },
                    modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().drawBehind {
                        layout?.let { if (match >= 0) pill(it, match, match + query.length, scheme.primaryContainer) }
                    })
            }
        }
        BottomFade(scheme.background, 96.dp)
        FindBar(field, if (query.isEmpty()) null else if (match >= 0) "First match" else "No match",
            Modifier.align(Alignment.BottomCenter))
    }
}

/** A rounded mark behind the found words, on every line they take. */
private fun DrawScope.pill(layout: TextLayoutResult, from: Int, to: Int, color: Color) {
    val out = 3.dp.toPx(); val inset = 1.dp.toPx()
    for (line in layout.getLineForOffset(from)..layout.getLineForOffset(to - 1)) {
        val start = maxOf(from, layout.getLineStart(line))
        val end = minOf(to, layout.getLineEnd(line, visibleEnd = true))
        if (end <= start) continue
        val a = layout.getBoundingBox(start); val b = layout.getBoundingBox(end - 1)
        val left = minOf(a.left, b.left) - out; val right = maxOf(a.right, b.right) + out
        val top = layout.getLineTop(line) + inset; val height = layout.getLineBottom(line) - inset - top
        drawRoundRect(color, Offset(left, top), Size(right - left, height), CornerRadius(height / 2))
    }
}

@Composable
private fun FindBar(field: TextFieldState, result: String?, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val answer: @Composable () -> Unit = {
        if (result != null) Text(result, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
            maxLines = 1, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    FloatingBar(modifier.windowInsetsPadding(sides).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 12.dp).widthIn(max = 560.dp).fillMaxWidth()) {
        Row(Modifier.heightIn(min = 64.dp).padding(start = 22.dp, end = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Icon(Icons.find, null, Modifier.size(24.dp), tint = scheme.primary)
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                BasicTextField(field, Modifier.fillMaxWidth().semantics { contentDescription = "Find exact text" }, lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = MaterialTheme.typography.titleMedium.copy(color = scheme.onSurface), cursorBrush = SolidColor(scheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), onKeyboardAction = { focus.clearFocus() },
                    decorator = { words ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (field.text.isEmpty()) Text("Find exact text", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1)
                            words()
                        }
                    })
                if (largeText) answer()
            }
            if (!largeText) answer()
            if (field.text.isNotEmpty()) RoundButton(Icons.close, "Clear the search", size = 48.dp, glyph = 20.dp) { field.clearText() } else Spacer(Modifier.width(6.dp))
        }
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
