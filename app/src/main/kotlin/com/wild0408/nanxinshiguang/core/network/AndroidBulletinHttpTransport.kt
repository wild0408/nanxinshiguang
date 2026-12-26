package com.wild0408.nanxinshiguang.core.network

import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinBinaryHop
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinHtmlHop
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinHttpTransport
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset

/**
 * Android 端信息公告单跳传输实现：
 * 复用 [CampusRequest.executeWithConnection] 的 HTTP CONNECT 本地隧道代理、死隧道自动重试与直连降级超时，
 * 上层域名校验、重定向、并发限流、认证页重试与 HTML 解析全部统一由 `:shared` 的 `BulletinPublicClient` 承担。
 */
class AndroidBulletinHttpTransport(
    private val vpnGateway: CampusVpnGateway,
    private val campusDetector: CampusNetworkDetector,
) : BulletinHttpTransport {

    override suspend fun getHtml(
        url: String,
        userAgent: String,
        accept: String,
    ): BulletinHtmlHop = CampusRequest.executeWithConnection(
        url = url,
        gateway = vpnGateway,
        detector = campusDetector,
        timeoutMs = READ_TIMEOUT_MS,
    ) { conn ->
        conn.connectTimeout = CONNECT_TIMEOUT_MS
        conn.readTimeout = READ_TIMEOUT_MS
        conn.requestMethod = "GET"
        conn.instanceFollowRedirects = false
        conn.setRequestProperty("User-Agent", userAgent)
        conn.setRequestProperty("Accept", accept)
        conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")

        val code = conn.responseCode
        when {
            code in 300..399 -> BulletinHtmlHop(
                code = code,
                location = conn.getHeaderField("Location"),
                body = "",
            )
            code !in 200..299 -> BulletinHtmlHop(
                code = code,
                location = null,
                body = "",
            )
            else -> {
                val bytes = conn.inputStream.use { stream ->
                    val buffer = ByteArray(8192)
                    val out = ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val n = stream.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_HTML_BYTES) break
                        out.write(buffer, 0, n)
                    }
                    out.toByteArray()
                }
                BulletinHtmlHop(
                    code = code,
                    location = null,
                    body = String(bytes, parseCharset(conn.contentType)),
                )
            }
        }
    }

    override suspend fun getBinary(
        url: String,
        userAgent: String,
        referer: String,
        accept: String,
        maxBytes: Int,
    ): BulletinBinaryHop = CampusRequest.executeWithConnection(
        url = url,
        gateway = vpnGateway,
        detector = campusDetector,
        timeoutMs = READ_TIMEOUT_MS,
    ) { conn ->
        conn.connectTimeout = CONNECT_TIMEOUT_MS
        conn.readTimeout = READ_TIMEOUT_MS
        conn.requestMethod = "GET"
        conn.instanceFollowRedirects = false
        conn.setRequestProperty("User-Agent", userAgent)
        conn.setRequestProperty("Referer", referer)
        conn.setRequestProperty("Accept", accept)

        val code = conn.responseCode
        when {
            code in 300..399 -> BulletinBinaryHop(
                code = code,
                location = conn.getHeaderField("Location"),
                bytes = ByteArray(0),
                tooLarge = false,
            )
            code !in 200..299 -> BulletinBinaryHop(
                code = code,
                location = null,
                bytes = ByteArray(0),
                tooLarge = false,
            )
            conn.contentLengthLong > maxBytes -> BulletinBinaryHop(
                code = code,
                location = null,
                bytes = ByteArray(0),
                tooLarge = true,
            )
            else -> {
                val out = ByteArrayOutputStream()
                var exceeded = false
                conn.inputStream.use { input ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        if (out.size() + read > maxBytes) {
                            exceeded = true
                            break
                        }
                        out.write(buf, 0, read)
                    }
                }
                BulletinBinaryHop(
                    code = code,
                    location = null,
                    bytes = if (exceeded) ByteArray(0) else out.toByteArray(),
                    tooLarge = exceeded,
                )
            }
        }
    }

    override fun invalidateNetworkCache() {
        (campusDetector as? AndroidCampusNetworkDetector)?.invalidateCache()
    }

    private fun parseCharset(contentType: String?): Charset {
        val raw = contentType?.substringAfter("charset=", "")?.substringBefore(';')?.trim().orEmpty()
        return runCatching {
            if (raw.isNotEmpty()) Charset.forName(raw) else Charsets.UTF_8
        }.getOrDefault(Charsets.UTF_8)
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 12_000
        const val READ_TIMEOUT_MS = 15_000
        const val MAX_HTML_BYTES = 4 * 1024 * 1024
    }
}
