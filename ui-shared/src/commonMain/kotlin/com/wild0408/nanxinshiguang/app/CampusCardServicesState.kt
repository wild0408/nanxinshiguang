package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardAccount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverType
import com.wild0408.nanxinshiguang.feature.campuscard.data.IcardUnauthorizedException
import com.wild0408.nanxinshiguang.feature.electricity.data.DormReading
import com.wild0408.nanxinshiguang.feature.electricity.data.DormStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 一卡通与宿舍电费域状态容器：集中管理 icard 令牌刷新、校园卡概要/账单/统计缓存与电费读数。
 */
internal class CampusCardServicesState(
    private val runtime: MultiplatformRuntime,
    private val account: String?,
    private val cache: SharedFeatureCache?,
) {
    private val bound = account != null
    private val portal = runtime.portalSession

    var card by mutableStateOf<CampusCardAccount?>(null)
    var summary by mutableStateOf<CampusCardSummaryCache?>(null)
    var cardUpdatedAt by mutableStateOf(0L)
    var turnoverTypes by mutableStateOf<List<CampusCardTurnoverType>>(emptyList())
    var turnoverTypesUpdatedAt by mutableStateOf(0L)
    var cachedBills by mutableStateOf<List<CachedCardBillEntry>>(emptyList())
    var cachedCardStats by mutableStateOf<List<CachedCardStatsEntry>>(emptyList())
    var dorm by mutableStateOf<DormReading?>(null)
    val dormStore = account?.let { DormStore(runtime, it) }

    private val tokenLock = Mutex()
    private var token: String? = null

    private suspend fun cacheWrite(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // 缓存写失败不影响主流程。
        }
    }

    fun applyHydrated(
        cardPayload: CachedCampusCardPayload?,
        billsPayload: CachedCardBillsPayload?,
        statsPayload: CachedCardStatsPayload?,
        dormReading: DormReading?,
    ) {
        cardPayload?.let { payload ->
            payload.card?.let { card = it }
            payload.summary?.let { summary = it }
            cardUpdatedAt = payload.updatedAt
            if (payload.turnoverTypes.isNotEmpty()) {
                turnoverTypes = payload.turnoverTypes
                turnoverTypesUpdatedAt = payload.turnoverTypesUpdatedAt
            }
        }
        cachedBills = billsPayload?.entries.orEmpty()
        cachedCardStats = statsPayload?.entries.orEmpty()
        dormReading?.let { dorm = it }
    }

    suspend fun <T> withCard(block: suspend (String) -> T): T {
        check(bound) { "请先绑定统一门户" }
        suspend fun ticket() = tokenLock.withLock {
            token ?: portal.icardToken().also { token = it }
        }
        val current = ticket()
        return try {
            block(current)
        } catch (e: IcardUnauthorizedException) {
            tokenLock.withLock { if (token == current) token = null }
            block(ticket())
        }
    }

    suspend fun loadCard(force: Boolean = false) {
        if (!force && card != null && currentTimeMillis() - cardUpdatedAt < FEATURE_CACHE_FRESH_MS) return
        val c = withCard { t ->
            val api = runtime.campusCardApi
            val first = api.getCampusCards(t).firstOrNull() ?: error("未找到校园卡")
            api.queryCardDetail(t, first.account) ?: first
        }
        val now = currentTimeMillis()
        val cachedSummary = CampusCardSummaryCache(
            studentId = account.orEmpty(),
            account = c.account,
            cardName = c.cardName,
            totalCardBalanceYuan = c.totalCardBalanceYuan,
            elecBalanceYuan = c.elecBalanceYuan,
            isLost = c.isLost,
            isFrozen = c.isFrozen,
            maskedBankAcc = c.maskedBankAcc,
            updatedAt = now,
        )
        card = c
        summary = cachedSummary
        cardUpdatedAt = now
        cacheWrite {
            cache?.writeCampusCard(
                CachedCampusCardPayload(
                    updatedAt = now,
                    card = c,
                    summary = cachedSummary,
                    turnoverTypes = turnoverTypes,
                    turnoverTypesUpdatedAt = turnoverTypesUpdatedAt,
                ),
            )
        }
    }

    suspend fun loadTurnoverTypes(force: Boolean = false): Result<List<CampusCardTurnoverType>> {
        if (!force &&
            turnoverTypes.isNotEmpty() &&
            currentTimeMillis() - turnoverTypesUpdatedAt < TURNOVER_TYPES_CACHE_FRESH_MS
        ) {
            return Result.success(turnoverTypes)
        }
        return request { withCard { t -> runtime.campusCardApi.getTurnoverTypes(t) } }
            .onSuccess { types ->
                val now = currentTimeMillis()
                turnoverTypes = types
                turnoverTypesUpdatedAt = now
                cacheWrite {
                    cache?.writeCampusCard(
                        CachedCampusCardPayload(
                            updatedAt = cardUpdatedAt,
                            card = card,
                            summary = summary,
                            turnoverTypes = types,
                            turnoverTypesUpdatedAt = now,
                        ),
                    )
                }
            }
    }

    fun cachedBillsFor(queryKey: String): CachedCardBillEntry? =
        cachedBills.firstOrNull { it.queryKey == queryKey }

    suspend fun saveCachedBills(entry: CachedCardBillEntry) {
        val next = (cachedBills.filterNot { it.queryKey == entry.queryKey } + entry)
            .sortedByDescending { it.updatedAt }
            .take(8)
        cachedBills = next
        cacheWrite { cache?.writeBills(CachedCardBillsPayload(next)) }
    }

    fun cachedCardStatsFor(queryKey: String): CachedCardStatsEntry? =
        cachedCardStats.firstOrNull { it.queryKey == queryKey }

    suspend fun saveCachedCardStats(entry: CachedCardStatsEntry) {
        val next = (cachedCardStats.filterNot { it.queryKey == entry.queryKey } + entry)
            .sortedByDescending { it.updatedAt }
            .take(8)
        cachedCardStats = next
        cacheWrite { cache?.writeCardStats(CachedCardStatsPayload(next)) }
    }

    suspend fun queryDorm(room: DormReading) {
        val amount = withCard { runtime.electricityApi.balance(it, room.campus.value, room.building.value, room.room.value) }
        val next = room.record(currentTimeMillis(), amount)
        dormStore?.save(next)
        dorm = next
    }
}
