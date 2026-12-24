package com.wild0408.nanxinshiguang.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.cio.CIO
import io.ktor.client.engine.cio.endpoint
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.security.KeyStore
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

private const val AIA_EXTENSION_OID = "1.3.6.1.5.5.7.1.1"
private const val MAX_AIA_CERT_BYTES = 32 * 1024
private const val AIA_CONNECT_TIMEOUT_MS = 4_000
private const val AIA_READ_TIMEOUT_MS = 4_000
private const val MAX_CHAIN_DEPTH = 8

private val caIssuersOidBytes = byteArrayOf(0x2B, 0x06, 0x01, 0x05, 0x05, 0x07, 0x30, 0x02)
private val fetchedIntermediates = ConcurrentHashMap<String, X509Certificate>()

internal actual fun createPlatformHttpClient(
    keepAliveMs: Long?,
    connectAttempts: Int?,
    proxyPort: Int?,
    configure: HttpClientConfig<*>.() -> Unit,
): HttpClient = HttpClient(CIO) {
    configure()
    engine {
        // 部分校园站点（如 icard.nuist.edu.cn）只下发叶子证书，缺少中间证书；
        // JDK 不会像浏览器一样自动拉取 AIA，需在保持严格校验的前提下补全证书链。
        https {
            trustManager = PlatformTrustManager
        }
        if (keepAliveMs != null || connectAttempts != null) {
            endpoint {
                keepAliveMs?.let { keepAliveTime = it }
                connectAttempts?.let { this.connectAttempts = it }
            }
        }
    }
}

private object PlatformTrustManager : X509TrustManager {
    private val delegate: X509TrustManager by lazy {
        val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        factory.init(null as KeyStore?)
        factory.trustManagers.filterIsInstance<X509TrustManager>().firstOrNull()
            ?: error("未找到系统 X509TrustManager")
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = delegate.acceptedIssuers

    override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {
        delegate.checkClientTrusted(chain, authType)
    }

    override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
        try {
            delegate.checkServerTrusted(chain, authType)
        } catch (firstError: CertificateException) {
            val augmented = augmentChainWithAia(chain) ?: throw firstError
            delegate.checkServerTrusted(augmented, authType)
        }
    }
}

private fun augmentChainWithAia(chain: Array<X509Certificate>): Array<X509Certificate>? {
    if (chain.isEmpty()) return null
    val result = chain.toMutableList()
    while (result.size < MAX_CHAIN_DEPTH) {
        val current = result.last()
        if (current.subjectX500Principal == current.issuerX500Principal) break
        if (result.dropLast(1).any { it.subjectX500Principal == current.issuerX500Principal }) break
        val issuer = fetchIssuerFromAia(current) ?: break
        result.add(issuer)
    }
    return if (result.size > chain.size) result.toTypedArray() else null
}

private fun fetchIssuerFromAia(cert: X509Certificate): X509Certificate? {
    for (url in extractAiaIssuerUrls(cert)) {
        val candidate = fetchAiaCertificate(url) ?: continue
        if (candidate.subjectX500Principal != cert.issuerX500Principal) continue
        if (runCatching { cert.verify(candidate.publicKey) }.isFailure) continue
        return candidate
    }
    return null
}

private fun fetchAiaCertificate(url: String): X509Certificate? {
    fetchedIntermediates[url]?.let { return it }
    val connection = runCatching {
        val uri = URI(url)
        if (uri.scheme != "http" && uri.scheme != "https") return@runCatching null
        uri.toURL().openConnection() as? HttpURLConnection
    }.getOrNull() ?: return null
    return try {
        connection.connectTimeout = AIA_CONNECT_TIMEOUT_MS
        connection.readTimeout = AIA_READ_TIMEOUT_MS
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("Accept", "application/pkix-cert, application/x-x509-ca-cert, */*")
        val bytes = connection.inputStream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                output.write(buffer, 0, read)
                if (output.size() > MAX_AIA_CERT_BYTES) return null
            }
            output.toByteArray()
        }
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(bytes)) as? X509Certificate
        cert?.also { fetchedIntermediates[url] = it }
    } catch (_: Exception) {
        null
    } finally {
        connection.disconnect()
    }
}

private fun extractAiaIssuerUrls(cert: X509Certificate): List<String> {
    val extension = cert.getExtensionValue(AIA_EXTENSION_OID) ?: return emptyList()
    return runCatching {
        val outer = DerReader(extension).readElement()
        if (outer.tag != 0x04) return@runCatching emptyList()
        val sequence = DerReader(outer.value).readElement()
        if (sequence.tag != 0x30) return@runCatching emptyList()
        val urls = mutableListOf<String>()
        val descriptions = DerReader(sequence.value)
        while (descriptions.hasRemaining()) {
            val description = descriptions.readElement()
            if (description.tag != 0x30) continue
            val fields = DerReader(description.value)
            if (!fields.hasRemaining()) continue
            val method = fields.readElement()
            if (method.tag != 0x06 || !method.value.contentEquals(caIssuersOidBytes)) continue
            if (!fields.hasRemaining()) continue
            val location = fields.readElement()
            if (location.tag == 0x86) {
                val url = location.value.toString(Charsets.US_ASCII).trim()
                if (url.startsWith("http://") || url.startsWith("https://")) urls.add(url)
            }
        }
        urls
    }.getOrDefault(emptyList())
}

private class DerReader(private val bytes: ByteArray) {
    private var offset = 0

    fun hasRemaining(): Boolean = offset < bytes.size

    fun readElement(): DerElement {
        require(offset + 2 <= bytes.size) { "DER 数据截断" }
        val tag = bytes[offset++].toInt() and 0xFF
        var length = bytes[offset++].toInt() and 0xFF
        if (length and 0x80 != 0) {
            val count = length and 0x7F
            require(count in 1..4) { "不支持的 DER 长度编码" }
            length = 0
            repeat(count) {
                require(offset < bytes.size) { "DER 长度截断" }
                length = (length shl 8) or (bytes[offset++].toInt() and 0xFF)
            }
        }
        require(length >= 0 && offset + length <= bytes.size) { "DER 内容截断" }
        val value = bytes.copyOfRange(offset, offset + length)
        offset += length
        return DerElement(tag, value)
    }
}

private data class DerElement(
    val tag: Int,
    val value: ByteArray,
)
