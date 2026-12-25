// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Each screen sets the system icons for its own background. The helper of the activity library is not used:
        // it goes back to its own choice every time the device turns.
        WindowCompat.enableEdgeToEdge(window)
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        setContent { ViewerTheme { Reader() } }
    }
}

private class Problem(val format: Format, val reason: String)

/** Room for the floating bar below a page. */
private val BAR = 88.dp

@Composable
private fun Reader() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var content by remember { mutableStateOf<String?>(null) }
    var goreeMark by remember { mutableStateOf<GoreeMarkDocument?>(null) }
    var name by remember { mutableStateOf("") }
    var trust by remember { mutableStateOf(false) }
    var opening by remember { mutableStateOf<Format?>(null) }
    var problem by remember { mutableStateOf<Problem?>(null) }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var pdf by remember { mutableStateOf<PdfPreview.Page?>(null) }
    var pdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    val pageZoom = remember { PageZoom() }
    var focusMode by remember { mutableStateOf(false) }
    var pageDialog by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf(false) }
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
        if (scrollMode && loading) job?.cancel()
        scrollMode = false
        readingAnchor = -1
        readingPages = emptyMap()
        readingFailed = emptySet()
    }
    fun closePages() {
        if (pagesOpen && loading) job?.cancel()
        pagesOpen = false
        previews = emptyMap()
        previewFailed = emptySet()
    }
    /** One page is read at a time. What is still being read is stopped before the next request. */
    fun next(block: () -> Unit) { scope.launch { job?.cancelAndJoin(); block() } }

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
        job = scope.launch {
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
            } finally { loading = false; job = null }
        }
    }
    LaunchedEffect(scrollMode) {
        if (scrollMode) readingListState.scrollToItem(readingStart)
    }
    // Track the page nearest the middle; equal slots avoid layout jumps when the pictures arrive.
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
        job = scope.launch {
            try {
                for (index in group) {
                    try {
                        val result = runInterruptible(Dispatchers.IO) { PdfPreview.render(context, bytes, index, PdfPreview.THUMB_SIDE) }
                        if (result.total == current.total) previews = previews + (index to result)
                        else { result.bitmap.recycle(); previewFailed = previewFailed + index }
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { previewFailed = previewFailed + index }
                }
            } finally { loading = false; job = null }
        }
    }
    fun clearDocument() {
        job?.cancel()
        exitScroll()
        closePages()
        focusMode = false; pageZoom.reset(); options = false
        content = null; goreeMark = null; pdf = null; pdfBytes = null; pageDialog = false
        trust = false; problem = null; message = ""; name = ""
    }
    fun show(page: PdfPreview.Page) {
        if (page.page != pdf?.page) pageZoom.toTop()
        pdf = page
    }
    fun goTo(index: Int, side: Int = if (pdf?.sharp == true) PdfPreview.SHARP_SIDE else PdfPreview.MAX_SIDE) {
        val bytes = pdfBytes ?: return
        val current = pdf ?: return
        if (loading || index !in 0 until current.total || !PdfPreview.validSide(side) || side == PdfPreview.THUMB_SIDE ||
            (index == current.page && current.sharp == (side == PdfPreview.SHARP_SIDE))) return
        loading = true
        message = ""
        job = scope.launch {
            try {
                val result = runInterruptible(Dispatchers.IO) { PdfPreview.render(context, bytes, index, side) }
                if (result.total != current.total) { result.bitmap.recycle(); error("Page count changed.") }
                show(result)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = "Page ${index + 1} can’t be shown. This is still page ${current.page + 1}." }
            finally { loading = false; job = null }
        }
    }

    /** Opens one chosen file. The page underneath changes only when the whole document could be read. */
    fun open(format: Format, uri: Uri?, read: (Uri) -> () -> Unit) {
        if (uri == null) return
        clearDocument()
        opening = format; loading = true
        job = scope.launch {
            try {
                val show = runInterruptible(Dispatchers.IO) {
                    require(uri.scheme == "content") { "Choose the file with the file picker." }
                    val title = documentName(context.contentResolver, uri)
                    val put = read(uri); { name = title; put() }
                }
                show()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { problem = Problem(format, reason(format, e)) }
            finally { opening = null; loading = false; job = null }
        }
    }
    fun stream(uri: Uri) = requireNotNull(context.contentResolver.openInputStream(uri)) { "It couldn’t be opened." }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { chosen ->
        open(Format.Pdf, chosen) { uri ->
            val bytes = stream(uri).use(PdfPreview::read)
            val first = PdfPreview.render(context, bytes, 0); { pdfBytes = bytes; pdf = first }
        }
    }
    val textPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { chosen ->
        open(Format.Text, chosen) { uri -> val text = stream(uri).use(TextPreview::decode); { content = text } }
    }
    val goreeMarkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { chosen ->
        open(Format.GoreeMark, chosen) { uri ->
            val source = stream(uri).use(GoreeMarkDocument::read)
            val document = GoreeMarkDocument.decode(IsolatedGoreeMarkClient.preview(context, source).bytes); { goreeMark = document }
        }
    }
    fun choose(format: Format) {
        when (format) {
            Format.GoreeMark -> goreeMarkPicker.launch(arrayOf("text/*", "application/octet-stream"))
            Format.Text -> textPicker.launch(arrayOf("text/*", "application/octet-stream"))
            Format.Pdf -> { problem = null; trust = true }
        }
    }

    val text = content
    val marked = goreeMark
    val page = pdf
    val failed = problem
    val busy = opening
    // Reading a page is quick. Say so only when it is not, so the bar does not flicker.
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(loading) { slow = false; if (loading) { delay(400); slow = true } }

    BackHandler(busy != null || trust || failed != null || text != null || marked != null || page != null) {
        when {
            pagesOpen -> closePages()
            focusMode -> focusMode = false
            scrollMode -> exitScroll()
            else -> clearDocument()
        }
    }
    when {
        busy != null -> OpeningScreen(busy) { job?.cancel() }
        trust -> TrustScreen({ pdfPicker.launch(arrayOf("application/pdf")) }) { trust = false }
        failed != null -> ProblemScreen(failed.format, failed.reason, ::choose)
        text != null -> Document(name, "Text, read only", MaterialTheme.colorScheme.background, ::clearDocument) { TextReader(text, Modifier.fillMaxSize()) }
        // The engine's own words say how far the source can be trusted.
        marked != null -> Document(name, "Read only. " + marked.trust, MaterialTheme.colorScheme.background, ::clearDocument) { GoreeMarkView(marked, Modifier.fillMaxSize()) }
        page != null && pagesOpen -> {
            SystemIcons(MaterialTheme.colorScheme.background)
            PagesScreen(name, page.total, page.page, PdfPreview.pageGroup(groupAnchor, page.total), previews, previewFailed,
                onGroup = { anchor -> next { loadPages(anchor) } }, onOpen = { index -> closePages(); next { goTo(index) } }, onClose = ::closePages)
        }
        page != null -> Document(name, "PDF, read only", look.desk, ::clearDocument, bar = !focusMode) {
            val barRoom = BAR + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            if (scrollMode) ReadingList(page, readingPages, readingFailed, readingListState, barRoom) { index ->
                val raster = readingPages[index]
                exitScroll()
                if (raster != null) show(raster) else next { goTo(index, PdfPreview.MAX_SIDE) }
            } else PdfPageView(page.bitmap, "PDF page ${page.page + 1} of ${page.total}", pageZoom, Modifier.fillMaxSize(),
                margin = if (focusMode) 8.dp else 24.dp, reserve = if (focusMode) 0.dp else barRoom, onTap = if (focusMode) ({ focusMode = false }) else null)

            var hint by remember(focusMode) { mutableStateOf(focusMode) }
            LaunchedEffect(focusMode) { delay(4000); hint = false }
            Column(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(sides).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                if (focusMode) { if (hint) BarMessage("Tap the page to bring the controls back.") }
                else if (scrollMode) {
                    if (!loading && visibleReadingPage in readingFailed) BarMessage("Page ${visibleReadingPage + 1} can’t be shown.", "Try again") {
                        readingFailed = readingFailed - visibleReadingPage
                        loadReading(visibleReadingPage)
                    }
                    PageBar(visibleReadingPage, page.total, slow, visibleReadingPage > 0, visibleReadingPage + 1 < page.total,
                        { scope.launch { readingListState.animateScrollToItem(visibleReadingPage - 1) } },
                        { scope.launch { readingListState.animateScrollToItem(visibleReadingPage + 1) } },
                        onPage = null, onOptions = { options = true }, onCancel = { job?.cancel() })
                } else {
                    if (message.isNotEmpty()) BarMessage(message)
                    PageBar(page.page, page.total, slow, !loading && page.page > 0, !loading && page.page + 1 < page.total,
                        { goTo(page.page - 1) }, { goTo(page.page + 1) },
                        onPage = { if (!loading) pageDialog = true }, onOptions = { options = true }, onCancel = { job?.cancel() })
                }
            }
            OptionsSheet(options, { options = false }) {
                if (scrollMode) {
                    Text("Scrolling through pages", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp, bottom = 16.dp))
                    Option(Icons.single, "Show page ${visibleReadingPage + 1} on its own") {
                        options = false
                        val target = visibleReadingPage
                        val raster = readingPages[target]
                        exitScroll()
                        if (raster != null) show(raster) else next { goTo(target, PdfPreview.MAX_SIDE) }
                    }
                    if (visibleReadingPage != page.page) Option(Icons.previous, "Back to page ${page.page + 1}") { options = false; exitScroll() }
                } else {
                    ZoomOption(pageZoom.zoom) { pageZoom.change(it) }
                    Option(Icons.width, "Fit to width", on = pageZoom.fitWidth) { pageZoom.toggleFit() }
                    Option(Icons.sharp, "Sharper page", enabled = !loading, on = page.sharp) {
                        goTo(page.page, if (page.sharp) PdfPreview.MAX_SIDE else PdfPreview.SHARP_SIDE)
                    }
                    Option(Icons.focus, "Hide everything but the page") { options = false; focusMode = true }
                    Option(Icons.scroll, "Scroll through pages") { options = false; next { loadReading(page.page) } }
                    Option(Icons.pages, "All pages") { options = false; next { loadPages(page.page) } }
                }
            }
            if (pageDialog) PageDialog(page.page, page.total, { pageDialog = false }) { pageDialog = false; goTo(it) }
        }
        else -> HomeScreen(::choose)
    }
}

/** Plain words for the problem screen. Only messages written for people are shown, never technical ones. */
internal fun reason(format: Format, error: Exception): String {
    val refused = error is IllegalArgumentException
    val plain = error.message?.takeIf { text -> refused && listOf("It ", "It’s ", "Choose ").any(text::startsWith) }
    return when (format) {
        Format.Pdf -> "It may be damaged, larger than 16 MB or protected with a password."
        Format.Text -> plain ?: "It couldn’t be read."
        Format.GoreeMark -> plain ?: if (refused) "Viewer can’t show everything in it, so it stays closed."
            else "GoreeMark files can’t be shown on this device or in this build."
    }
}

/** An open document: its bar, and a canvas that fills the rest of the window. */
@Composable
private fun Document(name: String, detail: String, canvas: Color, onClose: () -> Unit, bar: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    SystemIcons(if (bar) MaterialTheme.colorScheme.background else canvas)
    Surface(Modifier.fillMaxSize(), color = canvas) {
        Column(Modifier.fillMaxSize()) {
            if (bar) DocumentBar(name, detail, onClose = onClose) else Spacer(Modifier.statusBarsPadding())
            Box(Modifier.weight(1f).fillMaxWidth(), content = content)
        }
    }
}

/** All pages under each other. Every slot has the shape of the first page shown, so nothing jumps. */
@Composable
private fun ReadingList(
    current: PdfPreview.Page, pages: Map<Int, PdfPreview.Page>, failed: Set<Int>,
    state: LazyListState, barRoom: Dp, onOpen: (Int) -> Unit
) = BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(sides)) {
    val ratio = remember { current.bitmap.height.toFloat() / current.bitmap.width }
    val width = minOf(maxWidth - 48.dp, 680.dp)
    val slot = (width * ratio).coerceIn(120.dp, maxHeight * 2)
    // The first and the last page can reach the middle too.
    val edge = ((maxHeight - slot) / 2).coerceAtLeast(24.dp)
    LazyColumn(Modifier.fillMaxSize(), state, contentPadding = PaddingValues(top = edge, bottom = maxOf(edge, barRoom + 16.dp)),
        verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        items(current.total, key = { it }) { index ->
            val raster = pages[index]
            Box(Modifier.size(width, slot).clickable(onClickLabel = "Show it on its own", role = Role.Button) { onOpen(index) }
                .then(if (raster == null) Modifier.background(MaterialTheme.colorScheme.surfaceVariant) else Modifier)
                .semantics { contentDescription = "PDF page ${index + 1}" + if (index in failed) ", can’t be shown" else "" }, Alignment.Center) {
                if (raster != null) Image(raster.bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
    }
}
