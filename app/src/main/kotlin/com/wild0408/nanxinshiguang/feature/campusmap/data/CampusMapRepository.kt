package com.wild0408.nanxinshiguang.feature.campusmap.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okio.Path.Companion.toOkioPath
import org.koin.core.annotation.Single
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 校园地图仓库：
 * - L1 缓存直接存原生 Bitmap（零 Compose 依赖，UI 层按需做 ImageBitmap 视图缓存）；
 * - z = 1 全校总览瓦片常驻内存永不淘汰（缩小绝不出现黑块）；
 * - L2 磁盘持久化缓存 + 404 空白边界记忆 + 8 路并发连接池复用 + 在途请求去重。
 */
@Single
class CampusMapRepository(
    private val context: Context,
    private val client: CampusMapClient,
    private val dispatchers: AppDispatchers,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val poiStore = JsonFileStore(
        pathProvider = { context.filesDir.toOkioPath() / "campus_map_pois_v1.json" },
        serializer = ListSerializer(CampusPoi.serializer()),
        dispatchers = dispatchers,
        json = json,
        logTag = TAG,
    )
    private val tileCacheDir: File
        get() = File(context.cacheDir, "campus_map_tiles")
    private val photoCacheDir: File
        get() = File(context.cacheDir, "campus_map_photos")

    @OptIn(ExperimentalCoroutinesApi::class)
    private val tileDispatcher = dispatchers.io.limitedParallelism(8)

    // z=1 全校总览常驻缓存（约 25-35 张有效瓦片，永不被 LRU 淘汰）
    private val overviewTileCache = ConcurrentHashMap<String, Bitmap>()

    // z=2..5 高清瓦片 L1 缓存（220 张 256×256 Bitmap）
    private val detailTileCache = object : LruCache<String, Bitmap>(220) {}

    private val missingTiles = ConcurrentHashMap.newKeySet<String>()
    private val inFlightTiles = ConcurrentHashMap<String, CompletableDeferred<Bitmap?>>()

    suspend fun loadCachedPois(): List<CampusPoi> = poiStore.readOrNull().orEmpty()

    suspend fun refreshPois(): List<CampusPoi> {
        val pois = client.fetchMainCampusPois()
        if (pois.isNotEmpty()) {
            runCatching {
                poiStore.write(pois)
            }.onFailure { err ->
                AppLog.w(TAG, "保存校园地图 POI 缓存失败: ${err.message}", err)
            }
        }
        return pois
    }

    private companion object {
        const val TAG = "CampusMapRepository"
    }

    suspend fun fetchWalkRoute(
        from: CampusMapPoint,
        fromLabel: String,
        toPoi: CampusPoi,
    ): CampusWalkRoute? = client.fetchWalkRoute(from, fromLabel, toPoi)

    suspend fun convertGpsToPixel(lng: Double, lat: Double): CampusMapPoint? =
        client.convertGpsToPixel(lng, lat)

    suspend fun downloadPhoto(photoUrl: String): File =
        client.downloadPhoto(photoUrl, photoCacheDir.toOkioPath()).toFile()

    /**
     * 非阻塞读取内存 Bitmap 缓存。
     */
    fun peekTileBitmap(coord: TileCoord): Bitmap? {
        val key = coord.cacheKey
        return if (coord.z == CampusMapProjection.MIN_ZOOM) {
            overviewTileCache[key]
        } else {
            detailTileCache.get(key)
        }
    }

    fun isTileKnownMissing(coord: TileCoord): Boolean = coord.cacheKey in missingTiles

    /**
     * 异步加载瓦片：L1 内存 -> L2 磁盘 -> 网络下载并解码为 Bitmap，自动并发去重。
     */
    suspend fun loadTileBitmap(coord: TileCoord): Bitmap? {
        peekTileBitmap(coord)?.let { return it }
        val key = coord.cacheKey
        if (key in missingTiles) return null

        val existing = inFlightTiles[key]
        if (existing != null) return existing.await()

        val deferred = CompletableDeferred<Bitmap?>()
        val raced = inFlightTiles.putIfAbsent(key, deferred)
        if (raced != null) return raced.await()

        try {
            val bitmap = withContext(tileDispatcher) {
                val diskFile = File(tileCacheDir, "$key.jpg")
                if (diskFile.exists() && diskFile.length() > 0L) {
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
            }
            if (bitmap != null) {
                if (coord.z == CampusMapProjection.MIN_ZOOM) {
                    overviewTileCache[key] = bitmap
                } else {
                    detailTileCache.put(key, bitmap)
                }
            }
            deferred.complete(bitmap)
            return bitmap
        } catch (_: Throwable) {
            deferred.complete(null)
            return null
        } finally {
            inFlightTiles.remove(key)
        }
    }
}
