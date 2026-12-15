package com.wild0408.nanxinshiguang.feature.portal.data

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class PortalQrConfirmSpec(
    val actionUrl: String,
    val method: String,
    val fields: Map<String, String>,
)

object PortalQrHelper {
    private const val ALLOWED_HOST = "authserver.nuist.edu.cn"
    private const val QR_CONFIRM_PATH = "/authserver/qrCode/qrCodeConfirm.do"

    /**
     * 校验扫码内容是否为南信大统一身份认证电脑端登录二维码，并提取 uuid。
     * 严格限定主机名为 authserver.nuist.edu.cn，避免任意外链误触发鉴权。
     */
    fun extractNuistQrUuid(rawQrText: String): String? {
        val trimmed = rawQrText.trim()
        if (trimmed.isEmpty()) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (host != ALLOWED_HOST) return null
        val path = uri.path.orEmpty().lowercase()
        if (!path.contains("qrcode")) return null
        val query = uri.rawQuery.orEmpty()
        for (pair in query.split('&')) {
            val parts = pair.split('=', limit = 2)
            if (parts.size == 2 && parts[0].equals("uuid", ignoreCase = true)) {
                val value = runCatching {
                    URLDecoder.decode(parts[1], StandardCharsets.UTF_8.name())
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

    fun fetchQrStatusSync(uuid: String): String? = runCatching {
        val url = "https://$ALLOWED_HOST/authserver/qrCode/getStatus.htl?ts=${System.currentTimeMillis()}&uuid=$uuid"
        val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        try {
            conn.connectTimeout = 5_000
            conn.readTimeout = 5_000
            conn.requestMethod = "GET"
            conn.inputStream.bufferedReader().use { it.readText().trim() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    fun buildQrConfirmSpec(): PortalQrConfirmSpec = PortalQrConfirmSpec(
        actionUrl = "https://$ALLOWED_HOST$QR_CONFIRM_PATH",
        method = "GET",
        fields = linkedMapOf("uuid" to "", "gid" to ""),
    )

    /**
     * 解析确认页内的确认入口（兼容表单与页面内联脚本 `confirmLogin()`）。
     */
    fun parseQrConfirmSpec(landedUrl: String, html: String, uuid: String): PortalQrConfirmSpec? {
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
        val actionUrl = runCatching { URI("https://$ALLOWED_HOST").resolve(pathWithContext).toString() }
            .getOrNull()
            ?: return null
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
        return PortalQrConfirmSpec(
            actionUrl = actionUrl,
            method = "GET",
            fields = fields,
        )
    }

    /**
     * 从 qrCodeLogin.do 返回的确认页 HTML 中解析确认登录表单（若存在）。
     */
    fun parseQrConfirmForm(landedUrl: String, html: String, uuid: String): PortalQrConfirmSpec? {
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
                    runCatching { URI(landedUrl).resolve(rawAction).toString() }.getOrDefault(landedUrl)
                }
                return PortalQrConfirmSpec(actionUrl = actionUrl, method = method, fields = fields)
            }
        }
        return null
    }
}
