package com.wild0408.nanxinshiguang.feature.campusmap.data

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.SYSTEM

/**
 * 共享端校园地图缓存（对齐 Android `CampusMapRepository` 的核心缓存行为）：
 * - POI 列表先读本地 JSON 缓存立即展示，再按节流周期后台刷新并落盘；
 * - 瓦片采用内存 LRU -> 磁盘缓存 -> 网络下载三级结构；
 * - 404 空白边界会记忆为 missing，网络失败不永久标记缺失，下次进入可重试；
 * - 同一瓦片并发请求会合并为一次在途请求。
 */
class CampusMapCache(
    private val filesDir: Path,
    private val cacheDir: Path,
    private val fetchPois: suspend () -> List<CampusPoi>,
    private val fetchTile: suspend (TileCoord) -> ByteArray?,
) {
    constructor(
        client: CampusMapClient,
        filesDir: Path,
        cacheDir: Path,
    ) : this(
        filesDir = filesDir,
        cacheDir = cacheDir,
        fetchPois = { client.fetchMainCampusPois() },
        fetchTile = { coord -> client.fetchTileBytes(coord) },
    )

    private companion object {
        const val TAG = "CampusMapCache"
        const val MAX_MEMORY_TILES = 220
        const val POI_REFRESH_INTERVAL_MS = 10 * 60 * 1000L
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val fileSystem = FileSystem.SYSTEM
    private val tileDir: Path get() = cacheDir / "campus_map_tiles"
    private val poiStore = JsonFileStore(
        pathProvider = { filesDir / "campus_map_pois_v1.json" },
        serializer = ListSerializer(CampusPoi.serializer()),
        json = json,
        logTag = TAG,
    )

    private val memoryLock = Mutex()
    private val memoryTiles = LinkedHashMap<String, ByteArray>()
    private val missingTiles = mutableSetOf<String>()
    private val inFlightTiles = mutableMapOf<String, CompletableDeferred<ByteArray?>>()
    private var memoryPois: List<CampusPoi>? = null
    private var lastPoiRefreshAtMs: Long = 0L

    /** 仅读取本地 POI 缓存，不发起网络请求。 */
    suspend fun loadCachedPois(): List<CampusPoi> {
        memoryLock.withLock { memoryPois }?.let { return it }
        val cached = poiStore.readOrNull().orEmpty()
        if (cached.isNotEmpty()) {
            memoryLock.withLock {
                if (memoryPois == null) memoryPois = cached
            }
        }
        return cached
    }

    /**
     * 优先返回缓存 POI；缓存缺失或超过节流周期时刷新网络，网络失败时回退到已有缓存。
     */
    suspend fun loadPois(forceRefresh: Boolean = false): List<CampusPoi> {
        val cached = loadCachedPois()
        val now = currentTimeMillis()
        val lastAttempt = memoryLock.withLock { lastPoiRefreshAtMs }
        if (!forceRefresh && cached.isNotEmpty() && now - lastAttempt in 0 until POI_REFRESH_INTERVAL_MS) {
            return cached
        }
        memoryLock.withLock { lastPoiRefreshAtMs = now }
        return try {
            val fresh = fetchPois()
            if (fresh.isNotEmpty()) {
                memoryLock.withLock { memoryPois = fresh }
                runCatching { poiStore.write(fresh) }
                    .onFailure { AppLog.w(TAG, "保存校园地图 POI 缓存失败: ${it.message}", it) }
                fresh
            } else if (cached.isNotEmpty()) {
                cached
            } else {
                throw IOException("校园地点为空")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (cached.isNotEmpty()) cached else throw e
        }
    }

    /**
     * 读取瓦片字节：内存 -> 磁盘 -> 网络。404 返回 null 并记忆缺失；网络异常向上抛出。
     */
    suspend fun loadTileBytes(coord: TileCoord): ByteArray? {
        val key = coord.cacheKey
        memoryLock.withLock { memoryTiles[key] }?.let { return it }
        if (memoryLock.withLock { key in missingTiles }) return null

        val pending = memoryLock.withLock { inFlightTiles[key] }
        if (pending != null) return pending.await()

        val deferred = CompletableDeferred<ByteArray?>()
        val raced = memoryLock.withLock {
            if (key in missingTiles) return@withLock deferred.also { it.complete(null) }
            val existing = inFlightTiles[key]
            if (existing != null) {
                existing
            } else {
                inFlightTiles[key] = deferred
                null
            }
        }
        if (raced != null) return raced.await()

        try {
            val bytes = loadTileFromDiskOrNetwork(coord)
            if (bytes == null) {
                memoryLock.withLock { missingTiles.add(key) }
            } else {
                memoryLock.withLock {
                    missingTiles.remove(key)
                    memoryTiles[key] = bytes
                    if (memoryTiles.size > MAX_MEMORY_TILES) {
                        memoryTiles.keys.firstOrNull()?.let { oldest -> memoryTiles.remove(oldest) }
                    }
                }
            }
            deferred.complete(bytes)
            return bytes
        } catch (e: CancellationException) {
            deferred.completeExceptionally(e)
            throw e
        } catch (e: Exception) {
            deferred.completeExceptionally(e)
            throw e
        } finally {
            memoryLock.withLock { inFlightTiles.remove(key) }
        }
    }

    private suspend fun loadTileFromDiskOrNetwork(coord: TileCoord): ByteArray? =
        withContext(platformIoDispatcher) {
            val key = coord.cacheKey
            val dir = tileDir
            val file = dir / "$key.jpg"
            if (fileSystem.exists(file)) {
                val cached = runCatching {
                    fileSystem.read(file) { readByteArray() }
                }.getOrNull()
                if (cached != null && cached.isNotEmpty()) return@withContext cached
            }

            val bytes = fetchTile(coord) ?: return@withContext null
            runCatching {
                if (!fileSystem.exists(dir)) fileSystem.createDirectories(dir)
                val tmp = dir / "$key.part"
                try {
                    fileSystem.write(tmp) { write(bytes) }
                    val moved = runCatching {
                        fileSystem.atomicMove(tmp, file)
                        true
                    }.getOrDefault(false)
                    if (!moved) {
                        fileSystem.write(file) { write(bytes) }
                        runCatching { fileSystem.delete(tmp) }
                    }
                } catch (t: Throwable) {
                    runCatching { if (fileSystem.exists(tmp)) fileSystem.delete(tmp) }
                    throw t
                }
            }.onFailure {
                AppLog.w(TAG, "写入地图瓦片缓存失败: ${it.message}", it)
            }
            bytes
        }
}
