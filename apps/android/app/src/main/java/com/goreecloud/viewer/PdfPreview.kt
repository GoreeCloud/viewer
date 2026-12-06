// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.content.Context
import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.math.roundToInt

/** Bounded client-side PDF contracts. Rendering is delegated to an isolated service. */
internal object PdfPreview {
    const val MAX_BYTES = 16 * 1024 * 1024
    const val MAX_PAGES = 10_000
    const val MAX_SIDE = 1600
    data class Page(val bitmap: Bitmap, val page: Int, val total: Int, val workerUid: Int, val workerPid: Int, val boundaryFlags: Int)

    fun read(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16384)
        while (true) {
            val n = input.read(buffer, 0, minOf(buffer.size, MAX_BYTES + 1 - output.size()))
            if (n == -1) break
            require(n > 0) { "Could not read PDF." }
            output.write(buffer, 0, n)
            require(output.size() <= MAX_BYTES) { "PDF must be at most 16 MiB." }
        }
        return output.toByteArray().also(::validate)
    }

    fun validate(bytes: ByteArray) {
        require(bytes.size in 5..MAX_BYTES && bytes.copyOfRange(0, 5).contentEquals("%PDF-".toByteArray())) {
            "Select a PDF up to 16 MiB with a supported header."
        }
    }

    fun pageIndex(input: String, total: Int): Int? {
        if (total !in 1..MAX_PAGES || input.length !in 1..5 || input.any { it !in '0'..'9' }) return null
        return input.toIntOrNull()?.takeIf { it in 1..total }?.minus(1)
    }

    fun dimensions(width: Int, height: Int): Pair<Int, Int> {
        require(width > 0 && height > 0) { "Invalid PDF page dimensions." }
        val scale = MAX_SIDE.toDouble() / maxOf(width, height)
        return (width * scale).roundToInt().coerceIn(1, MAX_SIDE) to
            (height * scale).roundToInt().coerceIn(1, MAX_SIDE)
    }

    /** Caller runs on IO; there is no in-process parser fallback. */
    fun render(context: Context, bytes: ByteArray, index: Int): Page = IsolatedPdfClient.render(context, bytes, index)
}
