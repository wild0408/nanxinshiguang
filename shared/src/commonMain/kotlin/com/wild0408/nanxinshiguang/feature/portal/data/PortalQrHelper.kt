package com.wild0408.nanxinshiguang.feature.portal.data

import io.ktor.http.Url
import io.ktor.http.decodeURLQueryComponent

/**
 * 扫码登录确认请求规格（GET/POST 地址与表单字段）。
 *
 * 命名刻意带 `Ktor` 前缀，避免与 Android 宿主模块中同包的旧实现产生类名冲突。
 */
data class KtorPortalQrConfirmSpec(
    val actionUrl: String,
    val method: String,
    val fields: Map<String, String>,
)

typealias PortalQrConfirmSpec = KtorPortalQrConfirmSpec
typealias PortalQrHelper = KtorPortalQrHelper

sealed interface KtorPortalQrScanResult {
    data class ReadyToConfirm(
        val uuid: String,
        val landedUrl: String,
        val landedHtml: String,
        val confirmSpec: KtorPortalQrConfirmSpec?,
    ) : KtorPortalQrScanResult

    data class NotLoggedIn(val message: String) : KtorPortalQrScanResult
    data class NetworkError(val message: String) : KtorPortalQrScanResult
    data class Error(val message: String) : KtorPortalQrScanResult
}

sealed interface KtorPortalQrConfirmResult {
    data class Success(val message: String) : KtorPortalQrConfirmResult
    data class Error(val message: String) : KtorPortalQrConfirmResult
}

/**
 * 南信大统一身份认证电脑端登录二维码解析工具（跨平台共享，不依赖 Android API）。
 *
 * 逻辑与 Android `PortalQrHelper` 对齐：严格限定主机 `authserver.nuist.edu.cn`，
 * 避免任意链接误触发确认登录。
 */
object KtorPortalQrHelper {
    private const val ALLOWED_HOST = "authserver.nuist.edu.cn"
    private const val QR_CONFIRM_PATH = "/authserver/qrCode/qrCodeConfirm.do"

    /**
     * 校验扫码内容是否为南信大统一身份认证电脑端登录二维码，并提取 uuid。
     * 严格限定主机名为 authserver.nuist.edu.cn，且路径包含 `qrcode`。
     */
    fun extractNuistQrUuid(rawQrText: String): String? {
        val trimmed = rawQrText.trim()
        if (trimmed.isEmpty()) return null
        val uri = runCatching { Url(trimmed) }.getOrNull() ?: return null
        val host = uri.host.lowercase()
        if (host != ALLOWED_HOST) return null
        val path = uri.encodedPath.lowercase()
        if (!path.contains("qrcode")) return null
        val rawQuery = uri.encodedQuery
        for (pair in rawQuery.split('&')) {
            val parts = pair.split('=', limit = 2)
            if (parts.size == 2 && parts[0].equals("uuid", ignoreCase = true)) {
                val value = runCatching {
                    parts[1].decodeURLQueryComponent()
                }.getOrDefault(parts[1]).trim()
                if (value.isNotBlank() && value.none { it == '&' || it == '?' || it == '#' || it.isWhitespace() }) {
                    return value
                }
            }
        }
        return null
    }

    fun buildQrLoginServiceUrl(uuid: String): String =
        "https://$ALLOWED_HOST/authserver/qrCode/qrCodeLogin.do?uuid=$uuid"

    fun buildQrConfirmSpec(): KtorPortalQrConfirmSpec = KtorPortalQrConfirmSpec(
        actionUrl = "https://$ALLOWED_HOST$QR_CONFIRM_PATH",
        method = "GET",
        fields = linkedMapOf("uuid" to "", "gid" to ""),
    )

    /**
     * 解析确认页内的确认入口（兼容表单与页面内联脚本 `confirmLogin()`）。
     */
    fun parseQrConfirmSpec(
        landedUrl: String,
        html: String,
        uuid: String,
    ): KtorPortalQrConfirmSpec? {
        parseQrConfirmForm(landedUrl, html, uuid)?.let { return it }
        val contextPath = Regex("""contextPath\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1).orEmpty().trim()
        val rawPath = Regex("""url\s*:\s*contextPath\s*\+\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
            ?: Regex("""url\s*:\s*["']([^"']*qrCodeConfirm\.do[^"']*)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)
            ?: return null
        val pathWithContext = when {
            rawPath.startsWith("https://", ignoreCase = true) -> rawPath
            rawPath.startsWith("http://", ignoreCase = true) -> return null
            contextPath.isNotBlank() && !rawPath.startsWith(contextPath, ignoreCase = true) ->
                "${contextPath.trimEnd('/')}/${rawPath.trimStart('/')}"
            else -> rawPath
        }
        val actionUrl = runCatching {
            resolveRelativeUrl("https://$ALLOWED_HOST/", pathWithContext)
        }.getOrNull() ?: return null
        if (!actionUrl.startsWith("https://$ALLOWED_HOST/", ignoreCase = true)) return null
        val dataBody = Regex("""data\s*:\s*\{([^}]*)\}""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1).orEmpty()
        val fields = linkedMapOf<String, String>()
        Regex("""["']?(uuid|gid)["']?\s*:\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
            .findAll(dataBody).forEach { match ->
                fields[match.groupValues[1]] = match.groupValues[2]
            }
        if ("uuid" !in fields) fields["uuid"] = ""
        if ("gid" !in fields) fields["gid"] = ""
        return KtorPortalQrConfirmSpec(
            actionUrl = actionUrl,
            method = "GET",
            fields = fields,
        )
    }

    /**
     * 从 qrCodeLogin.do 返回的确认页 HTML 中解析确认登录表单（若存在）。
     */
    fun parseQrConfirmForm(
        landedUrl: String,
        html: String,
        uuid: String,
    ): KtorPortalQrConfirmSpec? {
        val formMatch = Regex(
            """<form\b([^>]*)>([\s\S]*?)</form>""",
            setOf(RegexOption.IGNORE_CASE),
        ).find(html)
        if (formMatch != null) {
            val attrs = formMatch.groupValues[1]
            val body = formMatch.groupValues[2]
            val rawAction = Regex("""action=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
                .find(attrs)?.groupValues?.getOrNull(1).orEmpty().trim()
            val method = Regex("""method=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
                .find(attrs)?.groupValues?.getOrNull(1)?.uppercase()?.ifBlank { "POST" } ?: "POST"
            val fields = linkedMapOf<String, String>()
            Regex("""<input\b([^>]*)>""", RegexOption.IGNORE_CASE).findAll(body).forEach { m ->
                val inputAttrs = m.groupValues[1]
                val name = Regex("""name=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                    .find(inputAttrs)?.groupValues?.getOrNull(1).orEmpty()
                if (name.isNotBlank()) {
                    val value = Regex("""value=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
                        .find(inputAttrs)?.groupValues?.getOrNull(1).orEmpty()
                    fields[name] = value
                }
            }
            if (fields.isNotEmpty() || rawAction.isNotBlank()) {
                if ("uuid" !in fields) fields["uuid"] = uuid
                val actionUrl = if (rawAction.isBlank()) {
                    landedUrl
                } else {
                    runCatching { resolveRelativeUrl(landedUrl, rawAction) }.getOrDefault(landedUrl)
                }
                return KtorPortalQrConfirmSpec(actionUrl = actionUrl, method = method, fields = fields)
            }
        }
        return null
    }
}
