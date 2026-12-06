package com.wild0408.nanxinshiguang.feature.portal.data

import android.net.Uri
import android.webkit.CookieManager
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

internal const val IDS_ORIGIN = "https://authserver.nuist.edu.cn"
internal const val IDS_LOGIN_URL = "$IDS_ORIGIN/authserver/login"
internal const val IDS_BFP_INFO_URL = "$IDS_ORIGIN/authserver/bfp/info"
internal const val IDS_CHECK_CAPTCHA_URL = "$IDS_ORIGIN/authserver/checkNeedCaptcha.htl"
internal const val IDS_GET_CAPTCHA_URL = "$IDS_ORIGIN/authserver/getCaptcha.htl"
internal const val PERSON_CENTER_SECURITY_URL = "$IDS_ORIGIN/personalInfo/personCenter/index.html#/accountsecurity"
internal const val PERSONAL_API_BASE = "$IDS_ORIGIN/personalInfo"
internal const val PERSONAL_CAPTCHA_URL = "$PERSONAL_API_BASE/captcha/checkCode"
internal const val BFP_COOKIE_NAME = "MULTIFACTOR_BROWSER_FINGERPRINT"
internal const val WIS_PER_ENC_COOKIE = "WIS_PER_ENC"
internal const val REFERER_TOKEN_COOKIE = "REFERERCE_TOKEN"
internal const val NATIVE_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36"
internal const val BINDER_LOG_TAG = "PortalNativeBinder"

/**
 * [PortalNativeBinder] 专属 HTTP 与多路径 Cookie 会话引擎，
 * 负责路径感知 Cookie 管理、WebView 持久化 Cookie 同步、设备指纹预置、验证码拉取与重定向跟随。
 */
internal class PortalNativeBinderHttpClient(
    private val json: Json,
) {
    internal data class StoredCookie(
        val name: String,
        val value: String,
        val path: String,
    )

    internal data class SimpleResp(
        val status: Int,
        val body: String,
        val location: String?,
        val url: String,
    )

    /** 按 (name, path) 维度存储 Cookie，避免 /authserver 与 /personalInfo 的同名 JSESSIONID 互相覆盖。 */
    private val cookies = linkedMapOf<Pair<String, String>, StoredCookie>()
    private val volatileCookieNames = setOf("JSESSIONID", "CASTGC", "MOD_AUTH_CAS", "route")

    fun clearCookies() {
        cookies.clear()
    }

    fun hasCookie(name: String): Boolean =
        cookies.keys.any { it.first.equals(name, ignoreCase = true) }

    fun findCookieValue(name: String): String =
        cookies.values
            .filter { it.name.equals(name, ignoreCase = true) }
            .maxByOrNull { it.path.length }
            ?.value
            .orEmpty()

    fun persistentCookies(): List<StoredCookie> =
        cookies.values
            .filter { c -> volatileCookieNames.none { it.equals(c.name, ignoreCase = true) } }
            .toList()

    fun restorePersistentCookiesIfAbsent(persistent: List<StoredCookie>) {
        persistent.forEach { c ->
            if (cookies.keys.none { it.first.equals(c.name, ignoreCase = true) }) {
                cookies[c.name to c.path] = c
            }
        }
    }

    fun cookieSummary(): String =
        cookies.values.joinToString(",") { "${it.name}@${it.path}" }

    fun persistentCookieSummary(): String =
        persistentCookies().joinToString(",") { "${it.name}@${it.path}" }

    fun dropAuthServerJSessionIds() {
        cookies.keys
            .filter { (name, path) ->
                name.equals("JSESSIONID", ignoreCase = true) &&
                    (path == "/authserver" || path.startsWith("/authserver/"))
            }
            .toList()
            .forEach { cookies.remove(it) }
    }

    fun importPersistentCookiesFromWebView() {
        runCatching {
            val cm = CookieManager.getInstance()
            var imported = 0
            val sources = listOf(
                IDS_ORIGIN to "/",
                IDS_LOGIN_URL to "/authserver",
            )
            sources.forEach { (url, defaultPath) ->
                val raw = cm.getCookie(url).orEmpty()
                raw.split(';')
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .forEach { pair ->
                        val parts = pair.split('=', limit = 2)
                        if (parts.size == 2) {
                            val name = parts[0].trim()
                            val value = parts[1].trim()
                            if (name.isNotBlank() &&
                                volatileCookieNames.none { it.equals(name, ignoreCase = true) } &&
                                cookies.keys.none { it.first.equals(name, ignoreCase = true) }
                            ) {
                                cookies[name to defaultPath] =
                                    StoredCookie(name = name, value = value, path = defaultPath)
                                imported++
                            }
                        }
                    }
            }
            AppLog.d(BINDER_LOG_TAG, "imported persistent web cookies count=$imported")
        }.onFailure { error ->
            AppLog.w(BINDER_LOG_TAG, "import web cookies failed: ${error.message}")
        }
    }

    fun syncPersistentCookiesToWebView() {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cookies.values
                .filter { cookie -> volatileCookieNames.none { it.equals(cookie.name, ignoreCase = true) } }
                .forEach { cookie ->
                    val targetUrl = if (cookie.path.startsWith("/")) "$IDS_ORIGIN${cookie.path}" else "$IDS_ORIGIN/"
                    cm.setCookie(targetUrl, "${cookie.name}=${cookie.value}; Path=${cookie.path}; Max-Age=2592000")
                }
            cm.flush()
        }
    }

    fun syncCookiesToWebView() {
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            // 按真实路径同步，避免把 /personalInfo 与 /authserver 的 JSESSIONID 混写到 Path=/；
            // 非临时会话 Cookie（如 MULTIFACTOR_BROWSER_FINGERPRINT / happyVoyage）附加 Max-Age 防止重启失效。
            cookies.values.forEach { cookie ->
                val targetUrl = if (cookie.path.startsWith("/")) "$IDS_ORIGIN${cookie.path}" else "$IDS_ORIGIN/"
                val isVolatile = volatileCookieNames.any { it.equals(cookie.name, ignoreCase = true) }
                val cookieHeader = if (isVolatile) {
                    "${cookie.name}=${cookie.value}; Path=${cookie.path}"
                } else {
                    "${cookie.name}=${cookie.value}; Path=${cookie.path}; Max-Age=2592000"
                }
                cm.setCookie(targetUrl, cookieHeader)
            }
            cm.flush()
        }
    }

    /**
     * 对齐门户 `common-header.js` 的 `generateFingerPrint()` + `setBFP()`：
     * 若当前会话未携带 `MULTIFACTOR_BROWSER_FINGERPRINT`，使用稳定的 32 位大写 MD5 设备指纹调用
     * `/authserver/bfp/info?bfp=...`，由服务端下发 HttpOnly 指纹 Cookie 并持久化同步。
     */
    fun ensureBrowserFingerprint() {
        val hasBfp = hasCookie(BFP_COOKIE_NAME)
        if (hasBfp) return
        runCatching {
            val bfp = PortalDeviceFingerprint.compute()
            val url = "$IDS_BFP_INFO_URL?bfp=$bfp&_=${System.currentTimeMillis()}"
            val resp = rawRequest(
                method = "GET",
                url = url,
                referer = IDS_LOGIN_URL,
                accept = "application/json, */*",
                xhr = true,
            )
            val acquired = hasCookie(BFP_COOKIE_NAME)
            if (!acquired) {
                cookies[BFP_COOKIE_NAME to "/"] = StoredCookie(
                    name = BFP_COOKIE_NAME,
                    value = bfp,
                    path = "/",
                )
            }
            syncPersistentCookiesToWebView()
            AppLog.d(BINDER_LOG_TAG, "browser fingerprint ready status=${resp.status} serverSet=$acquired")
        }.onFailure { error ->
            AppLog.w(BINDER_LOG_TAG, "ensureBrowserFingerprint failed: ${error.message}")
        }
    }

    fun checkNeedCaptcha(username: String): Boolean {
        val url =
            "$IDS_CHECK_CAPTCHA_URL?username=${URLEncoder.encode(username, "UTF-8")}&_=${System.currentTimeMillis()}"
        val resp = rawRequest("GET", url, accept = "application/json, */*")
        val obj = runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
        return obj?.get("isNeed")?.jsonPrimitive?.contentOrNull == "true"
    }

    fun fetchCaptchaBytes(): ByteArray {
        val url = "$IDS_GET_CAPTCHA_URL?${System.currentTimeMillis()}"
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 15_000
        conn.requestMethod = "GET"
        conn.setRequestProperty("User-Agent", NATIVE_UA)
        conn.setRequestProperty("Referer", IDS_LOGIN_URL)
        attachCookies(conn, url)
        captureCookies(conn, url)
        return conn.inputStream.use { it.readBytes() }
    }

    fun fetchRecheckCaptchaBytes(): ByteArray {
        val url = "$PERSONAL_CAPTCHA_URL?data=${System.currentTimeMillis()}"
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 15_000
        conn.requestMethod = "GET"
        conn.setRequestProperty("User-Agent", NATIVE_UA)
        conn.setRequestProperty("Referer", PERSON_CENTER_SECURITY_URL)
        conn.setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
        attachCookies(conn, url)
        captureCookies(conn, url)
        return conn.inputStream.use { it.readBytes() }
    }

    fun requestApiJson(url: String, method: String, jsonBody: String?): JsonObject? {
        val finalUrl = if (method.equals("GET", ignoreCase = true) && !url.contains("t=")) {
            val sep = if (url.contains('?')) '&' else '?'
            "$url${sep}t=${System.currentTimeMillis() / 1000L}"
        } else {
            url
        }
        val refererToken = findCookieValue(REFERER_TOKEN_COOKIE)
        val extraHeaders = if (refererToken.isNotBlank()) {
            mapOf("refererToken" to refererToken)
        } else {
            emptyMap()
        }
        val resp = rawRequest(
            method = method,
            url = finalUrl,
            body = jsonBody,
            contentType = "application/json; charset=UTF-8",
            referer = PERSON_CENTER_SECURITY_URL,
            accept = "application/json",
            xhr = true,
            extraHeaders = extraHeaders,
        )
        return runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull()
    }

    fun followGet(url: String, traceTag: String? = null): SimpleResp {
        var resp = rawRequest("GET", url)
        repeat(8) { hop ->
            if (resp.status !in 300..399) return resp
            val loc = resp.location ?: return resp
            val nextUrl = URI(resp.url).resolve(loc).toString()
            if (traceTag != null) {
                AppLog.d(
                    BINDER_LOG_TAG,
                    "$traceTag hop#$hop ${resp.status} ${resp.url.substringBefore('?')} -> ${nextUrl.substringBefore('?')}",
                )
            }
            resp = rawRequest("GET", nextUrl, referer = resp.url)
        }
        return resp
    }

    fun followPostForm(url: String, form: Map<String, String>, referer: String): SimpleResp {
        val encoded = form.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        var resp = rawRequest(
            method = "POST",
            url = url,
            body = encoded,
            contentType = "application/x-www-form-urlencoded; charset=UTF-8",
            referer = referer,
        )
        repeat(8) {
            if (resp.status !in 300..399) return resp
            val loc = resp.location ?: return resp
            val nextUrl = URI(resp.url).resolve(loc).toString()
            // 多因素校验页必须停下：继续跟随会落到 200 的挑战页，被误判为登录成功。
            if (nextUrl.contains("/authserver/reAuthCheck/", ignoreCase = true)) {
                return resp.copy(url = nextUrl)
            }
            resp = rawRequest("GET", nextUrl, referer = resp.url)
        }
        return resp
    }

    fun rawRequest(
        method: String,
        url: String,
        body: String? = null,
        contentType: String = "",
        referer: String? = null,
        accept: String = "text/html,application/xhtml+xml,*/*",
        xhr: Boolean = false,
        extraHeaders: Map<String, String> = emptyMap(),
    ): SimpleResp {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 20_000
        conn.readTimeout = 20_000
        conn.requestMethod = method
        conn.setRequestProperty("User-Agent", NATIVE_UA)
        conn.setRequestProperty("Accept", accept)
        if (xhr) conn.setRequestProperty("X-Requested-With", "XMLHttpRequest")
        if (!referer.isNullOrBlank()) conn.setRequestProperty("Referer", referer)
        extraHeaders.forEach { (k, v) -> conn.setRequestProperty(k, v) }
        attachCookies(conn, url)
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", contentType)
            conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
        }
        val status = conn.responseCode
        captureCookies(conn, url)
        val stream = if (status >= 400) conn.errorStream else conn.inputStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val loc = conn.getHeaderField("Location")
        return SimpleResp(status, text, loc, conn.url.toString())
    }

    private fun attachCookies(conn: HttpURLConnection, requestUrl: String) {
        val reqPath = runCatching { URI(requestUrl).rawPath }.getOrNull().orEmpty().ifBlank { "/" }
        val matched = cookies.values
            .filter { cookie -> pathMatches(reqPath, cookie.path) }
            .sortedByDescending { it.path.length }
            // 同名 Cookie 按更精确路径优先去重，避免把 /personalInfo 与 /authserver 的 JSESSIONID 同时发给同一接口
            .distinctBy { it.name }
        if (matched.isNotEmpty()) {
            conn.setRequestProperty("Cookie", matched.joinToString("; ") { "${it.name}=${it.value}" })
        }
    }

    private fun captureCookies(conn: HttpURLConnection, requestUrl: String) {
        val defaultPath = defaultCookiePath(requestUrl)
        conn.headerFields.entries
            .filter { it.key?.equals("Set-Cookie", ignoreCase = true) == true }
            .flatMap { it.value.orEmpty() }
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
                val normalizedPath = if (pathAttr.length > 1) pathAttr.trimEnd('/') else "/"

                val isExpired = segments.drop(1).any { attr ->
                    val trimmed = attr.trim()
                    trimmed.equals("Max-Age=0", ignoreCase = true) ||
                        (trimmed.startsWith("Max-Age=", ignoreCase = true) &&
                            (trimmed.substringAfter('=').trim().toLongOrNull() ?: 1L) <= 0L)
                }
                if (isExpired || value.isEmpty()) {
                    cookies.remove(name to normalizedPath)
                } else {
                    cookies[name to normalizedPath] = StoredCookie(name = name, value = value, path = normalizedPath)
                }
            }
    }

    private fun defaultCookiePath(requestUrl: String): String {
        val rawPath = runCatching { URI(requestUrl).rawPath }.getOrNull().orEmpty()
        if (!rawPath.startsWith("/")) return "/"
        val idx = rawPath.lastIndexOf('/')
        return if (idx <= 0) "/" else rawPath.substring(0, idx)
    }

    private fun pathMatches(requestPath: String, cookiePath: String): Boolean {
        if (cookiePath == "/") return true
        if (requestPath == cookiePath) return true
        return requestPath.startsWith("$cookiePath/")
    }
}

internal data class CasFormTokens(
    val pwdEncryptSalt: String?,
    val execution: String?,
    val lt: String?,
)

internal data class CasMultiFactorContext(
    val userId: String,
    val reAuthType: String,
    val challengeUrl: String,
    val service: String,
)

/**
 * CAS 登录页与多因素挑战页的纯 HTML/URL 解析工具。
 */
internal object PortalCasHtmlParser {
    fun extractFormTokens(html: String): CasFormTokens = CasFormTokens(
        pwdEncryptSalt = Regex("""id="pwdEncryptSalt"[^>]*value="([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() },
        execution = Regex("""id="execution"[^>]*value="([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() },
        lt = Regex("""name="lt"[^>]*value="([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1),
    )

    fun extractLoginError(html: String): String {
        val patterns = listOf(
            Regex("""id="showErrorTip"[^>]*>(.*?)</span>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
            Regex("""id="msg"[^>]*>(.*?)</span>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
        )
        for (p in patterns) {
            val raw = p.find(html)?.groupValues?.getOrNull(1)
            val clean = raw?.replace(Regex("<[^>]+>"), "")?.trim().orEmpty()
            if (clean.isNotBlank()) return clean
        }
        return ""
    }

    /** 是否落在 CAS 多因素校验流程。 */
    fun isMultiFactorUrl(url: String): Boolean =
        url.contains("/authserver/reAuthCheck/", ignoreCase = true)

    fun extractReAuthType(html: String): String =
        Regex(""""reAuthType"\s*:\s*"([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1).orEmpty()

    /** 从多因素挑战页解析 `reAuthUserId` / `reAuthType` / `service`。 */
    fun parseMultiFactorContext(challengeUrl: String, html: String): CasMultiFactorContext? {
        val userId = Regex(""""reAuthUserId"\s*:\s*"([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() } ?: return null
        val reAuthType = Regex(""""reAuthType"\s*:\s*"([^"]*)"""")
            .find(html)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() } ?: "3"
        var service = runCatching {
            Uri.parse(challengeUrl).getQueryParameter("service").orEmpty()
        }.getOrDefault("")
        if (service.isBlank()) {
            service = listOf(
                Regex("""[\"']service[\"']\s*[:=]\s*[\"']([^\"']*)"""),
                Regex("""service\\\"\s*:\s*\\\"([^\\\"]*)"""),
            ).firstNotNullOfOrNull { pattern ->
                pattern.find(html)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
            }.orEmpty()
        }
        return CasMultiFactorContext(
            userId = userId,
            reAuthType = reAuthType,
            challengeUrl = challengeUrl,
            service = service,
        )
    }

    /** `reAuthType` → 短信接口的 `authCodeTypeName`（取自 reAuth.js）。 */
    fun authCodeTypeNameOf(reAuthType: String): String = when (reAuthType) {
        "4" -> "reAuthWChatDynamicCodeType"
        "5" -> "reAuthCpdailyDynamicCodeType"
        "11" -> "reAuthEmailDynamicCodeType"
        "12" -> "reAuthDingTalkDynamicCodeType"
        "13" -> "reAuthWeLinkDynamicCodeType"
        "15" -> "reAuthWeChatServiceDynamicCodeType"
        else -> "reAuthDynamicCodeType"
    }
}
