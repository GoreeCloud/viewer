// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.os.Bundle
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.goreecloud.ui.material3.GoreeCloudExpressiveTheme
import com.goreecloud.ui.material3.GoreeAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // Status bar icons follow the light or dark theme.
        setContent { GoreeCloudExpressiveTheme(accent = GoreeAccent.Iris, reduceMotion = true) { Reader() } }
    }
}
@Composable
private fun Reader() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var content by remember { mutableStateOf<String?>(null) }
    var goreeMark by remember { mutableStateOf<GoreeMarkDocument?>(null) }
    var status by remember { mutableStateOf("Open a local GoreeMark, text or PDF document.") }
    var loading by remember { mutableStateOf(false) }
    var pdfJob by remember { mutableStateOf<Job?>(null) }
    var query by remember { mutableStateOf("") }
    var pdf by remember { mutableStateOf<PdfPreview.Page?>(null) }
    var pdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var zoom by remember { mutableStateOf(1f) }
    var fitWidth by remember { mutableStateOf(false) }
    var focusMode by remember { mutableStateOf(false) }
    var trustDialog by remember { mutableStateOf(false) }
    var pageDialog by remember { mutableStateOf(false) }
    var pageInput by remember { mutableStateOf("") }
    var pagesOpen by remember { mutableStateOf(false) }
    var groupAnchor by remember { mutableStateOf(0) }
    var previews by remember { mutableStateOf<Map<Int, PdfPreview.Page>>(emptyMap()) }
    var previewFailed by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var scrollMode by remember { mutableStateOf(false) }
    var readingAnchor by remember { mutableStateOf(-1) }
    var readingStart by remember { mutableStateOf(0) }
    var visibleReadingPage by remember { mutableStateOf(0) }
    val readingListState = rememberLazyListState()
    var readingPages by remember { mutableStateOf<Map<Int, PdfPreview.Page>>(emptyMap()) }
    var readingFailed by remember { mutableStateOf<Set<Int>>(emptySet()) }
    fun exitScroll() {
        if (scrollMode && loading) pdfJob?.cancel()
        scrollMode = false
        readingAnchor = -1
        readingPages = emptyMap()
        readingFailed = emptySet()
    }
    fun closePages() {
        pagesOpen = false
        previews = emptyMap()
        previewFailed = emptySet()
    }
    fun loadReading(anchor: Int) {
        val bytes = pdfBytes ?: return
        val current = pdf ?: return
        if (loading || anchor !in 0 until current.total) return
        val window = PdfPreview.readingWindow(anchor, current.total)
        if (!scrollMode) {
            closePages()
            readingStart = anchor
            visibleReadingPage = anchor
            scrollMode = true
        }
        readingAnchor = anchor
        readingPages = readingPages.filterKeys { it in window }
        if (current.page in window && !current.sharp) readingPages = readingPages + (current.page to current)
        readingFailed = readingFailed.filter { it in window }.toSet()
        loading = true
        pdfJob = scope.launch {
            try {
                for (index in PdfPreview.readingOrder(anchor, current.total)) {
                    if (index in readingPages || index in readingFailed) continue
                    try {
                        val result = runInterruptible(Dispatchers.IO) { PdfPreview.render(context, bytes, index) }
                        if (result.total == current.total) readingPages = readingPages + (index to result)
                        else { result.bitmap.recycle(); readingFailed = readingFailed + index }
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { readingFailed = readingFailed + index }
                }
            } finally { loading = false; pdfJob = null }
        }
    }
    LaunchedEffect(scrollMode) {
        if (scrollMode) readingListState.scrollToItem(readingStart)
    }
    // Track the item nearest the viewport center; a fixed-height slot avoids layout jumps when pixels arrive.
    val centeredReadingPage by remember {
        derivedStateOf {
            val info = readingListState.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { kotlin.math.abs(it.offset + it.size / 2 - center) }?.index
        }
    }
    LaunchedEffect(scrollMode, centeredReadingPage, loading) {
        if (scrollMode) {
            val anchor = centeredReadingPage ?: return@LaunchedEffect
            visibleReadingPage = anchor
            if (!loading && anchor != readingAnchor) {
                delay(180)
                loadReading(anchor)
            }
        }
    }
    fun loadPages(anchor: Int) {
        val bytes = pdfBytes ?: return
        val current = pdf ?: return
        if (loading || anchor !in 0 until current.total) return
        val group = PdfPreview.pageGroup(anchor, current.total)
        groupAnchor = group.first
        previews = emptyMap()
        previewFailed = emptySet()
        pagesOpen = true
        loading = true
        pdfJob = scope.launch {
            try {
                for (index in group) {
                    try {
                        val result = runInterruptible(Dispatchers.IO) { PdfPreview.render(context, bytes, index, PdfPreview.THUMB_SIDE) }
                        if (result.total == current.total) previews = previews + (index to result)
                        else { result.bitmap.recycle(); previewFailed = previewFailed + index }
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { previewFailed = previewFailed + index }
                }
            } finally { loading = false; pdfJob = null }
        }
    }
    fun clearDocument() {
        exitScroll()
        closePages()
        focusMode = false; fitWidth = false
        content = null; goreeMark = null; pdf = null; pdfBytes = null; query = ""; zoom = 1f; pageDialog = false; pageInput = ""
        status = "Open a local text document or trusted PDF."
    }
    fun goTo(index: Int, side: Int = if (pdf?.sharp == true) PdfPreview.SHARP_SIDE else PdfPreview.MAX_SIDE) {
        val bytes = pdfBytes ?: return
        val current = pdf ?: return
        if (loading || index !in 0 until current.total || !PdfPreview.validSide(side) || side == PdfPreview.THUMB_SIDE ||
            (index == current.page && current.sharp == (side == PdfPreview.SHARP_SIDE))) return
        loading = true
        pdfJob = scope.launch {
            try {
                val result = runInterruptible(Dispatchers.IO) { PdfPreview.render(context, bytes, index, side) }
                if (result.total != current.total) { result.bitmap.recycle(); error("Page count changed.") }
                pdf = result
                status = "Read only · Local preview"
            } catch (e: CancellationException) { status = "Rendering canceled; previous page retained."; throw e }
            catch (_: Exception) { status = "Page render failed; previous page retained." }
            finally { loading = false; pdfJob = null }
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            clearDocument(); loading = true; status = "Opening trusted PDF…"
            pdfJob = scope.launch {
                try {
                    require(uri.scheme == "content")
                    val result = runInterruptible(Dispatchers.IO) {
                        val bytes = context.contentResolver.openInputStream(uri)?.use(PdfPreview::read)
                            ?: throw IllegalArgumentException("Could not open PDF.")
                        bytes to PdfPreview.render(context, bytes, 0)
                    }
                    pdfBytes = result.first; pdf = result.second
                    status = "Read only · Local preview"
                } catch (e: CancellationException) { status = "PDF opening canceled."; throw e }
                catch (_: Exception) { status = "Could not open PDF. Encrypted, malformed or oversized files are unsupported." }
                finally { loading = false; pdfJob = null }
            }
        }
    }
    if (trustDialog) AlertDialog(
        onDismissRequest = { trustDialog = false },
        title = { Text("Trusted PDF preview") },
        text = { Text("Development preview. Only open documents you created or trust. An isolated renderer is required, but hostile-document qualification is incomplete. PDFs up to 16 MiB; encrypted files unsupported.") },
        confirmButton = { TextButton(onClick = { trustDialog = false; pdfLauncher.launch(arrayOf("application/pdf")) }) { Text("Continue") } },
        dismissButton = { TextButton(onClick = { trustDialog = false }) { Text("Cancel") } }
    )
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            clearDocument(); loading = true; status = "Opening document…"
            scope.launch {
                try {
                    require(uri.scheme == "content") { "Only selected content files are supported." }
                    content = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use(TextPreview::decode)
                            ?: throw IllegalArgumentException("Could not open the document.")
                    }
                    status = "Read only · Local preview"
                } catch (e: CancellationException) { throw e }
                catch (e: IllegalArgumentException) { status = e.message ?: "Unsupported document." }
                catch (_: Exception) { status = "Could not read the selected document." }
                finally { loading = false }
            }
        }
    }
    val goreeMarkLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            clearDocument(); loading = true; status = "Opening GoreeMark document…"
            scope.launch {
                try {
                    require(uri.scheme == "content") { "Only selected content files are supported." }
                    goreeMark = runInterruptible(Dispatchers.IO) {
                        val source = context.contentResolver.openInputStream(uri)?.use(GoreeMarkDocument::read)
                            ?: throw IllegalArgumentException("Could not open the document.")
                        GoreeMarkDocument.decode(IsolatedGoreeMarkClient.preview(context, source).bytes)
                    }
                } catch (e: CancellationException) { throw e }
                catch (e: IllegalArgumentException) { status = e.message ?: "Unsupported document." }
                catch (_: Exception) { status = "GoreeMark viewing is unavailable on this device or build." }
                finally { loading = false }
            }
        }
    }
    val text = content
    val marked = goreeMark
    val pdfPage = pdf
    BackHandler(enabled = scrollMode || (focusMode && !pageDialog && !pagesOpen)) {
        if (scrollMode) exitScroll() else focusMode = false
    }
    if (pageDialog && pdfPage != null) {
        val target = PdfPreview.pageIndex(pageInput, pdfPage.total)
        AlertDialog(
            onDismissRequest = { pageDialog = false },
            title = { Text("Go to page") },
            text = {
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { if (it.length <= 5 && it.all { c -> c in '0'..'9' }) pageInput = it },
                    singleLine = true,
                    label = { Text("Page 1–${pdfPage.total}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = pageInput.isNotEmpty() && target == null
                )
            },
            confirmButton = {
                TextButton(onClick = { if (target != null) { pageDialog = false; goTo(target) } }, enabled = target != null && !loading) { Text("Go") }
            },
            dismissButton = { TextButton(onClick = { pageDialog = false }) { Text("Cancel") } }
        )
    }
    if (pagesOpen && pdfPage != null) {
        val group = PdfPreview.pageGroup(groupAnchor, pdfPage.total)
        AlertDialog(
            onDismissRequest = { if (!loading) closePages() },
            title = { Text("Pages · ${group.first + 1}–${group.last + 1} of ${pdfPage.total}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { loadPages(group.first - 1) }, enabled = !loading && group.first > 0) { Text("Previous") }
                        TextButton(onClick = { loadPages(pdfPage.page) }, enabled = !loading) { Text("Current") }
                        TextButton(onClick = { loadPages(group.last + 1) }, enabled = !loading && group.last + 1 < pdfPage.total) { Text("Next") }
                    }
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(group.toList(), key = { it }) { index ->
                            val thumb = previews[index]
                            val selected = index == pdfPage.page
                            OutlinedCard(
                                onClick = { closePages(); goTo(index) }, enabled = !loading,
                                modifier = Modifier.fillMaxWidth(),
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Surface(Modifier.size(72.dp, 96.dp), shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer) {
                                        if (thumb != null) Image(thumb.bitmap.asImageBitmap(), contentDescription = "Preview of page ${index + 1}", contentScale = ContentScale.Fit)
                                        else Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                            Text(if (index in previewFailed) "Unavailable" else if (loading) "Loading" else "Not loaded", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    Column(Modifier.weight(1f).padding(top = 8.dp)) {
                                        Text("Page ${index + 1}", style = MaterialTheme.typography.titleMedium)
                                        if (selected) Text("Current page", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { if (loading) pdfJob?.cancel() else closePages() }) { Text(if (loading) "Cancel loading" else "Done") }
            }
        )
    }
    val match = if (text != null && query.isNotEmpty()) text.indexOf(query) else -1
    val highlight = MaterialTheme.colorScheme.primaryContainer
    val annotated = remember(text, query, match, highlight) {
        if (text == null) AnnotatedString("") else buildAnnotatedString {
            if (match < 0) append(text) else {
                append(text.substring(0, match))
                withStyle(SpanStyle(background = highlight)) { append(text.substring(match, match + query.length)) }
                append(text.substring(match + query.length))
            }
        }
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(if (focusMode) 4.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(if (focusMode) 4.dp else 12.dp)) {
            if (!focusMode) Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Viewer", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(8.dp))
                    if (pdfJob != null && loading) TextButton(onClick = { pdfJob?.cancel() }) { Text("Cancel") }
                    if (text != null || marked != null || pdfPage != null) OutlinedButton(onClick = { clearDocument() }, enabled = !loading) { Text("Close") }
                }
            }
            if (!focusMode) Button(onClick = { goreeMarkLauncher.launch(arrayOf("text/*", "application/octet-stream")) }, enabled = !loading, modifier = Modifier.fillMaxWidth()) { Text("Open GoreeMark") }
            if (!focusMode) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { launcher.launch(arrayOf("text/*", "application/octet-stream")) }, enabled = !loading, modifier = Modifier.weight(1f)) { Text("Open text") }
                OutlinedButton(onClick = { trustDialog = true }, enabled = !loading, modifier = Modifier.weight(1f)) { Text("Open PDF") }
            }
            Surface(modifier = Modifier.weight(1f).fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                if (pdfPage != null && scrollMode) {
                    BoxWithConstraints(Modifier.fillMaxSize().padding(8.dp)) {
                        val slotHeight = maxOf(200.dp, maxHeight * .94f)
                        LazyColumn(Modifier.fillMaxSize(), state = readingListState,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            items(pdfPage.total, key = { it }) { index ->
                                val raster = readingPages[index]
                                Column(Modifier.fillMaxWidth().height(slotHeight), horizontalAlignment = Alignment.CenterHorizontally) {
                                    TextButton(onClick = {
                                        if (raster != null) { pdf = raster; exitScroll(); status = "Read only · Local preview" }
                                        else { exitScroll(); goTo(index, PdfPreview.MAX_SIDE) }
                                    }, enabled = !loading) { Text("Page ${index + 1} · Open single") }
                                    if (raster != null) {
                                        Image(raster.bitmap.asImageBitmap(), contentDescription = "PDF page ${index + 1}",
                                            modifier = Modifier.fillMaxWidth().weight(1f), contentScale = ContentScale.Fit)
                                    } else Surface(Modifier.fillMaxWidth().weight(1f), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text(if (index in readingFailed) "Page unavailable" else "Loading when visible…")
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else if (pdfPage != null) key(pdfPage.page) {
                    BoxWithConstraints(Modifier.fillMaxSize().padding(if (focusMode) 2.dp else 8.dp)) {
                        val density = LocalDensity.current
                        val size = ReadingLayout.page(
                            constraints.maxWidth.coerceAtLeast(1).toFloat(),
                            constraints.maxHeight.coerceAtLeast(1).toFloat(),
                            pdfPage.bitmap.width, pdfPage.bitmap.height, fitWidth, zoom
                        )
                        val w = with(density) { size.width.toDp() }
                        val h = with(density) { size.height.toDp() }
                        val contentWidth = maxOf(maxWidth, w)
                        val contentHeight = maxOf(maxHeight, h)
                        key(fitWidth, zoom, focusMode) {
                            Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState())) {
                                Box(Modifier.size(contentWidth, contentHeight), contentAlignment = Alignment.Center) {
                                    Image(pdfPage.bitmap.asImageBitmap(), contentDescription = "PDF page ${pdfPage.page + 1} of ${pdfPage.total}",
                                        modifier = Modifier.size(w, h), contentScale = ContentScale.Fit)
                                }
                            }
                        }
                    }
                } else if (marked != null) Column(Modifier.fillMaxSize()) {
                    Text(marked.trust + " · Read only", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
                    GoreeMarkView(marked, Modifier.weight(1f))
                } else if (text != null) SelectionContainer {
                    Text(annotated, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        style = MaterialTheme.typography.bodyLarge)
                } else Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Read without distractions", style = MaterialTheme.typography.headlineSmall)
                    Text(status)
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("GoreeMark, text and trusted PDF preview · More formats planned", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (pdfPage != null && scrollMode) Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Page ${visibleReadingPage + 1} of ${pdfPage.total}", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { scope.launch { readingListState.scrollToItem(visibleReadingPage - 1) } }, enabled = visibleReadingPage > 0) { Text("Previous") }
                        TextButton(onClick = {
                            val target = visibleReadingPage
                            val raster = readingPages[target]
                            if (raster != null) { pdf = raster; exitScroll() }
                            else { exitScroll(); goTo(target, PdfPreview.MAX_SIDE) }
                        }, enabled = !loading) { Text("Single") }
                        TextButton(onClick = { scope.launch { readingListState.scrollToItem(visibleReadingPage + 1) } }, enabled = visibleReadingPage + 1 < pdfPage.total) { Text("Next") }
                        TextButton(onClick = { exitScroll() }) { Text("Exit") }
                    }
                    if (loading) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        TextButton(onClick = { pdfJob?.cancel() }) { Text("Cancel loading") }
                    } else if (visibleReadingPage !in readingPages) {
                        TextButton(onClick = {
                            readingFailed = readingFailed - visibleReadingPage
                            loadReading(visibleReadingPage)
                        }) { Text("Retry page") }
                    }
                }
            } else if (pdfPage != null) Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().padding(if (focusMode) 4.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(if (focusMode) 2.dp else 6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        OutlinedButton(onClick = { goTo(pdfPage.page - 1) }, enabled = !loading && pdfPage.page > 0) { Text("Previous") }
                        TextButton(onClick = { pageInput = (pdfPage.page + 1).toString(); pageDialog = true }, enabled = !loading) { Text("${pdfPage.page + 1} / ${pdfPage.total}") }
                        OutlinedButton(onClick = { goTo(pdfPage.page + 1) }, enabled = !loading && pdfPage.page + 1 < pdfPage.total) { Text("Next") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { zoom = (zoom - .25f).coerceAtLeast(1f) }, enabled = zoom > 1f) { Text("Zoom out") }
                        Text("${(zoom * 100).toInt()}%", modifier = Modifier.padding(top = 10.dp))
                        TextButton(onClick = { zoom = (zoom + .25f).coerceAtMost(2f) }, enabled = zoom < 2f) { Text("Zoom in") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        if (!focusMode) TextButton(onClick = { loadPages(pdfPage.page) }, enabled = !loading) { Text("Pages") }
                        TextButton(onClick = { fitWidth = !fitWidth; zoom = 1f }) { Text(if (fitWidth) "Fit page" else "Fit width") }
                        if (zoom != 1f) TextButton(onClick = { zoom = 1f }) { Text("Reset") }
                        TextButton(onClick = { focusMode = !focusMode }, enabled = focusMode || !loading) { Text(if (focusMode) "Exit focus" else "Focus") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        if (!focusMode) TextButton(onClick = { loadReading(pdfPage.page) }, enabled = !loading) { Text("Scroll pages") }
                        OutlinedButton(onClick = {
                            goTo(pdfPage.page, if (pdfPage.sharp) PdfPreview.MAX_SIDE else PdfPreview.SHARP_SIDE)
                        }, enabled = !loading) { Text(if (pdfPage.sharp) "Sharp · 2400" else "Standard · 1600") }
                    }
                    Text(if (fitWidth) "Fit width · display zoom" else "Fit page · display zoom", style = MaterialTheme.typography.labelSmall)
                    if (loading) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (focusMode) TextButton(onClick = { pdfJob?.cancel() }) { Text("Cancel rendering") }
                    }
                    if (!focusMode || loading || status != "Read only · Local preview") Text(status, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (text != null) Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(query, { query = it }, label = { Text("Find exact text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text(if (query.isEmpty()) status else if (match >= 0) "First match highlighted" else "No match", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
