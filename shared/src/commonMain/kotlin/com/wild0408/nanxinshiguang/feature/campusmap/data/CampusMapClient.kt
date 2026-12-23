package com.wild0408.nanxinshiguang.feature.campusmap.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.isSuccess
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM
import kotlin.math.roundToInt

/**
 * 南信大官方校园地图（https://map.nuist.edu.cn/）公开 HTTPS 客户端（基于跨平台 Ktor + Okio）。
 */
class CampusMapClient {

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000L
        private const val READ_TIMEOUT_MS = 12_000L
        private const val MAX_PHOTO_BYTES = 8 * 1024 * 1024
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }

    private val httpClient: HttpClient by lazy {
        HttpClientFactory.createDirectClient(
            connectTimeoutMs = CONNECT_TIMEOUT_MS,
            requestTimeoutMs = READ_TIMEOUT_MS + CONNECT_TIMEOUT_MS,
            socketTimeoutMs = READ_TIMEOUT_MS,
            followRedirects = true,
        ) {
            expectSuccess = false
        }
    }

    suspend fun fetchMainCampusPois(): List<CampusPoi> = withContext(platformIoDispatcher) {
        val text = getText("${CampusMapProjection.BASE_URL}apis/gis_poi_list")
        CampusMapParser.parseMainCampusPois(text)
    }

    suspend fun fetchWalkRoute(
        from: CampusMapPoint,
        fromLabel: String,
        toPoi: CampusPoi,
    ): CampusWalkRoute? = withContext(platformIoDispatcher) {
        val url = "${CampusMapProjection.BASE_URL}GetRoute?type=walk" +
            "&x1=${from.x.roundToInt()}&y1=${from.y.roundToInt()}" +
            "&x2=${toPoi.x.roundToInt()}&y2=${toPoi.y.roundToInt()}&source=mobile"
        val text = getText(url)
        CampusMapParser.parseWalkRoute(text, fromLabel, toPoi)
    }

    suspend fun convertGpsToPixel(lng: Double, lat: Double): CampusMapPoint? = withContext(platformIoDispatcher) {
        val url = "${CampusMapProjection.BASE_URL}langlat2xy?lng=$lng&lat=$lat"
        val text = getText(url)
        CampusMapParser.parseLngLatToPixel(text)
    }

    /**
     * 拉取单张瓦片字节；校园边界外的空白区域官网返回 404，直接返回 null 供缓存层标记。
     * Ktor CIO 引擎自动复用底层长连接池，避免每张 256×256 瓦片重复 TLS 握手。
     */
    suspend fun fetchTileBytes(coord: TileCoord): ByteArray? = withContext(platformIoDispatcher) {
        val url = CampusMapProjection.tileUrl(coord)
        validateAllowedHost(url)
        val response = httpClient.get(url) {
            header(HttpHeaders.UserAgent, USER_AGENT)
            header(HttpHeaders.Referrer, CampusMapProjection.BASE_URL)
        }
        if (response.status == HttpStatusCode.NotFound) {
            return@withContext null
        }
        if (!response.status.isSuccess()) {
            throw IOException("瓦片加载失败（HTTP ${response.status.value}）")
        }
        response.bodyAsBytes().takeIf { it.isNotEmpty() }
    }

    fun externalSearchUrl(poi: CampusPoi): String =
        "https://uri.amap.com/search?city=南京&keyword=" + ("南京信息工程大学 " + poi.title).encodeURLParameter()

    suspend fun photoBytes(url: String, cache: Path): ByteArray = withContext(platformIoDispatcher) {
        FileSystem.SYSTEM.read(downloadPhoto(url, cache / "campus_photos")) { readByteArray() }
    }

    suspend fun downloadPhoto(photoUrl: String, cacheDir: Path): Path = withContext(platformIoDispatcher) {
        validateAllowedHost(photoUrl)
        val fs = FileSystem.SYSTEM
        if (!fs.exists(cacheDir)) fs.createDirectories(cacheDir)
        val hash = photoUrl.hashCode().toUInt().toString(16)
        val outPath = cacheDir / "poi_$hash.jpg"
        val existingSize = fs.metadataOrNull(outPath)?.size ?: 0L
        if (existingSize > 0L) return@withContext outPath

        val tempPath = cacheDir / "poi_$hash.part"
        try {
            val response = httpClient.get(photoUrl) {
                header(HttpHeaders.UserAgent, USER_AGENT)
                header(HttpHeaders.Referrer, CampusMapProjection.BASE_URL)
            }
            if (!response.status.isSuccess()) {
                throw IOException("实景图加载失败（HTTP ${response.status.value}）")
            }
            val bytes = response.bodyAsBytes()
            if (bytes.isEmpty()) throw IOException("实景图为空")
            if (bytes.size > MAX_PHOTO_BYTES) throw IOException("实景图超过大小限制")
            fs.write(tempPath) { write(bytes) }
            fs.atomicMove(tempPath, outPath)
            outPath
        } finally {
            runCatching { if (fs.exists(tempPath)) fs.delete(tempPath) }
        }
    }

    private suspend fun getText(url: String): String {
        validateAllowedHost(url)
        val response = httpClient.get(url) {
            header(HttpHeaders.UserAgent, USER_AGENT)
            header(HttpHeaders.Referrer, CampusMapProjection.BASE_URL)
        }
        if (!response.status.isSuccess()) {
            throw IOException("地图服务请求失败（HTTP ${response.status.value}）")
        }
        return response.bodyAsText()
    }

    private fun validateAllowedHost(url: String) {
        val host = runCatching { Url(url).host.lowercase() }.getOrNull().orEmpty()
        if (host != "nuist.edu.cn" && !host.endsWith(".nuist.edu.cn")) {
            throw IOException("拒绝访问非南信大域名：$host")
        }
    }
}
