package com.wild0408.nanxinshiguang.app

import androidx.compose.ui.graphics.ImageBitmap
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * 共享端校园地图瓦片的进程内 Bitmap 缓存，供校园地图 / 校园公交 / 7MA 地图复用。
 * 页面销毁后重新进入时可直接命中，无需再次请求与解码。
 */
internal object SharedCampusMapTileMemory {
    private const val MAX_IMAGES = 260
    private val images = LinkedHashMap<String, ImageBitmap>()
    private val missing = mutableSetOf<String>()
    private val inFlight = mutableSetOf<String>()

    fun peek(coord: TileCoord): ImageBitmap? = images[coord.cacheKey]

    fun isMissing(coord: TileCoord): Boolean = coord.cacheKey in missing

    fun begin(coord: TileCoord): Boolean {
        val key = coord.cacheKey
        if (images.containsKey(key) || key in missing) return false
        return inFlight.add(key)
    }

    fun complete(coord: TileCoord, image: ImageBitmap?) {
        val key = coord.cacheKey
        inFlight.remove(key)
        if (image == null) return
        if (images.size >= MAX_IMAGES) {
            images.keys.firstOrNull()?.let { oldest -> images.remove(oldest) }
        }
        images[key] = image
    }

    fun fail(coord: TileCoord) {
        inFlight.remove(coord.cacheKey)
    }

    fun markMissing(coord: TileCoord) {
        missing.add(coord.cacheKey)
        inFlight.remove(coord.cacheKey)
    }
}

private val sharedMapTilePermits = Semaphore(6)

internal fun requestSharedMapTiles(
    coords: List<TileCoord>,
    runtime: MultiplatformRuntime,
    scope: CoroutineScope,
    onTileLoaded: () -> Unit,
) {
    coords.forEach { coord ->
        if (SharedCampusMapTileMemory.isMissing(coord)) return@forEach
        if (!SharedCampusMapTileMemory.begin(coord)) return@forEach
        scope.launch {
            try {
                val bytes = sharedMapTilePermits.withPermit {
                    runtime.campusMapCache.loadTileBytes(coord)
                }
                if (bytes == null) {
                    SharedCampusMapTileMemory.markMissing(coord)
                } else {
                    val image = decodeImageBitmap(bytes)
                    if (image == null) {
                        SharedCampusMapTileMemory.fail(coord)
                    } else {
                        SharedCampusMapTileMemory.complete(coord, image)
                        onTileLoaded()
                    }
                }
            } catch (e: CancellationException) {
                SharedCampusMapTileMemory.fail(coord)
                throw e
            } catch (_: Exception) {
                SharedCampusMapTileMemory.fail(coord)
            }
        }
    }
}
