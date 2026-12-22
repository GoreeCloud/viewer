// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.graphics.Bitmap
import android.os.Process
import android.os.SystemClock
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import java.io.FileDescriptor
import java.nio.ByteBuffer

/** Untrusted worker output is never decoded as an image format or allocated before header validation. */
internal object PdfPipeReader {
    fun readFrame(fd: FileDescriptor, index: Int, timeoutMs: Long, side: Int = PdfPreview.MAX_SIDE): PdfPreview.Page {
        val deadline = begin(fd, timeoutMs)
        val header = ByteArray(PdfProtocol.HEADER_BYTES)
        readExactly(fd, header, deadline)
        val fields = IntArray(8)
        ByteBuffer.wrap(header).asIntBuffer().get(fields)
        val h = PdfProtocol.validate(fields, index, Process.myUid(), Process.myPid(), side)
        val bitmap = Bitmap.createBitmap(h.width, h.height, Bitmap.Config.ARGB_8888)
        try {
            val rowBytes = ByteArray(h.rowBytes)
            val row = IntArray(h.width)
            val rowBuffer = ByteBuffer.wrap(rowBytes).asIntBuffer()
            for (y in 0 until h.height) {
                readExactly(fd, rowBytes, deadline)
                rowBuffer.clear(); rowBuffer.get(row)
                bitmap.setPixels(row, 0, h.width, 0, y, h.width, 1)
            }
            check(readSome(fd, ByteArray(1), 0, 1, deadline) == 0) { "Unexpected renderer data." }
            return PdfPreview.Page(bitmap, h.page, h.total, h.uid, h.pid, h.flags)
        } catch (e: Throwable) { bitmap.recycle(); throw e }
    }

    /** Switch to nonblocking reads and return the absolute deadline shared by every read. */
    fun begin(fd: FileDescriptor, timeoutMs: Long): Long {
        require(timeoutMs in 1L..15000L)
        val flags = Os.fcntlInt(fd, OsConstants.F_GETFL, 0)
        Os.fcntlInt(fd, OsConstants.F_SETFL, flags or OsConstants.O_NONBLOCK)
        return SystemClock.elapsedRealtime() + timeoutMs
    }

    fun readExactly(fd: FileDescriptor, buffer: ByteArray, deadline: Long) {
        var offset = 0
        while (offset < buffer.size) {
            val n = readSome(fd, buffer, offset, buffer.size - offset, deadline)
            check(n > 0) { "Incomplete renderer response." }
            offset += n
        }
    }

    fun readSome(fd: FileDescriptor, buffer: ByteArray, offset: Int, length: Int, deadline: Long): Int {
        while (true) {
            val remaining = deadline - SystemClock.elapsedRealtime()
            check(remaining > 0) { "Renderer response timed out." }
            if (Thread.currentThread().isInterrupted) throw InterruptedException("Renderer interrupted.")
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
