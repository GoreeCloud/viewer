// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.os.Bundle
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.goreecloud.ui.material3.GoreeCloudExpressiveTheme
import com.goreecloud.ui.material3.GoreeAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { GoreeCloudExpressiveTheme(accent = GoreeAccent.Iris, reduceMotion = true) { Reader() } }
    }
}
@Composable
private fun Reader() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var content by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("Open a local UTF-8 text document.") }
    var loading by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            content = null; query = ""; loading = true; status = "Opening document…"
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
    val text = content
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
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Viewer", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(8.dp))
                    Button(onClick = { launcher.launch(arrayOf("text/*", "application/octet-stream")) }, enabled = !loading) { Text("Open") }
                    if (text != null) OutlinedButton(onClick = { content = null; query = ""; status = "Open a local UTF-8 text document." }) { Text("Close") }
                }
            }
            Surface(modifier = Modifier.weight(1f).fillMaxWidth(), shape = MaterialTheme.shapes.large) {
                if (text != null) SelectionContainer {
                    Text(annotated, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        style = MaterialTheme.typography.bodyLarge)
                } else Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Read without distractions", style = MaterialTheme.typography.headlineSmall)
                    Text(status)
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Text preview · PDF and other formats are planned", style = MaterialTheme.typography.bodySmall)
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
