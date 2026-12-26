package com.wild0408.nanxinshiguang.core.network

import com.wild0408.nanxinshiguang.feature.library.data.LibraryHttpTransport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Android 端图书馆 OPAC 单跳传输实现：
 * 复用 [CampusRequest.executeWithConnection] 的 HTTP CONNECT 本地隧道代理与死隧道自动重试，
 * 封面下载直连且禁止重定向并校验图片 MIME 与大小上限。
 */
class AndroidLibraryHttpTransport(
    private val vpnGateway: CampusVpnGateway,
    private val campusDetector: CampusNetworkDetector,
) : LibraryHttpTransport {

    override suspend fun executeOpac(
        method: String,
        url: String,
        jsonBody: String?,
    ): Pair<Int, String> = CampusRequest.executeWithConnection(
        url = url,
        gateway = vpnGateway,
        detector = campusDetector,
        timeoutMs = OPAC_TIMEOUT_MS,
    ) { conn ->
        conn.instanceFollowRedirects = false
        conn.requestMethod = method
        conn.setRequestProperty("User-Agent", LIBRARY_USER_AGENT)
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("X-Hw-Lang", "zh_CN")
        conn.setRequestProperty("X-Hw-explorer", "m")
        conn.setRequestProperty("Connection", "close")
        if (jsonBody != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            conn.outputStream.use { it.write(jsonBody.toByteArray(StandardCharsets.UTF_8)) }
        }
        val code = conn.responseCode
        val stream = if (code >= 400) conn.errorStream else conn.inputStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        code to body
    }

    override suspend fun downloadCover(
        url: String,
        userAgent: String,
        maxBytes: Int,
    ): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = COVER_CONNECT_TIMEOUT_MS
                conn.readTimeout = COVER_READ_TIMEOUT_MS
                conn.instanceFollowRedirects = false
                conn.requestMethod = "GET"
                conn.setRequestProperty("User-Agent", userAgent)
                conn.setRequestProperty("Connection", "close")
                if (conn.responseCode !in 200..299) return@runCatching null
                val contentType = conn.contentType?.lowercase().orEmpty()
                if (!contentType.startsWith("image/")) return@runCatching null
                conn.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        if (out.size() + read > maxBytes) return@runCatching null
                        out.write(buf, 0, read)
                    }
                    out.toByteArray().takeIf { it.isNotEmpty() }
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private companion object {
        const val OPAC_TIMEOUT_MS = 8_000
        const val COVER_CONNECT_TIMEOUT_MS = 5_000
        const val COVER_READ_TIMEOUT_MS = 6_000
        const val LIBRARY_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/128.0.0.0 Mobile Safari/537.36"
    }
}
