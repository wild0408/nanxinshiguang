package com.wild0408.nanxinshiguang.feature.servicehub.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.Path
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single
import java.io.File

private const val WEATHER_TAG = "CampusWeatherRepository"
private const val WEATHER_CACHE_FILE = "campus_weather_v1.json"
internal const val WEATHER_CACHE_TTL_MS = 20L * 60L * 1000L
private const val RADAR_CACHE_TTL_MS = 10L * 60L * 1000L
private const val MAX_TILE_CACHE_ENTRIES = 64

@Single
class CampusWeatherRepository(
    private val api: CampusWeatherApi,
    @Named("FilesDir") filesDir: Path,
    dispatchers: AppDispatchers,
) {
    private val store = JsonFileStore(
        fileProvider = { File(filesDir.toFile(), WEATHER_CACHE_FILE) },
        serializer = CampusWeatherSnapshot.serializer(),
        dispatchers = dispatchers,
        logTag = WEATHER_TAG,
    )

    internal var clockMillis: () -> Long = System::currentTimeMillis

    private val loadMutex = Mutex()
    private val refreshMutex = Mutex()
    private val radarMutex = Mutex()
    private val tileCacheMutex = Mutex()
    private val tileByteCache = LinkedHashMap<String, ByteArray>(32, 0.75f, true)

    @Volatile
    private var loaded = false

    private val _state = MutableStateFlow(CampusWeatherState())
    val state: StateFlow<CampusWeatherState> = _state.asStateFlow()

    suspend fun ensureLoaded() {
        if (!loaded) {
            loadMutex.withLock {
                if (!loaded) {
                    val cached = store.readOrNull()
                    if (cached != null) {
                        _state.update { it.copy(snapshot = cached) }
                    }
                    loaded = true
                }
            }
        }
        val current = _state.value.snapshot
        val now = clockMillis()
        // 兼容旧版缓存缺少专业气象字段（气压/日出日落）时静默补拉一次
        val missingProFields = current != null && current.pressureHpa <= 0.0 && current.todaySunriseIso.isBlank()
        if (current == null || missingProFields || now - current.fetchedAtMillis >= WEATHER_CACHE_TTL_MS) {
            refresh(force = missingProFields)
        }
    }

    suspend fun ensureRadarLoaded(force: Boolean = false) {
        radarMutex.withLock {
            val current = _state.value.radarSnapshot
            val now = clockMillis()
            if (!force && current != null && now - current.fetchedAtMillis < RADAR_CACHE_TTL_MS) {
                return@withLock
            }
            _state.update { it.copy(radarLoading = true) }
            try {
                val fresh = api.fetchRainRadar()
                _state.update {
                    it.copy(
                        radarSnapshot = fresh ?: it.radarSnapshot,
                        radarLoading = false,
                    )
                }
            } catch (e: CancellationException) {
                _state.update { it.copy(radarLoading = false) }
                throw e
            } catch (e: Exception) {
                AppLog.w(WEATHER_TAG, "Radar fetch failed: ${e.message}", e)
                _state.update { it.copy(radarLoading = false) }
            }
        }
    }

    suspend fun fetchCachedTileBytes(url: String): ByteArray? {
        tileCacheMutex.withLock {
            tileByteCache[url]?.let { return it }
        }
        val fetched = runCatching { api.fetchTileBytes(url) }.getOrNull() ?: return null
        tileCacheMutex.withLock {
            tileByteCache[url] = fetched
            while (tileByteCache.size > MAX_TILE_CACHE_ENTRIES) {
                val eldest = tileByteCache.entries.firstOrNull()?.key ?: break
                tileByteCache.remove(eldest)
            }
        }
        return fetched
    }

    suspend fun refresh(force: Boolean = true): Boolean {
        if (!loaded) {
            loadMutex.withLock {
                if (!loaded) {
                    val cached = store.readOrNull()
                    if (cached != null) {
                        _state.update { it.copy(snapshot = cached) }
                    }
                    loaded = true
                }
            }
        }
        return refreshMutex.withLock {
            val current = _state.value.snapshot
            val now = clockMillis()
            if (!force && current != null && now - current.fetchedAtMillis < WEATHER_CACHE_TTL_MS) {
                return@withLock true
            }
            _state.update { it.copy(isRefreshing = true, errorMessage = null) }
            try {
                val fresh = api.fetchNuistWeather()
                if (fresh != null) {
                    val stamped = if (fresh.fetchedAtMillis > 0L) fresh else fresh.copy(fetchedAtMillis = clockMillis())
                    store.write(stamped)
                    _state.update {
                        it.copy(
                            snapshot = stamped,
                            isRefreshing = false,
                            errorMessage = null,
                        )
                    }
                    true
                } else {
                    _state.update {
                        it.copy(
                            isRefreshing = false,
                            errorMessage = "天气数据为空",
                        )
                    }
                    false
                }
            } catch (e: CancellationException) {
                _state.update { it.copy(isRefreshing = false) }
                throw e
            } catch (e: Exception) {
                AppLog.w(WEATHER_TAG, "Weather refresh failed: ${e.message}", e)
                _state.update {
                    it.copy(
                        isRefreshing = false,
                        errorMessage = e.message ?: "天气刷新失败",
                    )
                }
                false
            }
        }
    }
}
