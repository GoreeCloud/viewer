// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.ParcelFileDescriptor
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Caller is an IO thread. Fixed protocol, finite pipe read deadline, no in-process fallback. */
internal object IsolatedPdfClient {
    private val active = AtomicBoolean()
    private const val BIND_MS = 5000L
    private const val RENDER_MS = 15000L

    fun render(context: Context, bytes: ByteArray, index: Int, side: Int): PdfPreview.Page {
        check(Looper.myLooper() != Looper.getMainLooper())
        PdfPreview.validate(bytes)
        require(PdfPreview.validSide(side))
        require(index in 0 until PdfPreview.MAX_PAGES)
        check(active.compareAndSet(false, true)) { "Renderer busy." }
        try {
            val app = context.applicationContext
            val file = File.createTempFile("viewer-pdf-", ".tmp", app.cacheDir)
            try {
                file.outputStream().use { it.write(bytes) }
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { input ->
                    check(file.delete()) { "Could not unlink PDF snapshot." }
                    return transact(app, input, index, side)
                }
            } finally { if (file.exists()) file.delete() }
        } finally { active.set(false) }
    }

    private fun transact(app: Context, input: ParcelFileDescriptor, index: Int, side: Int): PdfPreview.Page {
        val latch = CountDownLatch(1)
        val endpoint = AtomicReference<IBinder?>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) { endpoint.set(service); latch.countDown() }
            override fun onServiceDisconnected(name: ComponentName) { endpoint.set(null); latch.countDown() }
            override fun onBindingDied(name: ComponentName) { endpoint.set(null); latch.countDown() }
            override fun onNullBinding(name: ComponentName) { latch.countDown() }
        }
        check(app.bindService(Intent(app, PdfRenderService::class.java), connection, Context.BIND_AUTO_CREATE)) {
            "Isolated renderer unavailable."
        }
        try {
            check(latch.await(BIND_MS, TimeUnit.MILLISECONDS)) { "Renderer connection timed out." }
            val binder = checkNotNull(endpoint.get()) { "Isolated renderer unavailable." }
            val pipe = ParcelFileDescriptor.createPipe()
            pipe[0].use { read ->
                pipe[1].use { write ->
                    val message = Message.obtain(null, PdfProtocol.RENDER, index, side)
                    val privateDir = app.applicationInfo.dataDir
                    check(File(privateDir).isDirectory)
                    message.data = Bundle().apply {
                        putParcelable("input", input); putParcelable("output", write)
                        // Fixed app-owned directory for the boundary probe only, never a document path.
                        putString("privateDir", privateDir)
                    }
                    Messenger(binder).send(message)
                }
                return PdfPipeReader.readFrame(read.fileDescriptor, index, RENDER_MS, side)
            }
        } finally { app.unbindService(connection) }
    }

}
