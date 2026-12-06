package com.wild0408.nanxinshiguang.feature.campusmap.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.math.roundToInt

/**
 * 南信大官方校园地图（https://map.nuist.edu.cn/）公开 HTTPS 客户端。
 */
@Single
class CampusMapClient {

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 12_000
        private const val MAX_PHOTO_BYTES = 8 * 1024 * 1024L
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }

    suspend fun fetchMainCampusPois(): List<CampusPoi> = withContext(Dispatchers.IO) {
        val text = getText("${CampusMapProjection.BASE_URL}apis/gis_poi_list")
        CampusMapParser.parseMainCampusPois(text)
    }

    suspend fun fetchWalkRoute(
        from: CampusMapPoint,
        fromLabel: String,
        toPoi: CampusPoi,
    ): CampusWalkRoute? = withContext(Dispatchers.IO) {
        val url = "${CampusMapProjection.BASE_URL}GetRoute?type=walk" +
            "&x1=${from.x.roundToInt()}&y1=${from.y.roundToInt()}" +
            "&x2=${toPoi.x.roundToInt()}&y2=${toPoi.y.roundToInt()}&source=mobile"
        val text = getText(url)
        CampusMapParser.parseWalkRoute(text, fromLabel, toPoi)
    }

    suspend fun convertGpsToPixel(lng: Double, lat: Double): CampusMapPoint? = withContext(Dispatchers.IO) {
        val url = "${CampusMapProjection.BASE_URL}langlat2xy?lng=$lng&lat=$lat"
        val text = getText(url)
        CampusMapParser.parseLngLatToPixel(text)
    }

    /**
     * 拉取单张瓦片字节；校园边界外的空白区域官网返回 404，直接返回 null 供缓存层标记。
     * 注意：正常读完流后不调用 disconnect()，让 Android 底层 Keep-Alive / HTTP2 连接池充分复用，
     * 避免每张 256×256 瓦片重复 TLS 握手。
     */
    suspend fun fetchTileBytes(coord: TileCoord): ByteArray? = withContext(Dispatchers.IO) {
        val url = CampusMapProjection.tileUrl(coord)
        val conn = openConnection(url)
        val code = conn.responseCode
        if (code == 404) {
            runCatching { conn.errorStream?.close() }
            return@withContext null
        }
        if (code !in 200..299) {
            runCatching { conn.errorStream?.close() }
            throw IOException("瓦片加载失败（HTTP $code）")
        }
        conn.inputStream.use { input ->
            val out = ByteArrayOutputStream(32 * 1024)
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                out.write(buf, 0, read)
            }
            out.toByteArray().takeIf { it.isNotEmpty() }
        }
    }

    suspend fun downloadPhoto(photoUrl: String, cacheDir: File): File = withContext(Dispatchers.IO) {
        validateAllowedHost(photoUrl)
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val hash = photoUrl.hashCode().toUInt().toString(16)
        val outFile = File(cacheDir, "poi_$hash.jpg")
        if (outFile.exists() && outFile.length() > 0L) return@withContext outFile

        val tempFile = File(cacheDir, "poi_$hash.part")
        val conn = openConnection(photoUrl)
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("实景图加载失败（HTTP $code）")
            var total = 0L
            conn.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        total += read
                        if (total > MAX_PHOTO_BYTES) throw IOException("实景图超过大小限制")
                        output.write(buf, 0, read)
                    }
                }
            }
            if (total == 0L) throw IOException("实景图为空")
            if (!tempFile.renameTo(outFile)) {
                tempFile.copyTo(outFile, overwrite = true)
                tempFile.delete()
            }
            outFile
        } finally {
            conn.disconnect()
            if (tempFile.exists()) tempFile.delete()
        }
    }

    private fun getText(url: String): String {
        validateAllowedHost(url)
        val conn = openConnection(url)
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("地图服务请求失败（HTTP $code）")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun openConnection(url: String): HttpURLConnection {
        validateAllowedHost(url)
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Referer", CampusMapProjection.BASE_URL)
        }
    }

    private fun validateAllowedHost(url: String) {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull().orEmpty()
        if (host != "nuist.edu.cn" && !host.endsWith(".nuist.edu.cn")) {
            throw IOException("拒绝访问非南信大域名：$host")
        }
    }
}
