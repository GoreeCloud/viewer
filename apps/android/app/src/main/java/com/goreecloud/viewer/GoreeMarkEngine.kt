// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

/** The shared GoreeMark engine. Loaded only inside the isolated worker process. */
internal object GoreeMarkEngine {
    init { System.loadLibrary("viewer_goreemark") }
    private external fun nativePreview(source: ByteArray): ByteArray?
    /** Null means the engine refused the document. */
    fun preview(source: ByteArray): ByteArray? = nativePreview(source)
}
