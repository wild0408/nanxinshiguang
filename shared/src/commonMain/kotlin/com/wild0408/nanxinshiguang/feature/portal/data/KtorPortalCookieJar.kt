package com.wild0408.nanxinshiguang.feature.portal.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.network.splitCombinedSetCookieHeader
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import com.wild0408.nanxinshiguang.core.storage.SecureVault
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnHttpRoute
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.URLBuilder
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.Path

private const val TRUSTED_COOKIES_FILE = "portal_trusted_cookies_kmp_v1.json"

@Serializable
internal data class KtorStoredCookie(
    val name: String,
    val value: String,
    val path: String = "/",
    val host: String = "authserver.nuist.edu.cn",
)

@Serializable
private data class EncryptedTrustedCookiesEnvelope(
    val ciphertext: String = "",
    val iv: String = "",
)

@Serializable
private data class TrustedCookiesPayload(
    val cookies: List<KtorStoredCookie> = emptyList(),
)

internal data class KtorSimpleResponse(
    val status: Int,
    val body: String,
    val location: String?,
    val url: String,
)

/**
 * 跨平台路径感知 Cookie 容器与持久化信任设备 Cookie 存取（供 [KtorPortalNativeBinder] 与 [KtorPortalSession] 共用）。
 *
 * 按 `(name, path)` 维度隔离 Cookie，避免 `/authserver` 与 `/personalInfo` 同名 `JSESSIONID` 覆盖；
 * 持久化 `MULTIFACTOR_BROWSER_FINGERPRINT`、`happyVoyage` 等非会话 Cookie，避免桌面/iOS/鸿蒙重复触发短信多因素校验。
 */
internal class KtorPortalCookieJar(
    filesDir: Path? = null,
    private val secureVault: SecureVault? = null,
    dispatchers: AppDispatchers = DefaultAppDispatchers,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val persistentStore = if (filesDir != null && secureVault != null) {
        JsonFileStore.fromPath(
            path = filesDir / TRUSTED_COOKIES_FILE,
            serializer = EncryptedTrustedCookiesEnvelope.serializer(),
            dispatchers = dispatchers,
            logTag = "KtorPortalCookieJar",
        )
    } else {
        null
    }

    private val mutex = Mutex()
    private val cookies = MutableStateFlow<Map<Triple<String, String, String>, KtorStoredCookie>>(emptyMap())
    private val volatileCookieNames = setOf("JSESSIONID", "CASTGC", "MOD_AUTH_CAS", "route")

    fun clear() {
        cookies.value = emptyMap()
    }

    fun hasCookie(name: String): Boolean =
        cookies.value.keys.any { it.first.equals(name, ignoreCase = true) }

    fun findValue(name: String, host: String = "authserver.nuist.edu.cn"): String =
        run {
            val expectedHost = normalizeHost(host)
            cookies.value.values
                .filter { normalizeHost(it.host) == expectedHost && it.name.equals(name, ignoreCase = true) }
                .maxByOrNull { it.path.length }
                ?.value
                .orEmpty()
        }

    fun setCookie(name: String, value: String, path: String = "/") {
        val norm = normalizePath(path)
        val host = normalizeHost("authserver.nuist.edu.cn")
        cookies.update { it + (Triple(name, norm, host) to KtorStoredCookie(name = name, value = value, path = norm, host = host)) }
    }

    fun removeByName(name: String) {
        cookies.update { jar -> jar.filterKeys { !it.first.equals(name, ignoreCase = true) } }
    }

    fun dropAuthServerJSessionIds() {
        cookies.update { jar ->
            jar.filterKeys { (name, path, host) ->
                !(normalizeHost(host) == DEFAULT_HOST && name.equals("JSESSIONID", ignoreCase = true) &&
                    (path == "/authserver" || path.startsWith("/authserver/")))
            }
        }
    }

    fun persistentCookies(): List<KtorStoredCookie> =
        cookies.value.values
            .filter { c -> normalizeHost(c.host) == DEFAULT_HOST && volatileCookieNames.none { it.equals(c.name, ignoreCase = true) } }
            .toList()

    fun restorePersistentIfAbsent(list: List<KtorStoredCookie>) {
        cookies.update { jar ->
            list.filter { normalizeHost(it.host) == DEFAULT_HOST }.associate { c ->
                val path = normalizePath(c.path)
                val host = normalizeHost(c.host)
                Triple(c.name, path, host) to c.copy(path = path, host = host)
            } + jar
        }
    }

    suspend fun loadPersistedTrustedCookies() {
        val store = persistentStore ?: return
        val vault = secureVault ?: return
        mutex.withLock {
            val env = store.readOrNull() ?: return
            if (env.ciphertext.isBlank() || env.iv.isBlank()) return
            val plain = vault.decrypt(env.ciphertext, env.iv) ?: return
            val parsed = runCatching { json.decodeFromString<TrustedCookiesPayload>(plain) }.getOrNull() ?: return
            restorePersistentIfAbsent(parsed.cookies)
        }
    }

    suspend fun savePersistedTrustedCookies() {
        val store = persistentStore ?: return
        val vault = secureVault ?: return
        val toSave = persistentCookies()
        if (toSave.isEmpty()) return
        mutex.withLock {
            val plain = json.encodeToString(TrustedCookiesPayload(toSave))
            val enc = vault.encrypt(plain) ?: return
            store.write(EncryptedTrustedCookiesEnvelope(ciphertext = enc.encryptedData, iv = enc.iv))
        }
    }

    fun headerForUrl(requestUrl: String): String? {
        val url = Url(requestUrl)
        if (url.protocol.name != "https") return null
        val reqPath = url.encodedPath.ifBlank { "/" }
        val reqHost = normalizeHost(url.host)
        val matched = cookies.value.values
            .filter { cookie -> normalizeHost(cookie.host) == reqHost && pathMatches(reqPath, cookie.path) }
            .sortedByDescending { it.path.length }
            .distinctBy { it.name }
        if (matched.isEmpty()) return null
        return matched.joinToString("; ") { "${it.name}=${it.value}" }
    }

    fun captureSetCookieHeaders(setCookies: List<String>, requestUrl: String) {
        val host = normalizeHost(Url(requestUrl).host)
        val defaultPath = defaultCookiePath(requestUrl)
        setCookies
            .flatMap(::splitCombinedSetCookieHeader)
            .forEach { raw ->
            val segments = raw.split(';')
            val pair = segments.firstOrNull()?.split('=', limit = 2) ?: return@forEach
            if (pair.size != 2) return@forEach
            val name = pair[0].trim()
            val value = pair[1].trim()
            if (name.isBlank()) return@forEach

            val pathAttr = segments.drop(1)
                .map { it.trim() }
                .firstOrNull { it.startsWith("path=", ignoreCase = true) }
                ?.substringAfter('=')
                ?.trim()
                ?.takeIf { it.startsWith("/") }
                ?: defaultPath
            val normalizedPath = normalizePath(pathAttr)

            val isExpired = segments.drop(1).any { attr ->
                val trimmed = attr.trim()
                trimmed.equals("Max-Age=0", ignoreCase = true) ||
                    (trimmed.startsWith("Max-Age=", ignoreCase = true) &&
                        (trimmed.substringAfter('=').trim().toLongOrNull() ?: 1L) <= 0L)
            }
            if (isExpired || value.isEmpty()) {
                cookies.update { it - Triple(name, normalizedPath, host) }
            } else {
                cookies.update { it + (Triple(name, normalizedPath, host) to KtorStoredCookie(name = name, value = value, path = normalizedPath, host = host)) }
            }
        }
    }

    fun cookieNamesSummary(): String =
        cookies.value.values.map { "${it.name}@${it.path}" }.sorted().joinToString(",")

    fun snapshotFlat(): Map<String, String> =
        cookies.value.values.associate { it.name to it.value }

    private fun normalizePath(raw: String): String {
        val trimmed = raw.trim().ifBlank { "/" }
        return if (trimmed.length > 1) trimmed.trimEnd('/') else "/"
    }

    private fun defaultCookiePath(requestUrl: String): String {
        val rawPath = runCatching { Url(requestUrl).encodedPath }.getOrNull().orEmpty()
        if (!rawPath.startsWith("/")) return "/"
        val idx = rawPath.lastIndexOf('/')
        return if (idx <= 0) "/" else rawPath.substring(0, idx)
    }

    private fun pathMatches(requestPath: String, cookiePath: String): Boolean {
        if (cookiePath == "/") return true
        if (requestPath == cookiePath) return true
        return requestPath.startsWith("$cookiePath/")
    }

    private fun normalizeHost(raw: String): String = raw.trim().trimEnd('.').lowercase()

    private companion object {
        const val DEFAULT_HOST = "authserver.nuist.edu.cn"
    }
}

internal fun resolveRelativeUrl(baseUrl: String, location: String): String {
    val trimmed = location.trim()
    if (trimmed.isEmpty()) return baseUrl
    if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
        return trimmed
    }
    val base = Url(baseUrl)
    val origin = buildString {
        append(base.protocol.name).append("://").append(base.host)
        if (base.port != base.protocol.defaultPort) append(':').append(base.port)
    }
    if (trimmed.startsWith("#")) {
        return baseUrl.substringBefore('#') + trimmed
    }
    if (trimmed.startsWith("?")) {
        return baseUrl.substringBefore('#').substringBefore('?') + trimmed
    }
    if (trimmed.startsWith("//")) {
        return "${base.protocol.name}:$trimmed"
    }
    val rawPath = if (trimmed.startsWith("/")) {
        trimmed
    } else {
        val baseDir = base.encodedPath.substringBeforeLast('/', "")
        "$baseDir/$trimmed"
    }
    val suffixIndex = rawPath.indexOfAny(charArrayOf('?', '#'))
    val pathPart = if (suffixIndex >= 0) rawPath.substring(0, suffixIndex) else rawPath
    val suffix = if (suffixIndex >= 0) rawPath.substring(suffixIndex) else ""
    val normalizedPath = normalizeUrlPath(pathPart)
    return origin + normalizedPath + suffix
}

internal fun normalizeUrlPath(path: String): String {
    val leadingSlash = path.startsWith("/")
    val output = ArrayList<String>()
    for (segment in path.split('/')) {
        when (segment) {
            "", "." -> Unit
            ".." -> if (output.isNotEmpty()) output.removeAt(output.lastIndex)
            else -> output.add(segment)
        }
    }
    val joined = output.joinToString("/")
    val prefix = if (leadingSlash) "/" else ""
    val result = prefix + joined
    return when {
        result.isEmpty() -> "/"
        path.endsWith("/") && !result.endsWith("/") -> "$result/"
        else -> result
    }
}

internal fun encodeUrlForm(form: Map<String, String>): String =
    form.entries.joinToString("&") { (k, v) ->
        "${k.encodeURLParameter()}=${v.encodeURLParameter()}"
    }

internal fun encodeCasServiceParam(serviceUrl: String): String =
    serviceUrl.encodeURLParameter().replace("%3A", ":").replace("%2F", "/")

internal suspend fun HttpClient.executePortalRequest(
    cookieJar: KtorPortalCookieJar,
    method: HttpMethod,
    url: String,
    userAgent: String,
    body: String? = null,
    contentTypeHeader: ContentType? = null,
    referer: String? = null,
    origin: String? = null,
    accept: String = "text/html,application/xhtml+xml,*/*",
    xhr: Boolean = false,
    extraHeaders: Map<String, String> = emptyMap(),
    route: CampusVpnHttpRoute? = null,
): KtorSimpleResponse {
    suspend fun perform(client: HttpClient): KtorSimpleResponse {
        val response = client.request(url) {
            this.method = method
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Accept, accept)
            if (xhr) header("X-Requested-With", "XMLHttpRequest")
            if (!referer.isNullOrBlank()) header(HttpHeaders.Referrer, referer)
            if (!origin.isNullOrBlank()) header(HttpHeaders.Origin, origin)
            cookieJar.headerForUrl(url)?.let { header(HttpHeaders.Cookie, it) }
            extraHeaders.forEach { (k, v) -> header(k, v) }
            if (body != null) {
                if (contentTypeHeader != null) contentType(contentTypeHeader)
                setBody(body)
            }
        }
        cookieJar.captureSetCookieHeaders(response.headers.getAll(HttpHeaders.SetCookie).orEmpty(), url)
        val loc = response.headers[HttpHeaders.Location]
        val text = response.bodyAsText()
        return KtorSimpleResponse(
            status = response.status.value,
            body = text,
            location = loc,
            url = url,
        )
    }
    return if (route != null) route.execute(url, this) { perform(it) } else perform(this)
}

internal suspend fun HttpClient.executePortalBytes(
    cookieJar: KtorPortalCookieJar,
    url: String,
    userAgent: String,
    referer: String,
    accept: String = "image/avif,image/webp,image/apng,image/*,*/*;q=0.8",
    route: CampusVpnHttpRoute? = null,
): ByteArray {
    suspend fun perform(client: HttpClient): ByteArray {
        val response = client.request(url) {
            this.method = HttpMethod.Get
            header(HttpHeaders.UserAgent, userAgent)
            header(HttpHeaders.Referrer, referer)
            header(HttpHeaders.Accept, accept)
            cookieJar.headerForUrl(url)?.let { header(HttpHeaders.Cookie, it) }
        }
        cookieJar.captureSetCookieHeaders(response.headers.getAll(HttpHeaders.SetCookie).orEmpty(), url)
        return response.readRawBytes()
    }
    return if (route != null) route.execute(url, this) { perform(it) } else perform(this)
}

internal fun extractUrlQueryParam(url: String, name: String): String? =
    runCatching { URLBuilder(url).parameters[name] }.getOrNull()
