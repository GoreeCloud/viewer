// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Message
import android.os.Messenger
import android.os.ParcelFileDescriptor
import android.os.Process
import android.util.Log
import java.io.DataOutputStream

/** No document paths, network access or shared application UID. One document per worker. */
class GoreeMarkService : Service() {
    private lateinit var thread: HandlerThread
    private lateinit var endpoint: Messenger
    private var used = false
    override fun onCreate() {
        super.onCreate()
        thread = HandlerThread("viewer-goreemark").apply { start() }
        endpoint = Messenger(Handler(thread.looper) { request(it); true })
    }
    override fun onBind(intent: Intent): IBinder = endpoint.binder
    override fun onDestroy() { thread.quitSafely(); super.onDestroy() }

    @Suppress("DEPRECATION")
    private fun request(message: Message) {
        val input = message.data.getParcelable<ParcelFileDescriptor>("input")
        val output = message.data.getParcelable<ParcelFileDescriptor>("output")
        if (input == null || output == null || used || message.what != GoreeMarkProtocol.PREVIEW) {
            input?.close(); output?.close(); return
        }
        used = true
        ParcelFileDescriptor.AutoCloseOutputStream(output).use { raw ->
            try {
                val source = ParcelFileDescriptor.AutoCloseInputStream(input).use { stream ->
                    IsolatedBoundary.check(input, 1L..GoreeMarkProtocol.MAX_SOURCE.toLong(), message.data.getString("privateDir"), packageName)
                    GoreeMarkDocument.read(stream)
                }
                val model = GoreeMarkEngine.preview(source)
                val out = DataOutputStream(raw)
                out.writeInt(GoreeMarkProtocol.MAGIC)
                out.writeInt(model?.size ?: GoreeMarkProtocol.REFUSED)
                out.writeInt(Process.myUid()); out.writeInt(Process.myPid()); out.writeInt(PdfProtocol.REQUIRED_FLAGS)
                if (model != null) out.write(model)
                out.flush()
            } catch (e: Throwable) {
                // Includes a missing native library. EOF or a truncated frame means failure.
                // No document path or content in the diagnostic.
                Log.w("ViewerGoreeMark", "Worker failed: " + e.javaClass.simpleName)
            }
        }
        stopSelf()
    }
}
