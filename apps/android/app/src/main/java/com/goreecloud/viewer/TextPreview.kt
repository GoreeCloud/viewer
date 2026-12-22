// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Temporary Android adapter, pending shared Rust JNI qualification. No I/O ownership or persistence. */
internal object TextPreview {
    const val MAX_BYTES = 2 * 1024 * 1024
    fun decode(input: InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16384)
        while (true) {
            val n = input.read(buffer, 0, minOf(buffer.size, MAX_BYTES + 1 - output.size()))
            if (n == -1) break
            require(n > 0) { "Could not read document." }
            output.write(buffer, 0, n)
            require(output.size() <= MAX_BYTES) { "This preview supports files up to 2 MiB." }
        }
        val bytes = output.toByteArray()
        require(!bytes.take(5).toByteArray().contentEquals("%PDF-".toByteArray()) &&
            bytes.none { val b = it.toInt() and 255; b < 32 && b != 9 && b != 10 && b != 13 }) {
            "This format is not supported yet. Open plain UTF-8 text."
        }
        return try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: java.nio.charset.CharacterCodingException) {
            throw IllegalArgumentException("The document is not valid UTF-8 text.")
        }
    }
}
