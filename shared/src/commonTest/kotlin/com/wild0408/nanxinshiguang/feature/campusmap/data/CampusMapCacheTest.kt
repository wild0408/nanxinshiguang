package com.wild0408.nanxinshiguang.feature.campusmap.data

import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CampusMapCacheTest {
    private val root: Path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "nanxin-campus-map-cache-${randomUuidV4()}"
    private val filesDir: Path = root / "files"
    private val cacheDir: Path = root / "cache"

    @AfterTest
    fun cleanup() {
        runCatching { FileSystem.SYSTEM.deleteRecursively(root) }
    }

    @Test
    fun loadTileBytes_reusesMemoryAndDiskCacheWithoutRefetching() = runBlocking {
        var tileFetches = 0
        val tileBytes = byteArrayOf(1, 2, 3, 4)
        val first = CampusMapCache(
            filesDir = filesDir,
            cacheDir = cacheDir,
            fetchPois = { emptyList() },
            fetchTile = {
                tileFetches++
                tileBytes
            },
        )
        val coord = TileCoord(2, 5, 6)

        assertContentEquals(tileBytes, first.loadTileBytes(coord))
        assertContentEquals(tileBytes, first.loadTileBytes(coord))
        assertEquals(1, tileFetches)

        // 新实例（模拟重新进入地图页）优先命中磁盘缓存，不再次请求网络。
        val second = CampusMapCache(
            filesDir = filesDir,
            cacheDir = cacheDir,
            fetchPois = { emptyList() },
            fetchTile = {
                tileFetches++
                byteArrayOf(9)
            },
        )
        assertContentEquals(tileBytes, second.loadTileBytes(coord))
        assertEquals(1, tileFetches)
    }

    @Test
    fun loadTileBytes_remembers404MissingAndDoesNotCacheNetworkFailure() = runBlocking {
        var tileFetches = 0
        var shouldThrow = false
        val cache = CampusMapCache(
            filesDir = filesDir,
            cacheDir = cacheDir,
            fetchPois = { emptyList() },
            fetchTile = {
                tileFetches++
                if (shouldThrow) error("network down")
                null
            },
        )
        val coord = TileCoord(3, 1, 1)

        assertNull(cache.loadTileBytes(coord))
        assertNull(cache.loadTileBytes(coord))
        assertEquals(1, tileFetches)

        // 网络异常不能永久标记缺失，后续应可重试。
        shouldThrow = true
        val retryCoord = TileCoord(3, 2, 2)
        assertFailsWith<IllegalStateException> { cache.loadTileBytes(retryCoord) }
        shouldThrow = false
        assertNull(cache.loadTileBytes(retryCoord))
        assertEquals(3, tileFetches)
    }

    @Test
    fun loadPois_readsDiskCacheImmediatelyAndThrottlesRefresh() = runBlocking {
        val sample = listOf(CampusPoi(id = 1L, title = "明德楼", x = 10f, y = 20f, category = "002002"))
        var poiFetches = 0
        val first = CampusMapCache(
            filesDir = filesDir,
            cacheDir = cacheDir,
            fetchPois = {
                poiFetches++
                sample
            },
            fetchTile = { null },
        )
        assertEquals(emptyList<CampusPoi>(), first.loadCachedPois())
        assertEquals(sample, first.loadPois())
        assertEquals(1, poiFetches)
        // 节流周期内重复打开不再请求网络。
        assertEquals(sample, first.loadPois())
        assertEquals(1, poiFetches)

        // 新进程实例可先读到磁盘缓存，再刷新一次网络。
        val second = CampusMapCache(
            filesDir = filesDir,
            cacheDir = cacheDir,
            fetchPois = {
                poiFetches++
                sample
            },
            fetchTile = { null },
        )
        assertEquals(sample, second.loadCachedPois())
        assertEquals(sample, second.loadPois())
        assertEquals(2, poiFetches)
    }

    @Test
    fun loadPois_fallsBackToCachedPoisWhenRefreshFails() = runBlocking {
        val sample = listOf(CampusPoi(id = 2L, title = "图书馆", x = 30f, y = 40f, category = "002001"))
        val cache = CampusMapCache(
            filesDir = filesDir,
            cacheDir = cacheDir,
            fetchPois = { sample },
            fetchTile = { null },
        )
        assertEquals(sample, cache.loadPois())

        val failing = CampusMapCache(
            filesDir = filesDir,
            cacheDir = cacheDir,
            fetchPois = { error("offline") },
            fetchTile = { null },
        )
        assertEquals(sample, failing.loadPois(forceRefresh = true))
    }
}
