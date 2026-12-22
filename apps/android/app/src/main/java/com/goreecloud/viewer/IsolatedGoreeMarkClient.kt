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
import android.os.Process
import java.io.File
import java.io.FileDescriptor
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Caller is an IO thread. No in-process parsing fallback. */
internal object IsolatedGoreeMarkClient {
    class Refused : IllegalArgumentException("This is not a valid GoreeMark document.")
    class Model(val bytes: ByteArray, val workerUid: Int, val workerPid: Int)
    private val active = AtomicBoolean()
    private const val BIND_MS = 5000L
    private const val PREVIEW_MS = 15000L

    fun preview(context: Context, source: ByteArray): Model {
        check(Looper.myLooper() != Looper.getMainLooper())
        require(source.size in 1..GoreeMarkProtocol.MAX_SOURCE)
        check(active.compareAndSet(false, true)) { "Viewer busy." }
        try {
            val app = context.applicationContext
            val file = File.createTempFile("viewer-gmd-", ".tmp", app.cacheDir)
            try {
                file.outputStream().use { it.write(source) }
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { input ->
                    check(file.delete()) { "Could not unlink document snapshot." }
                    return transact(app, input)
                }
            } finally { if (file.exists()) file.delete() }
        } finally { active.set(false) }
    }

    private fun transact(app: Context, input: ParcelFileDescriptor): Model {
        val latch = CountDownLatch(1)
        val endpoint = AtomicReference<IBinder?>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) { endpoint.set(service); latch.countDown() }
            override fun onServiceDisconnected(name: ComponentName) { endpoint.set(null); latch.countDown() }
            override fun onBindingDied(name: ComponentName) { endpoint.set(null); latch.countDown() }
            override fun onNullBinding(name: ComponentName) { latch.countDown() }
        }
        val bound = app.bindService(Intent(app, GoreeMarkService::class.java), connection, Context.BIND_AUTO_CREATE)
        try {
            check(bound) { "Isolated viewer unavailable." }
            check(latch.await(BIND_MS, TimeUnit.MILLISECONDS)) { "Viewer connection timed out." }
            val binder = checkNotNull(endpoint.get()) { "Isolated viewer unavailable." }
            val pipe = ParcelFileDescriptor.createPipe()
            pipe[0].use { read ->
                pipe[1].use { write ->
                    val message = Message.obtain(null, GoreeMarkProtocol.PREVIEW)
                    message.data = Bundle().apply {
                        putParcelable("input", input); putParcelable("output", write)
                        // Fixed app-owned directory for the boundary probe only, never a document path.
                        putString("privateDir", app.applicationInfo.dataDir)
                    }
                    Messenger(binder).send(message)
                }
                return readFrame(read.fileDescriptor, PREVIEW_MS)
            }
        } finally { app.unbindService(connection) }
    }

    fun readFrame(fd: FileDescriptor, timeoutMs: Long): Model {
        val deadline = PdfPipeReader.begin(fd, timeoutMs)
        val header = ByteArray(GoreeMarkProtocol.HEADER_BYTES)
        PdfPipeReader.readExactly(fd, header, deadline)
        val fields = IntArray(5)
        ByteBuffer.wrap(header).asIntBuffer().get(fields)
        val h = GoreeMarkProtocol.validate(fields, Process.myUid(), Process.myPid())
        val model = ByteArray(h.length)
        PdfPipeReader.readExactly(fd, model, deadline)
        check(PdfPipeReader.readSome(fd, ByteArray(1), 0, 1, deadline) == 0) { "Unexpected renderer data." }
        if (h.length == GoreeMarkProtocol.REFUSED) throw Refused()
        return Model(model, h.uid, h.pid)
    }
}
