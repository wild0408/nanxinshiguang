package com.wild0408.nanxinshiguang.data.campusmap

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 校园地图仓库：
 * - L1 缓存直接存 ImageBitmap（绘制帧零对象分配）；
 * - z = 1 全校总览瓦片常驻内存永不淘汰（缩小绝不出现黑块）；
 * - L2 磁盘持久化缓存 + 404 空白边界记忆 + 8 路并发连接池复用 + 在途请求去重。
 */
@Single
class CampusMapRepository(
    private val context: Context,
    private val client: CampusMapClient,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val poiCacheFile: File
        get() = File(context.filesDir, "campus_map_pois_v1.json")
    private val tileCacheDir: File
        get() = File(context.cacheDir, "campus_map_tiles")
    private val photoCacheDir: File
        get() = File(context.cacheDir, "campus_map_photos")

    @OptIn(ExperimentalCoroutinesApi::class)
    private val tileDispatcher = Dispatchers.IO.limitedParallelism(8)

    // z=1 全校总览常驻缓存（约 25-35 张有效瓦片，永不被 LRU 淘汰）
    private val overviewTileCache = ConcurrentHashMap<String, ImageBitmap>()

    // z=2..5 高清瓦片 L1 缓存（220 张 256×256 ImageBitmap）
    private val detailTileCache = object : LruCache<String, ImageBitmap>(220) {}

    private val missingTiles = ConcurrentHashMap.newKeySet<String>()
    private val inFlightTiles = ConcurrentHashMap<String, CompletableDeferred<ImageBitmap?>>()

    fun getCachedPois(): List<CampusPoi> {
        return runCatching {
            if (!poiCacheFile.exists()) return emptyList()
            json.decodeFromString<List<CampusPoi>>(poiCacheFile.readText())
        }.getOrDefault(emptyList())
    }

    suspend fun refreshPois(): List<CampusPoi> {
        val pois = client.fetchMainCampusPois()
        if (pois.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = File(context.filesDir, "campus_map_pois_v1.json.tmp")
                    tmp.writeText(json.encodeToString(pois))
                    if (!tmp.renameTo(poiCacheFile)) {
                        tmp.copyTo(poiCacheFile, overwrite = true)
                        tmp.delete()
                    }
                }
            }
        }
        return pois
    }

    suspend fun fetchWalkRoute(
        from: CampusMapPoint,
        fromLabel: String,
        toPoi: CampusPoi,
    ): CampusWalkRoute? = client.fetchWalkRoute(from, fromLabel, toPoi)

    suspend fun convertGpsToPixel(lng: Double, lat: Double): CampusMapPoint? =
        client.convertGpsToPixel(lng, lat)

    suspend fun downloadPhoto(photoUrl: String): File =
        client.downloadPhoto(photoUrl, photoCacheDir)

    /**
     * 非阻塞读取内存 ImageBitmap 缓存（Canvas 120fps 绘制帧零分配）。
     */
    fun peekTileImage(coord: TileCoord): ImageBitmap? {
        val key = coord.cacheKey
        return if (coord.z == CampusMapProjection.MIN_ZOOM) {
            overviewTileCache[key]
        } else {
            detailTileCache.get(key)
        }
    }

    fun isTileKnownMissing(coord: TileCoord): Boolean = coord.cacheKey in missingTiles

    /**
     * 异步加载瓦片：L1 内存 -> L2 磁盘 -> 网络下载并解码为 ImageBitmap，自动并发去重。
     */
    suspend fun loadTileImage(coord: TileCoord): ImageBitmap? {
        peekTileImage(coord)?.let { return it }
        val key = coord.cacheKey
        if (key in missingTiles) return null

        val existing = inFlightTiles[key]
        if (existing != null) return existing.await()

        val deferred = CompletableDeferred<ImageBitmap?>()
        val raced = inFlightTiles.putIfAbsent(key, deferred)
        if (raced != null) return raced.await()

        try {
            val image = withContext(tileDispatcher) {
                val diskFile = File(tileCacheDir, "$key.jpg")
                val bitmap = if (diskFile.exists() && diskFile.length() > 0L) {
                    BitmapFactory.decodeFile(diskFile.absolutePath)
                } else {
                    val bytes = client.fetchTileBytes(coord)
                    if (bytes == null) {
                        missingTiles.add(key)
                        return@withContext null
                    }
                    if (!tileCacheDir.exists()) tileCacheDir.mkdirs()
                    runCatching { diskFile.writeBytes(bytes) }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
                bitmap?.asImageBitmap()
            }
            if (image != null) {
                if (coord.z == CampusMapProjection.MIN_ZOOM) {
                    overviewTileCache[key] = image
                } else {
                    detailTileCache.put(key, image)
                }
            }
            deferred.complete(image)
            return image
        } catch (_: Throwable) {
            deferred.complete(null)
            return null
        } finally {
            inFlightTiles.remove(key)
        }
    }
}
