package com.wild0408.nanxinshiguang.core.ui.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream

internal fun InputStream.readDocument(limit: Int = 16 * 1024 * 1024): ByteArray {
    val buffer = ByteArray(8192)
    val out = ByteArrayOutputStream()
    while (true) {
        val count = read(buffer)
        if (count == -1) break
        require(count > 0 && count <= limit - out.size()) { "Invalid document size" }
        out.write(buffer, 0, count)
    }
    require(out.size() > 0) { "Empty document" }
    return out.toByteArray()
}

internal fun documentName(raw: String): String =
    raw.substringAfterLast('/').substringAfterLast('\\')
        .filterNot { it.isISOControl() }.trim().trim('.').ifBlank { "export" }

/** Register before STARTED. Keep bytes in memory only until the picker finishes. */
class AndroidDocuments(private val activity: ComponentActivity) : DefaultLifecycleObserver {
    private var pending: ((Uri?) -> Unit)? = null
    private val open = activity.registerForActivityResult(ActivityResultContracts.OpenDocument(), ::finish)
    private val create = activity.registerForActivityResult(
        object : ActivityResultContracts.CreateDocument("application/octet-stream") {
            override fun createIntent(context: Context, input: String): Intent {
                val ext = input.substringAfterLast('.', "").lowercase()
                val mime = when (ext) {
                    "ics" -> "text/calendar"
                    "json" -> "application/json"
                    else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                }
                return super.createIntent(context, input).apply { if (mime != null) type = mime }
            }
        },
        ::finish,
    )

    init {
        activity.lifecycle.addObserver(this)
    }

    override fun onDestroy(owner: LifecycleOwner) = finish(null)

    private fun finish(uri: Uri?) {
        val callback = pending ?: return
        pending = null
        callback(uri)
    }

    private fun start(launch: () -> Unit, callback: (Uri?) -> Unit): Boolean {
        if (pending != null || activity.isFinishing || activity.isDestroyed) return false
        pending = callback
        return try {
            launch()
            true
        } catch (_: RuntimeException) {
            pending = null
            false
        }
    }

    private fun <T> transfer(uri: Uri?, fallback: T, done: (T) -> Unit, io: (Uri) -> T) {
        if (uri == null) return done(fallback)
        activity.lifecycleScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { io(uri) }
            } catch (cancel: CancellationException) {
                done(fallback)
                throw cancel
            } catch (_: Exception) {
                fallback
            }
            done(result)
        }
    }

    fun pick(done: (ByteArray?) -> Unit): Boolean = start({ open.launch(arrayOf("*/*")) }) { uri ->
        transfer(uri, null, done) { source ->
            activity.contentResolver.openInputStream(source)?.use { it.readDocument() }
        }
    }

    fun save(name: String, bytes: ByteArray, done: (Boolean) -> Unit): Boolean =
        start({ create.launch(documentName(name)) }) { uri ->
            transfer(uri, false, done) { target ->
                activity.contentResolver.openOutputStream(target, "wt")?.use { it.write(bytes) } != null
            }
        }
}
