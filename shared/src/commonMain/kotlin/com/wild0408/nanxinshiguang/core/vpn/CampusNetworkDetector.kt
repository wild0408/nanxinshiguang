package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.concurrent.Volatile

enum class VpnNetworkState { OnCampus, OffCampus, Unknown }

interface SharedCampusNetworkDetector {
    val networkChangeVersion: StateFlow<Long>
    suspend fun detect(): VpnNetworkState
    suspend fun refresh(): VpnNetworkState
    fun invalidateCache()
}

/**
 * 共享端校园网探测器：以公告详情页是否被重定向到认证页作为判据（与 Android 端一致）。
 */
class DefaultSharedCampusNetworkDetector(
    private val directClient: HttpClient = HttpClientFactory.createDirectClient(
        connectTimeoutMs = 2_500L,
        requestTimeoutMs = 4_000L,
        socketTimeoutMs = 3_000L,
        followRedirects = false,
    ),
) : SharedCampusNetworkDetector {
    private val probeMutex = Mutex()

    @Volatile
    private var cached: VpnNetworkState = VpnNetworkState.Unknown

    @Volatile
    private var cachedAt: Long = 0L

    private val _networkChangeVersion = MutableStateFlow(0L)
    override val networkChangeVersion: StateFlow<Long> = _networkChangeVersion.asStateFlow()

    override suspend fun detect(): VpnNetworkState {
        readValidCache()?.let { return it }
        return probeMutex.withLock {
            readValidCache()?.let { return@withLock it }
            val probed = probe()
            cached = probed
            cachedAt = currentTimeMillis()
            _networkChangeVersion.value += 1L
            probed
        }
    }

    override suspend fun refresh(): VpnNetworkState {
        invalidateCache()
        return detect()
    }

    override fun invalidateCache() {
        cachedAt = 0L
        cached = VpnNetworkState.Unknown
        _networkChangeVersion.value += 1L
    }

    private fun readValidCache(): VpnNetworkState? {
        if (cachedAt <= 0L) return null
        val ttl = if (cached == VpnNetworkState.Unknown) UNKNOWN_CACHE_TTL_MS else CACHE_TTL_MS
        return if (currentTimeMillis() - cachedAt < ttl) cached else null
    }

    private suspend fun probe(): VpnNetworkState {
        return try {
            val listUrl = "https://bulletin.nuist.edu.cn/jxks.htm"
            val listResult = fetch(listUrl)
            if (listResult.second.contains(AUTH_MARKER, ignoreCase = true)) {
                return VpnNetworkState.OffCampus
            }
            if (listResult.first !in 200..299) return VpnNetworkState.Unknown
            val match = DETAIL_HREF_REGEX.find(listResult.second) ?: return VpnNetworkState.Unknown
            val href = match.groupValues[1].trim()
            if (href.isEmpty()) return VpnNetworkState.Unknown
            val detailUrl = if (href.startsWith("http")) href else "https://bulletin.nuist.edu.cn/" + href.trimStart('/')
            val detail = fetch(detailUrl)
            when {
                detail.second.contains(AUTH_MARKER, ignoreCase = true) -> VpnNetworkState.OffCampus
                detail.first in 300..399 -> VpnNetworkState.OffCampus
                detail.first in 200..299 -> VpnNetworkState.OnCampus
                else -> VpnNetworkState.Unknown
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            AppLog.i(TAG, "probe failed: ${e::class.simpleName}: ${e.message}")
            VpnNetworkState.Unknown
        }
    }

    private suspend fun fetch(url: String): Pair<Int, String> {
        val response = directClient.get(url) {
            header(HttpHeaders.UserAgent, "Mozilla/5.0 (Linux; Android) NanxinShiguang")
        }
        val location = response.headers[HttpHeaders.Location].orEmpty()
        val body = if (response.status.value in 300..399) location else response.bodyAsText()
        return response.status.value to body
    }

    private companion object {
        const val TAG = "SharedCampusProbe"
        const val AUTH_MARKER = "/system/resource/code/auth/auth.htm"
        val DETAIL_HREF_REGEX = Regex(
            """href="([^"]*(?:/info/\d+/\d+\.htm|wbnewsid=\d+)[^"]*)"""",
            RegexOption.IGNORE_CASE,
        )
        const val CACHE_TTL_MS = 5 * 60_000L
        const val UNKNOWN_CACHE_TTL_MS = 15_000L
    }
}
