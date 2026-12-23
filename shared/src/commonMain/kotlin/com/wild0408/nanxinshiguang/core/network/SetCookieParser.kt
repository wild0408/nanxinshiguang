package com.wild0408.nanxinshiguang.core.network

private val SET_COOKIE_NAME_PREFIX = Regex("""^[!#$%&'*+\-.^_`|~0-9A-Za-z]+=""")

/**
 * 兼容 Ktor Darwin 引擎：Foundation 的 `NSHTTPURLResponse.allHeaderFields` 会把多个
 * `Set-Cookie` 响应头合并成一个逗号分隔字符串。这里只在“逗号后紧跟 cookie-name=”且
 * 不在引号内时切分，避免切断 `Expires=Wed, 21 Oct 2026 ...` 中的日期逗号。
 */
internal fun splitCombinedSetCookieHeader(raw: String): List<String> {
    val result = ArrayList<String>(2)
    var start = 0
    var inQuotes = false
    var i = 0
    while (i < raw.length) {
        val ch = raw[i]
        when {
            ch == '"' -> inQuotes = !inQuotes
            !inQuotes && (ch == ',' || ch == '\r' || ch == '\n') -> {
                val rest = raw.substring(i + 1).trimStart()
                if (SET_COOKIE_NAME_PREFIX.containsMatchIn(rest)) {
                    val part = raw.substring(start, i).trim()
                    if (part.isNotEmpty()) result += part
                    start = i + 1
                }
            }
        }
        i++
    }
    val tail = raw.substring(start).trim()
    if (tail.isNotEmpty()) result += tail
    return result
}
