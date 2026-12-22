// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import java.nio.ByteBuffer

/** Physical-device synthetic rendering check. No personal documents. */
class PdfSmokeInstrumentation : Instrumentation() {
    private var goreeMark = false
    override fun onCreate(arguments: Bundle?) { goreeMark = arguments?.getString("suite") == "goreemark"; super.onCreate(arguments); start() }
    private fun frame(extra: Boolean = false): ByteArray {
        val fields = intArrayOf(PdfProtocol.MAGIC, 1, 1, 0, 2, Process.myUid() + 1,
            Process.myPid() + 1, PdfProtocol.REQUIRED_FLAGS, 0xffff0000.toInt())
        val buffer = ByteBuffer.allocate(fields.size * 4 + if (extra) 1 else 0)
        fields.forEach { buffer.putInt(it) }
        if (extra) buffer.put(1)
        return buffer.array()
    }
    private fun feed(bytes: ByteArray): PdfPreview.Page {
        val pipe = ParcelFileDescriptor.createPipe()
        return pipe[0].use { read ->
            ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { it.write(bytes) }
            PdfPipeReader.readFrame(read.fileDescriptor, 0, 1000)
        }
    }
    private fun pipeFaults() {
        val good = feed(frame())
        check(good.bitmap.getPixel(0, 0) == 0xffff0000.toInt())
        good.bitmap.recycle()
        check(runCatching { feed(byteArrayOf()) }.exceptionOrNull()?.message == "Incomplete renderer response.")
        check(runCatching { feed(frame().copyOf(13)) }.exceptionOrNull()?.message == "Incomplete renderer response.")
        check(runCatching { feed(frame().copyOf(34)) }.exceptionOrNull()?.message == "Incomplete renderer response.")
        check(runCatching { feed(frame(true)) }.exceptionOrNull()?.message == "Unexpected renderer data.")
        val malformed = frame().also { ByteBuffer.wrap(it).putInt(4, Int.MAX_VALUE) }
        check(runCatching { feed(malformed) }.exceptionOrNull() is IllegalArgumentException)
        val pipe = ParcelFileDescriptor.createPipe()
        pipe[0].use { read -> pipe[1].use {
            val start = SystemClock.elapsedRealtime()
            check(runCatching { PdfPipeReader.readFrame(read.fileDescriptor, 0, 300) }.exceptionOrNull()?.message == "Renderer response timed out.")
            check(SystemClock.elapsedRealtime() - start in 250..3000)
            Thread.currentThread().interrupt()
            try {
                check(runCatching { PdfPipeReader.readFrame(read.fileDescriptor, 0, 1000) }.exceptionOrNull() is InterruptedException)
            } finally { Thread.interrupted() }
        } }
        val recovered = feed(frame())
        recovered.bitmap.recycle()
    }
    override fun onStart() {
        if (goreeMark) return GoreeMarkChecks(this).run()
        val result = Bundle()
        try {
            pipeFaults()
            val bytes = context.assets.open("synthetic.pdf").use(PdfPreview::read)
            val before = bytes.copyOf()
            val first = PdfPreview.render(targetContext, bytes, 0)
            check(first.total == 2 && first.page == 0)
            check(first.boundaryFlags == PdfProtocol.REQUIRED_FLAGS)
            check(first.workerUid != android.os.Process.myUid() && first.workerPid != android.os.Process.myPid())
            check(first.bitmap.width <= 1600 && first.bitmap.height <= 1600)
            val fit = ReadingLayout.page(720f, 500f, first.bitmap.width, first.bitmap.height, false, 1f)
            val wide = ReadingLayout.page(720f, 500f, first.bitmap.width, first.bitmap.height, true, 1f)
            check(fit.width <= 720.01f && fit.height <= 500.01f)
            check(kotlin.math.abs(wide.width - 720f) < .01f && wide.height > 500f)
            val red = first.bitmap.getPixel(first.bitmap.width / 2, first.bitmap.height / 2)
            check(android.graphics.Color.red(red) > 240 && android.graphics.Color.blue(red) < 15)
            first.bitmap.recycle()
            val second = PdfPreview.render(targetContext, bytes, 1)
            check(second.page == 1 && second.total == 2)
            check(second.boundaryFlags == PdfProtocol.REQUIRED_FLAGS)
            check(second.workerUid != android.os.Process.myUid() && second.workerPid != android.os.Process.myPid())
            val blue = second.bitmap.getPixel(second.bitmap.width / 2, second.bitmap.height / 2)
            check(android.graphics.Color.blue(blue) > 240 && android.graphics.Color.red(blue) < 15)
            second.bitmap.recycle()
            check(runCatching { PdfPreview.render(targetContext, bytes, 2) }.isFailure)
            check(runCatching { PdfPreview.render(targetContext, "%PDF-bad".toByteArray(), 0) }.isFailure)
            // A failed real parser request must not leave the single-request guard locked.
            repeat(4) { index ->
                val page = PdfPreview.render(targetContext, bytes, index % 2)
                check(page.page == index % 2 && page.total == 2)
                check(page.boundaryFlags == PdfProtocol.REQUIRED_FLAGS)
                page.bitmap.recycle()
            }
            for (index in PdfPreview.pageGroup(0, 2)) {
                val thumb = PdfPreview.render(targetContext, bytes, index, PdfPreview.THUMB_SIDE)
                check(thumb.page == index && thumb.total == 2 && thumb.boundaryFlags == PdfProtocol.REQUIRED_FLAGS)
                check(maxOf(thumb.bitmap.width, thumb.bitmap.height) == 240)
                val color = thumb.bitmap.getPixel(thumb.bitmap.width / 2, thumb.bitmap.height / 2)
                if (index == 0) check(android.graphics.Color.red(color) > 240 && android.graphics.Color.blue(color) < 15)
                else check(android.graphics.Color.blue(color) > 240 && android.graphics.Color.red(color) < 15)
                thumb.bitmap.recycle()
            }
            val reading = PdfPreview.readingWindow(1, 2).map { PdfPreview.render(targetContext, bytes, it) }
            check(reading.size == 2 && reading.map { it.page } == listOf(0, 1))
            for (page in reading) {
                check(maxOf(page.bitmap.width, page.bitmap.height) == 1600)
                val color = page.bitmap.getPixel(page.bitmap.width / 2, page.bitmap.height / 2)
                if (page.page == 0) check(android.graphics.Color.red(color) > 240)
                else check(android.graphics.Color.blue(color) > 240)
                page.bitmap.recycle()
            }
            repeat(2) { index ->
                val detail = PdfPreview.render(targetContext, bytes, index, PdfPreview.SHARP_SIDE)
                check(detail.sharp && detail.page == index && detail.total == 2)
                check(detail.boundaryFlags == PdfProtocol.REQUIRED_FLAGS)
                check(maxOf(detail.bitmap.width, detail.bitmap.height) == 2400)
                val color = detail.bitmap.getPixel(detail.bitmap.width / 2, detail.bitmap.height / 2)
                if (index == 0) check(android.graphics.Color.red(color) > 240 && android.graphics.Color.blue(color) < 15)
                else check(android.graphics.Color.blue(color) > 240 && android.graphics.Color.red(color) < 15)
                detail.bitmap.recycle()
            }
            val standardAgain = PdfPreview.render(targetContext, bytes, 0)
            check(!standardAgain.sharp && maxOf(standardAgain.bitmap.width, standardAgain.bitmap.height) == 1600)
            standardAgain.bitmap.recycle()
            check(runCatching { PdfPreview.render(targetContext, bytes, 0, 2401) }.isFailure)
            check(bytes.contentEquals(before))
            check(targetContext.cacheDir.listFiles()?.none { it.name.startsWith("viewer-pdf-") } == true)
            result.putString("stream", "PASS: pipe EOF/truncation/trailing data/dimensions/deadline/interruption/recovery; isolated UID/PID, read-only descriptor, private-directory denial, six full page renders, fit geometry, two 240px isolated thumbnails and two full rolling-window rasters, two sharp 2400px page renders and standard reset, corrupt PDF recovery, unchanged bytes and cleanup.\n")
            finish(Activity.RESULT_OK, result)
        } catch (e: Throwable) {
            result.putString("stream", "FAIL: " + e.javaClass.simpleName + ": " + (e.message ?: "") + "\n")
            finish(Activity.RESULT_CANCELED, result)
        }
    }
}
