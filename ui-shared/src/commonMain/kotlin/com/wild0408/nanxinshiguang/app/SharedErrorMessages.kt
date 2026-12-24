package com.wild0408.nanxinshiguang.app

private val NETWORK_ERROR_MARKERS = listOf(
    "kCFErrorDomainCFNetwork",
    "NSURLError",
    "Error Domain=",
    "Exception in http request",
    "Unable to resolve host",
    "Failed to connect",
    "Connection refused",
    "Connection reset",
    "Connection closed",
    "Broken pipe",
    "timeout",
    "timed out",
    "SSLHandshake",
    "TLS",
    "proxy",
    "Domain=",
    "java.net.",
    "java.io.",
    "io.ktor",
    "UnknownHost",
    "SocketTimeout",
)

/**
 * 将底层网络/框架异常转换为简短中文提示，避免把 CFNetwork / Ktor 原始堆栈文案直接暴露到页面。
 */
internal fun friendlyErrorMessage(error: Throwable?, fallback: String): String {
    return friendlyErrorMessageText(error?.message, fallback)
}

internal fun friendlyErrorMessageText(message: String?, fallback: String): String {
    val raw = message?.trim().orEmpty()
    if (raw.isEmpty()) return fallback
    if (NETWORK_ERROR_MARKERS.any { raw.contains(it, ignoreCase = true) }) {
        return "网络连接失败，请检查网络后重试"
    }
    val hasChinese = raw.any { it.code in 0x4E00..0x9FFF }
    return if (hasChinese) raw else fallback
}
