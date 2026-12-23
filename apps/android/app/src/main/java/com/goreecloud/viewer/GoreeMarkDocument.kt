// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Data only. No links, markup, scripts or remote resources reach the screen. */
internal data class GoreeMarkDocument(val trust: String, val blocks: List<Block>) {
    data class Run(val text: String, val bold: Boolean, val italic: Boolean, val strike: Boolean, val code: Boolean)
    data class Bar(val label: String, val value: Long)
    data class Panel(val title: String, val paragraphs: List<String>)
    sealed interface Block
    data class Text(val kind: String, val text: String, val runs: List<Run>) : Block
    data object Rule : Block
    data class Form(val title: String) : Block
    data class Cell(val text: String, val runs: List<Run>)
    enum class Align { None, Left, Center, Right }
    data class Table(val title: String, val headers: List<Cell>, val rows: List<List<Cell>>, val align: List<Align>) : Block
    data class Chart(val title: String, val bars: List<Bar>) : Block
    data class Progress(val title: String, val value: Long, val max: Long) : Block
    data class Quiz(val title: String, val choices: List<String>, val answer: Int, val explanation: String) : Block
    data class Layout(val title: String, val panels: List<Panel>) : Block
    data class Picture(val alt: String, val caption: String) : Block
    data class Calculation(val title: String, val values: List<String>) : Block

    companion object {
        private const val MAX_BLOCKS = 2048
        private const val MAX_DEPTH = 16
        private const val MAX_CELLS = 8192
        private val TEXT_KINDS = setOf("text", "heading", "code", "note", "tip", "warning", "details")

        fun read(input: InputStream): ByteArray {
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16384)
            while (true) {
                val n = input.read(buffer, 0, minOf(buffer.size, GoreeMarkProtocol.MAX_SOURCE + 1 - output.size()))
                if (n == -1) break
                require(n > 0) { "Could not read document." }
                output.write(buffer, 0, n)
                require(output.size() <= GoreeMarkProtocol.MAX_SOURCE) { "GoreeMark documents can be up to 256 KiB." }
            }
            require(output.size() > 0) { "The document is empty." }
            return output.toByteArray()
        }

        /** All or nothing: an unknown or malformed block rejects the whole reply, never hides content. */
        fun decode(bytes: ByteArray): GoreeMarkDocument {
            require(bytes.size in 1..GoreeMarkProtocol.MAX_MODEL)
            try {
                val json = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
                require(shallow(json))
                val root = JSONObject(json)
                require(long(root, "version") == 1L)
                val document = root.getJSONObject("document")
                require(string(document, "profile") == "GoreeMark01")
                val blocks = objects(document, "blocks").also { require(it.size <= MAX_BLOCKS) }.map(::block)
                require(long(document, "form_count") == blocks.count { it is Form }.toLong())
                return GoreeMarkDocument(string(root, "trust"), blocks)
            } catch (e: JSONException) { throw IllegalArgumentException("Unsupported viewer model.", e) }
            catch (e: java.nio.charset.CharacterCodingException) { throw IllegalArgumentException("Unsupported viewer model.", e) }
        }

        /** The platform parser is recursive, so bound nesting before calling it. */
        private fun shallow(json: String): Boolean {
            var depth = 0
            var quoted = false
            var escaped = false
            for (c in json) {
                if (quoted) {
                    if (escaped) escaped = false else if (c == '\\') escaped = true else if (c == '"') quoted = false
                } else when (c) {
                    '"' -> quoted = true
                    '{', '[' -> if (++depth > MAX_DEPTH) return false
                    '}', ']' -> depth--
                }
            }
            return true
        }

        private fun block(o: JSONObject): Block {
            val kind = string(o, "kind")
            return when (kind) {
                in TEXT_KINDS -> {
                    val runs = runs(o.getJSONArray("runs"))
                    val text = string(o, "text")
                    require(runs.joinToString("") { it.text } == text)
                    Text(kind, text, runs)
                }
                "rule" -> Rule
                "form" -> Form(title(o))
                "table" -> {
                    // Only Markdown tables carry alignment and styled cells. Then all three must be there.
                    val styled = o.has("header_runs")
                    require(o.has("row_runs") == styled && o.has("align") == styled)
                    val headers = cells(o.getJSONArray("headers"), if (styled) o.getJSONArray("header_runs") else null)
                    val runs = if (styled) o.getJSONArray("row_runs") else null
                    val rows = o.getJSONArray("rows").let { all ->
                        require(runs == null || runs.length() == all.length())
                        require((all.length() + 1L) * headers.size <= MAX_CELLS)
                        List(all.length()) { cells(all.getJSONArray(it), runs?.getJSONArray(it)) }
                    }
                    require(headers.isNotEmpty() && rows.all { it.size == headers.size })
                    val align = if (!styled) headers.map { Align.None } else strings(o.getJSONArray("align")).map {
                        when (it) {
                            "none" -> Align.None
                            "left" -> Align.Left
                            "center" -> Align.Center
                            "right" -> Align.Right
                            else -> throw IllegalArgumentException("Unsupported viewer model.")
                        }
                    }
                    require(align.size == headers.size)
                    Table(title(o), headers, rows, align)
                }
                "chart" -> Chart(title(o), objects(o, "bars").map { Bar(string(it, "label"), long(it, "value").also { v -> require(v >= 0) }) })
                "progress" -> {
                    val value = long(o, "value"); val max = long(o, "max")
                    require(max > 0 && value in 0..max)
                    Progress(title(o), value, max)
                }
                "quiz" -> {
                    val choices = strings(o.getJSONArray("choices"))
                    val answer = long(o, "answer")
                    require(answer in choices.indices)
                    Quiz(title(o), choices, answer.toInt(), optional(o, "explanation"))
                }
                "layout" -> Layout(title(o), objects(o, "panels").map { Panel(string(it, "title"), strings(it.getJSONArray("paragraphs"))) })
                "image" -> {
                    // Source documents carry no image bytes. Never accept any from the worker here.
                    require(!o.has("data"))
                    Picture(string(o, "alt"), optional(o, "caption"))
                }
                "calculation" -> Calculation(title(o), strings(o.getJSONArray("values")))
                else -> throw IllegalArgumentException("Unsupported viewer model.")
            }
        }
        private fun runs(a: JSONArray): List<Run> = List(a.length()) {
            val o = a.getJSONObject(it)
            Run(string(o, "text"), bool(o, "bold"), bool(o, "italic"), bool(o, "strike"), bool(o, "code"))
        }
        private fun cells(text: JSONArray, runs: JSONArray?): List<Cell> {
            require(runs == null || runs.length() == text.length())
            return strings(text).mapIndexed { index, value ->
                val styled = runs?.let { runs(it.getJSONArray(index)) } ?: listOf(Run(value, false, false, false, false))
                require(styled.joinToString("") { it.text } == value)
                Cell(value, styled)
            }
        }
        private fun string(o: JSONObject, key: String): String = o.get(key) as? String ?: throw IllegalArgumentException("Unsupported viewer model.")
        private fun optional(o: JSONObject, key: String): String = if (!o.has(key) || o.isNull(key)) "" else string(o, key)
        private fun title(o: JSONObject): String = optional(o, "title")
        private fun bool(o: JSONObject, key: String): Boolean = o.get(key) as? Boolean ?: throw IllegalArgumentException("Unsupported viewer model.")
        private fun long(o: JSONObject, key: String): Long = when (val v = o.get(key)) {
            is Int -> v.toLong()
            is Long -> v
            else -> throw IllegalArgumentException("Unsupported viewer model.")
        }
        private fun strings(a: JSONArray): List<String> = List(a.length()) { a.get(it) as? String ?: throw IllegalArgumentException("Unsupported viewer model.") }
        private fun objects(o: JSONObject, key: String): List<JSONObject> = o.getJSONArray(key).let { a -> List(a.length()) { a.getJSONObject(it) } }
    }
}
