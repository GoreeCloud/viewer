// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle

/** Physical-device synthetic rendering check. No personal documents. */
class PdfSmokeInstrumentation : Instrumentation() {
    override fun onCreate(arguments: Bundle?) { super.onCreate(arguments); start() }
    override fun onStart() {
        val result = Bundle()
        try {
            val bytes = context.assets.open("synthetic.pdf").use(PdfPreview::read)
            val before = bytes.copyOf()
            val first = PdfPreview.render(targetContext, bytes, 0)
            check(first.total == 2 && first.page == 0)
            check(first.workerUid != android.os.Process.myUid() && first.workerPid != android.os.Process.myPid())
            check(first.bitmap.width <= 1600 && first.bitmap.height <= 1600)
            val red = first.bitmap.getPixel(first.bitmap.width / 2, first.bitmap.height / 2)
            check(android.graphics.Color.red(red) > 240 && android.graphics.Color.blue(red) < 15)
            first.bitmap.recycle()
            val second = PdfPreview.render(targetContext, bytes, 1)
            check(second.page == 1 && second.total == 2)
            check(second.workerUid != android.os.Process.myUid() && second.workerPid != android.os.Process.myPid())
            val blue = second.bitmap.getPixel(second.bitmap.width / 2, second.bitmap.height / 2)
            check(android.graphics.Color.blue(blue) > 240 && android.graphics.Color.red(blue) < 15)
            second.bitmap.recycle()
            check(runCatching { PdfPreview.render(targetContext, bytes, 2) }.isFailure)
            check(runCatching { PdfPreview.render(targetContext, "%PDF-bad".toByteArray(), 0) }.isFailure)
            check(bytes.contentEquals(before))
            check(targetContext.cacheDir.listFiles()?.none { it.name.startsWith("viewer-pdf-") } == true)
            result.putString("stream", "PASS: isolated UID/PID, two rendered pages, color pixels, bounds, corrupt PDF, unchanged bytes and snapshot cleanup.\n")
            finish(Activity.RESULT_OK, result)
        } catch (e: Throwable) {
            result.putString("stream", "FAIL: " + e.javaClass.simpleName + "\n")
            finish(Activity.RESULT_CANCELED, result)
        }
    }
}
