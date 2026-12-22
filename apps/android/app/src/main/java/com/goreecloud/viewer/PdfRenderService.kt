// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Message
import android.os.Messenger
import android.os.ParcelFileDescriptor
import android.os.Process
import android.system.ErrnoException
import android.util.Log
import java.io.DataOutputStream
import java.nio.ByteBuffer

/** No document paths, network access or shared application UID. One descriptor-bound request per bind. */
class PdfRenderService : Service() {
    private lateinit var thread: HandlerThread
    private lateinit var endpoint: Messenger
    private var used = false
    override fun onCreate() {
        super.onCreate()
        thread = HandlerThread("viewer-pdf").apply { start() }
        endpoint = Messenger(Handler(thread.looper) { request(it); true })
    }
    override fun onBind(intent: Intent): IBinder = endpoint.binder
    override fun onDestroy() { thread.quitSafely(); super.onDestroy() }

    @Suppress("DEPRECATION")
    private fun request(message: Message) {
        val input = message.data.getParcelable<ParcelFileDescriptor>("input")
        val output = message.data.getParcelable<ParcelFileDescriptor>("output")
        if (input == null || output == null || used || message.what != PdfProtocol.RENDER || !PdfPreview.validSide(message.arg2)) {
            input?.close(); output?.close(); return
        }
        used = true
        ParcelFileDescriptor.AutoCloseOutputStream(output).use { raw ->
            try {
                val renderer = try {
                    IsolatedBoundary.check(input, 5L..PdfPreview.MAX_BYTES.toLong(), message.data.getString("privateDir"), packageName)
                    PdfRenderer(input)
                } catch (e: Exception) {
                    // No document path or content in the diagnostic.
                    Log.w("ViewerPdfBoundary", "Descriptor/boundary setup refused: " + e.javaClass.simpleName +
                        if (e is ErrnoException) " errno=" + e.errno else "")
                    input.close(); throw e
                }
                renderer.use { pdf ->
                    require(pdf.pageCount in 1..PdfPreview.MAX_PAGES)
                    require(message.arg1 in 0 until pdf.pageCount)
                    pdf.openPage(message.arg1).use { page ->
                        val (w, h) = PdfPreview.dimensions(page.width, page.height, message.arg2)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        try {
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val out = DataOutputStream(raw)
                            out.writeInt(PdfProtocol.MAGIC)
                            out.writeInt(w); out.writeInt(h); out.writeInt(message.arg1)
                            out.writeInt(pdf.pageCount); out.writeInt(Process.myUid()); out.writeInt(Process.myPid()); out.writeInt(PdfProtocol.REQUIRED_FLAGS)
                            val row = IntArray(w)
                            val buffer = ByteBuffer.allocate(w * 4)
                            for (y in 0 until h) {
                                bitmap.getPixels(row, 0, w, 0, y, w, 1)
                                buffer.clear(); buffer.asIntBuffer().put(row)
                                out.write(buffer.array())
                            }
                            out.flush()
                        } finally { bitmap.recycle() }
                    }
                }
            } catch (_: Exception) {
                // EOF or a truncated frame means failure. Never send document content in errors.
            }
        }
        // Disposable isolated worker, one request only. No persistent parser state.
        stopSelf()
    }
}
