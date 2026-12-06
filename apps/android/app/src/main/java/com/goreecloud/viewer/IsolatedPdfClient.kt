// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Bitmap
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import java.io.File
import java.io.FileDescriptor
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Caller is an IO thread. Fixed protocol, finite pipe read deadline, no in-process fallback. */
internal object IsolatedPdfClient {
    private val active = AtomicBoolean()
    private const val BIND_MS = 5000L
    private const val RENDER_MS = 15000L

    fun render(context: Context, bytes: ByteArray, index: Int): PdfPreview.Page {
        check(Looper.myLooper() != Looper.getMainLooper())
        PdfPreview.validate(bytes)
        require(index in 0 until PdfPreview.MAX_PAGES)
        check(active.compareAndSet(false, true)) { "Renderer busy." }
        try {
            val app = context.applicationContext
            val file = File.createTempFile("viewer-pdf-", ".tmp", app.cacheDir)
            try {
                file.outputStream().use { it.write(bytes) }
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { input ->
                    check(file.delete()) { "Could not unlink PDF snapshot." }
                    return transact(app, input, index)
                }
            } finally { if (file.exists()) file.delete() }
        } finally { active.set(false) }
    }

    private fun transact(app: Context, input: ParcelFileDescriptor, index: Int): PdfPreview.Page {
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
                    val message = Message.obtain(null, PdfProtocol.RENDER, index, 0)
                    message.data = Bundle().apply { putParcelable("input", input); putParcelable("output", write) }
                    Messenger(binder).send(message)
                }
                val deadline = SystemClock.elapsedRealtime() + RENDER_MS
                val header = ByteArray(PdfProtocol.HEADER_BYTES)
                readExactly(read.fileDescriptor, header, deadline)
                val fields = IntArray(7)
                ByteBuffer.wrap(header).asIntBuffer().get(fields)
                val h = PdfProtocol.validate(fields, index, Process.myUid(), Process.myPid())
                val bitmap = Bitmap.createBitmap(h.width, h.height, Bitmap.Config.ARGB_8888)
                try {
                    val rowBytes = ByteArray(h.rowBytes)
                    val row = IntArray(h.width)
                    for (y in 0 until h.height) {
                        readExactly(read.fileDescriptor, rowBytes, deadline)
                        ByteBuffer.wrap(rowBytes).asIntBuffer().get(row)
                        bitmap.setPixels(row, 0, h.width, 0, y, h.width, 1)
                    }
                    // The worker must terminate the frame; reject trailing data.
                    check(readSome(read.fileDescriptor, ByteArray(1), 0, 1, deadline) == 0) { "Unexpected renderer data." }
                    return PdfPreview.Page(bitmap, h.page, h.total, h.uid, h.pid)
                } catch (e: Throwable) { bitmap.recycle(); throw e }
            }
        } finally { app.unbindService(connection) }
    }

    private fun readExactly(fd: FileDescriptor, buffer: ByteArray, deadline: Long) {
        var offset = 0
        while (offset < buffer.size) {
            val n = readSome(fd, buffer, offset, buffer.size - offset, deadline)
            check(n > 0) { "Incomplete renderer response." }
            offset += n
        }
    }

    private fun readSome(fd: FileDescriptor, buffer: ByteArray, offset: Int, length: Int, deadline: Long): Int {
        while (true) {
            val remaining = deadline - SystemClock.elapsedRealtime()
            check(remaining > 0) { "Renderer response timed out." }
            check(!Thread.currentThread().isInterrupted) { "Renderer interrupted." }
            val poll = StructPollfd().apply { this.fd = fd; events = OsConstants.POLLIN.toShort() }
            try {
                val n = Os.poll(arrayOf(poll), minOf(remaining, 250L).toInt())
                if (n == 0) continue
                return Os.read(fd, buffer, offset, length)
            } catch (e: ErrnoException) {
                if (e.errno != OsConstants.EINTR && e.errno != OsConstants.EAGAIN) throw e
            }
        }
    }
}
