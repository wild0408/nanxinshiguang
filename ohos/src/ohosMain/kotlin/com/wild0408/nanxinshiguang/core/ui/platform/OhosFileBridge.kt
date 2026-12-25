package com.wild0408.nanxinshiguang.core.ui.platform

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readBytes
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.CName

/** Called on the ArkUI thread. Only one system dialog can own a result at a time. */
internal object OhosFileBridge {
    private var requestId = 0
    private var pending: ((ByteArray?) -> Unit)? = null

    fun start(name: String?, data: ByteArray?, callback: (ByteArray?) -> Unit): Boolean {
        if (pending != null) return false
        pending = callback
        val started = OhosNativeBridge.file(++requestId, name, data)
        if (!started) pending = null
        return started
    }

    fun complete(id: Int, bytes: ByteArray?) {
        if (id != requestId) return
        val callback = pending ?: return
        pending = null
        callback(bytes)
    }
}

@OptIn(ExperimentalForeignApi::class, ExperimentalNativeApi::class)
@CName("nanxin_file_result")
fun nanxinFileResult(id: Int, data: CPointer<ByteVar>?, size: Int) {
    // Copy before the N-API ArrayBuffer leaves scope. Empty buffer means save succeeded.
    val bytes = when (size) {
        0 -> ByteArray(0)
        in 1..16 * 1024 * 1024 -> data?.readBytes(size)
        else -> null
    }
    OhosFileBridge.complete(id, bytes)
}
