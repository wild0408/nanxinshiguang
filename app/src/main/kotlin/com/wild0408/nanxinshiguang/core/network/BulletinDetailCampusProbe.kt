package com.wild0408.nanxinshiguang.core.network

import com.wild0408.nanxinshiguang.core.common.AppLog
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/**
 * 校园网判定的实际策略：**用公告详情页是否被重定向到认证页来判断**。
 *
 * 依据（已由项目维护者确认）：
 * - `https://bulletin.nuist.edu.cn/` 首页校内校外都能访问，不能作为判据；
 * - 但**公告详情页**校外会被重定向到
 *   `https://bulletin.nuist.edu.cn/system/resource/code/auth/auth.htm`，
 *   校内才能返回真实内容。
 *
 * 实现要点：**不硬编码文章 ID**。先取一个列表页，从中解析出当前真实存在的
 * 详情链接再探测——否则文章下架后探测会一直 404，判定永久失效。
 */
internal object BulletinDetailCampusProbe {

    private const val TAG = "CampusProbe"

    /** 认证跳转地址的特征片段。 */
    private const val AUTH_MARKER = "/system/resource/code/auth/auth.htm"

    /**
     * 入口列表页。
     *
     * 不能用站点首页：首页是跳板页，HTML 里没有文章链接。
     * 这里用「教学考试」分类页（`jxks.htm`），与公告客户端实际抓取的一致。
     */
    private const val LIST_URL = "https://bulletin.nuist.edu.cn/jxks.htm"

    /** 从列表页 HTML 中提取详情页链接（兼容 /info/x/y.htm 与 wbnewsid 两种形式）。 */
    private val DETAIL_HREF_REGEX = Regex(
        """href="([^"]*(?:/info/\d+/\d+\.htm|wbnewsid=\d+)[^"]*)"""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * 执行一次探测。
     *
     * @param timeoutMs 单跳超时；总耗时会因重定向跳数放大，故取值偏小
     */
    fun detect(timeoutMs: Int = 4_000): CampusNetworkState {
        return try {
            val detailUrl = findDetailUrl(timeoutMs)
            if (detailUrl == null) {
                AppLog.i(TAG, "unknown (no detail link found)")
                return CampusNetworkState.Unknown
            }
            followAndJudge(detailUrl, timeoutMs)
        } catch (e: Throwable) {
            AppLog.i(TAG, "unknown (${e::class.simpleName}: ${e.message})")
            CampusNetworkState.Unknown
        }
    }

    /** 从入口列表页抓一条真实的详情链接；校外访问列表页也拿得到链接。 */
    private fun findDetailUrl(timeoutMs: Int): String? {
        val html = readText(LIST_URL, timeoutMs) ?: return null
        val match = DETAIL_HREF_REGEX.find(html) ?: return null
        val href = match.groupValues[1]
        if (href.isBlank()) return null
        return runCatching { URI(LIST_URL).resolve(href).toString() }.getOrNull()
    }

    /** 跟随详情页重定向，看是否落到认证页。 */
    private fun followAndJudge(startUrl: String, timeoutMs: Int): CampusNetworkState {
        var url = startUrl
        var hops = 0
        while (hops < MAX_HOPS) {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
                setRequestProperty("User-Agent", USER_AGENT)
            }
            val code = try {
                conn.responseCode
            } finally {
                // 只需要状态码与 Location
            }
            val location = conn.getHeaderField("Location").orEmpty()
            conn.disconnect()

            if (location.contains(AUTH_MARKER, ignoreCase = true)) {
                AppLog.i(TAG, "off-campus (auth redirect, hop=$hops, from=$url)")
                return CampusNetworkState.OffCampus
            }
            if (code in 300..399 && location.isNotEmpty()) {
                url = runCatching { URI(url).resolve(location).toString() }.getOrDefault(url)
                hops++
                continue
            }
            if (code in 200..399) {
                AppLog.i(TAG, "on-campus (http $code, hop=$hops)")
                return CampusNetworkState.OnCampus
            }
            // 404 等：探测页可能已下架，不能据此判定校外
            AppLog.i(TAG, "unknown (http $code, hop=$hops, url=$url)")
            return CampusNetworkState.Unknown
        }
        AppLog.i(TAG, "unknown (too many redirects)")
        return CampusNetworkState.Unknown
    }

    private fun readText(url: String, timeoutMs: Int): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            requestMethod = "GET"
            setRequestProperty("User-Agent", USER_AGENT)
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader().use { it.readText().take(MAX_HTML_CHARS) }
        } finally {
            conn.disconnect()
        }
    }

    private const val MAX_HOPS = 5
    private const val MAX_HTML_CHARS = 512 * 1024
    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android) NanxinShiguang"
}
