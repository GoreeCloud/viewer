// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlin.math.roundToInt

/** Trusted-document prototype. Native parser is in the app process, not a security sandbox. */
internal object PdfPreview {
    const val MAX_BYTES = 16 * 1024 * 1024
    const val MAX_PAGES = 10_000
    const val MAX_SIDE = 1600
    data class Page(val bitmap: Bitmap, val page: Int, val total: Int)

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

    /** Reopens an owner-private unlinked seekable snapshot for each page. Caller runs on IO. */
    fun render(context: Context, bytes: ByteArray, index: Int): Page {
        validate(bytes)
        val file = File.createTempFile("viewer-pdf-", ".tmp", context.cacheDir)
        try {
            file.outputStream().use { it.write(bytes) }
            val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            if (!file.delete()) { fd.close(); error("Could not unlink PDF snapshot.") }
            val renderer = try { PdfRenderer(fd) } catch (e: Exception) { fd.close(); throw e }
            renderer.use {
                require(it.pageCount in 1..MAX_PAGES) { "Unsupported PDF page count." }
                require(index in 0 until it.pageCount) { "Page is out of range." }
                it.openPage(index).use { page ->
                    val (w,h) = dimensions(page.width, page.height)
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    try {
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        return Page(bitmap, index, it.pageCount)
                    } catch (e: Exception) { bitmap.recycle(); throw e }
                }
            }
        } finally { if (file.exists()) file.delete() }
    }
}
