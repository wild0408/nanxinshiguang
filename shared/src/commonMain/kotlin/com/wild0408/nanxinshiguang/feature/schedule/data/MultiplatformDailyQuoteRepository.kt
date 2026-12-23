package com.wild0408.nanxinshiguang.feature.schedule.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import okio.Path
import kotlin.time.Clock

private const val QUOTE_TAG = "MultiplatformDailyQuote"
private const val QUOTE_FILE = "daily_quote_kmp_v1.json"

@Serializable
private data class CachedDailyQuote(
    val text: String = "",
    val source: String? = null,
    val epochDay: Long = 0L,
)

/**
 * 跨平台每日一言缓存仓库（Okio JSON 落盘，同日复用缓存，点击刷新强制拉取）。
 */
class MultiplatformDailyQuoteRepository(
    private val api: DailyQuoteApi,
    filesDir: Path,
    dispatchers: AppDispatchers = DefaultAppDispatchers,
) {
    private val store = JsonFileStore.fromPath(
        path = filesDir / QUOTE_FILE,
        serializer = CachedDailyQuote.serializer(),
        dispatchers = dispatchers,
        logTag = QUOTE_TAG,
    )
    private val mutex = Mutex()

    suspend fun current(): DailyQuote? = mutex.withLock {
        val raw = store.readOrNull()
        val cached = raw?.toQuoteOrNull()
        val today = todayEpochDay()
        if (cached != null && raw.epochDay == today) {
            return@withLock cached
        }
        fetchAndPersistLocked() ?: cached
    }

    suspend fun refresh(): DailyQuote? = mutex.withLock {
        fetchAndPersistLocked() ?: store.readOrNull()?.toQuoteOrNull()
    }

    private suspend fun fetchAndPersistLocked(): DailyQuote? {
        val fetched = runCatching { api.fetch() }.getOrElse { error ->
            AppLog.w(QUOTE_TAG, "拉取每日一言失败: ${error::class.simpleName}")
            null
        } ?: return null
        store.write(
            CachedDailyQuote(
                text = fetched.text,
                source = fetched.source,
                epochDay = todayEpochDay(),
            ),
        )
        return fetched
    }

    private fun CachedDailyQuote.toQuoteOrNull(): DailyQuote? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        return DailyQuote(text = clean, source = source?.trim()?.takeIf { it.isNotEmpty() })
    }

    private fun todayEpochDay(): Long =
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toEpochDays()
}
