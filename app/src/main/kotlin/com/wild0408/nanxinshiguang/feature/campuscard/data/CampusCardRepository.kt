package com.wild0408.nanxinshiguang.feature.campuscard.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.wild0408.nanxinshiguang.core.account.AccountScopedStore
import com.wild0408.nanxinshiguang.feature.portal.data.PortalLoginResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalService
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.storage.SecureCrypto
import com.wild0408.nanxinshiguang.core.storage.db.main.CampusCardCacheDao
import com.wild0408.nanxinshiguang.core.storage.db.main.CampusCardSyncStateEntity
import com.wild0408.nanxinshiguang.core.storage.db.main.toBill
import com.wild0408.nanxinshiguang.core.storage.db.main.toCache
import io.ktor.http.Url
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single
import kotlin.time.Clock
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository

/**
 * 校园一卡通数据仓库。
 *
 * 与现有 [ElectricityRepository] 完全解耦：
 * - 使用独立的 DataStore key（`icard_campus_*`），绝不读写电费模块的 `electricity_*` 键；
 * - 复用 [PortalService.ICARD] 统一身份认证换取 `synjones-auth` JWT，401 自动静默刷新重试一次；
 * - 缓存最近一次校园卡余额摘要，便于页面秒开与服务页卡片展示。
 */
@Single
class CampusCardRepository(
    @Named("ApiConfig") private val store: DataStore<Preferences>,
    private val api: CampusCardApi,
    private val portalCredentialRepository: PortalCredentialRepository,
    private val portalSession: PortalSession,
    private val secureCrypto: SecureCrypto,
    private val billCache: CampusCardCacheDao,
) : AccountScopedStore {
    override val storeName: String = "CampusCardRepository"
    private object Keys {
        val legacyPlainToken = stringPreferencesKey("icard_campus_token")
        val tokenCipher = stringPreferencesKey("icard_campus_token_cipher")
        val tokenIv = stringPreferencesKey("icard_campus_token_iv")
        val tokenStudent = stringPreferencesKey("icard_campus_token_student")
        val turnoverTypesCache = stringPreferencesKey("icard_campus_turnover_types")
        val summaryCache = stringPreferencesKey("icard_campus_summary_cache")
        val billCacheVersion = intPreferencesKey("icard_campus_bill_cache_version")
    }

    private val json = Json { ignoreUnknownKeys = true }
    private var turnoverTypesGeneration = 0L
    private val authMutex = Mutex()
    private val billCacheMutex = Mutex()
    private var billCacheGeneration = 0L
    private var billCacheStudentId: String? = null
    private var billCacheVersionChecked = false
    @Volatile private var memoryStudentId: String? = null
    @Volatile private var memoryToken: String? = null

    private companion object {
        const val TURNOVER_TYPES_TTL_MS = 7 * 24 * 60 * 60 * 1000L
        const val BILL_CACHE_VERSION = 2
        const val TAG = "CampusCardRepo"
    }

    val summaryCacheFlow: Flow<CampusCardSummaryCache?> = store.data.map { prefs ->
        prefs[Keys.summaryCache]?.let { raw ->
            runCatching { json.decodeFromString<CampusCardSummaryCache>(raw) }.getOrNull()
        }
    }

    suspend fun readSummaryCache(): CampusCardSummaryCache? = summaryCacheFlow.first()

    suspend fun currentPortalStudentId(): String? {
        if (portalCredentialRepository.state.value is PortalBindingState.Loading) {
            portalCredentialRepository.load()
        }
        return (portalCredentialRepository.state.value as? PortalBindingState.Bound)?.bundle?.studentId
    }

    /**
     * 跨模块共享 `icard.nuist.edu.cn` 的 `synjones-auth` JWT（一卡通与宿舍电费共用同一单点会话，
     * 避免双端各自走 CAS 换票导致服务端互相踢下线、频繁触发 401 重登）。
     */
    suspend fun acquireSharedIcardToken(
        forceRefresh: Boolean = false,
        failedToken: String? = null,
    ): Pair<String, String> = ensureToken(forceRefresh = forceRefresh, failedToken = failedToken)

    private suspend fun ensureToken(
        forceRefresh: Boolean = false,
        failedToken: String? = null,
    ): Pair<String, String> {
        val currentState = portalCredentialRepository.state.value
        val boundStudent = (currentState as? PortalBindingState.Bound)?.bundle?.studentId?.takeIf { it.isNotBlank() }
        if (!forceRefresh && boundStudent != null) {
            val memTok = memoryToken
            if (!memTok.isNullOrBlank() && memoryStudentId == boundStudent) {
                return boundStudent to memTok
            }
        }

        return authMutex.withLock {
            val t0 = System.currentTimeMillis()
            if (portalCredentialRepository.state.value is PortalBindingState.Loading) {
                portalCredentialRepository.load()
            }
            val bound = portalCredentialRepository.state.value as? PortalBindingState.Bound
                ?: error("请先绑定统一身份认证")
            val studentId = bound.bundle.studentId?.takeIf { it.isNotBlank() }
                ?: error("统一认证凭据中缺少学号，请重新绑定")

            // 并发 401 去重：若前一个协程已刷新出新 Token，直接复用，避免重复走 CAS 登录
            if (forceRefresh && failedToken != null) {
                val latest = memoryToken
                if (!latest.isNullOrBlank() && memoryStudentId == studentId && latest != failedToken) {
                    AppLog.d(TAG, "ensureToken: 复用并发已刷新 Token (${System.currentTimeMillis() - t0}ms)")
                    return@withLock studentId to latest
                }
            }

            if (!forceRefresh) {
                val memTok = memoryToken
                if (!memTok.isNullOrBlank() && memoryStudentId == studentId) {
                    return@withLock studentId to memTok
                }
                val prefs = store.data.first()
                val cachedStudent = prefs[Keys.tokenStudent]
                val cipher = prefs[Keys.tokenCipher]
                val iv = prefs[Keys.tokenIv]
                val cachedToken = if (!cipher.isNullOrBlank() && !iv.isNullOrBlank()) {
                    secureCrypto.decrypt(cipher, iv)
                } else {
                    null
                }
                if (!cachedToken.isNullOrBlank() && cachedStudent == studentId) {
                    memoryStudentId = studentId
                    memoryToken = cachedToken
                    AppLog.d(TAG, "ensureToken: 命中本地加密缓存 (${System.currentTimeMillis() - t0}ms)")
                    return@withLock studentId to cachedToken
                }
            }

            var lastMessage = "一卡通统一认证未返回登录票据"
            for (shouldForce in listOf(forceRefresh, true).distinct()) {
                val casT0 = System.currentTimeMillis()
                when (val result = if (shouldForce) {
                    portalSession.verifyCredential(PortalService.ICARD)
                } else {
                    portalSession.ensureLoggedIn(PortalService.ICARD)
                }) {
                    is PortalLoginResult.Success -> {
                        val ticket = extractCampusCardJwt(result.landingUrl)
                        if (ticket != null) {
                            memoryStudentId = studentId
                            memoryToken = ticket
                            val encrypted = secureCrypto.encrypt(ticket)
                            store.edit { prefs ->
                                prefs.remove(Keys.legacyPlainToken)
                                if (encrypted != null) {
                                    prefs[Keys.tokenCipher] = encrypted.encryptedData
                                    prefs[Keys.tokenIv] = encrypted.iv
                                    prefs[Keys.tokenStudent] = studentId
                                } else {
                                    prefs.remove(Keys.tokenCipher)
                                    prefs.remove(Keys.tokenIv)
                                    prefs.remove(Keys.tokenStudent)
                                }
                            }
                            AppLog.d(TAG, "ensureToken: CAS 换取成功 force=$shouldForce (${System.currentTimeMillis() - casT0}ms)")
                            return@withLock studentId to ticket
                        }
                        lastMessage = "一卡通统一认证未返回登录票据"
                    }
                    is PortalLoginResult.CredentialInvalid -> error(result.message)
                    is PortalLoginResult.NetworkError -> error(result.message)
                    is PortalLoginResult.LoginError -> error(result.message)
                    is PortalLoginResult.MultiFactorRequired ->
                        error("新设备登录需要短信验证，请先在门户账号页完成一次验证")
                }
            }
            error(lastMessage)
        }
    }

    private suspend fun <T> withValidToken(block: suspend (studentId: String, token: String) -> T): T {
        val (studentId, token) = ensureToken(forceRefresh = false)
        return try {
            block(studentId, token)
        } catch (_: IcardUnauthorizedException) {
            AppLog.d(TAG, "withValidToken: 收到 401，触发静默刷新重试")
            val (refreshedStudent, refreshedToken) = ensureToken(forceRefresh = true, failedToken = token)
            block(refreshedStudent, refreshedToken)
        }
    }

    suspend fun loadCardOverview(): CampusCardAccount = withValidToken { studentId, token ->
        val t0 = System.currentTimeMillis()
        val cards = api.getCampusCards(token)
        val tCards = System.currentTimeMillis() - t0
        val primary = cards.firstOrNull { it.accStatus == 0 }
            ?: cards.firstOrNull()
            ?: error("未查询到校园卡信息")
        // 始终调用 queryCardDetail 获取 TSM 实时余额，避免 getCampusCards 列表缓存延迟；
        // 仅在非 401、非取消的异常时回退到列表项 primary。
        val tDetail0 = System.currentTimeMillis()
        val detail = try {
            api.queryCardDetail(token, primary.account) ?: primary
        } catch (e: IcardUnauthorizedException) {
            throw e
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            primary
        }
        val tDetail = System.currentTimeMillis() - tDetail0
        AppLog.d(TAG, "loadCardOverview 完成 getCampusCards=${tCards}ms detail=${tDetail}ms total=${System.currentTimeMillis() - t0}ms")
        saveSummaryCache(studentId, detail)
        detail
    }

    @Serializable
    private data class TurnoverTypesCache(
        val studentId: String,
        val updatedAt: Long,
        val types: List<CampusCardTurnoverType>,
    )

    fun turnoverTypes(studentId: String, forceRefresh: Boolean): Flow<List<CampusCardTurnoverType>> = flow {
        val generation = authMutex.withLock { turnoverTypesGeneration }
        val cached = store.data.first()[Keys.turnoverTypesCache]?.let { raw ->
            runCatching { json.decodeFromString<TurnoverTypesCache>(raw) }.getOrNull()
        }?.takeIf { it.studentId == studentId }
        if (currentPortalStudentId() != studentId) return@flow
        if (cached != null) {
            emit(cached.types)
            val age = Clock.System.now().toEpochMilliseconds() - cached.updatedAt
            if (!forceRefresh && age in 0 until TURNOVER_TYPES_TTL_MS) return@flow
        }
        val types = withValidToken { authenticatedStudent, token ->
            check(authenticatedStudent == studentId)
            api.getTurnoverTypes(token)
        }
        val saved = authMutex.withLock {
            if (generation != turnoverTypesGeneration || currentPortalStudentId() != studentId) return@withLock false
            val snapshot = TurnoverTypesCache(studentId, Clock.System.now().toEpochMilliseconds(), types)
            store.edit { it[Keys.turnoverTypesCache] = json.encodeToString(snapshot) }
            true
        }
        if (saved) emit(types)
    }

    suspend fun getBillPage(
        current: Int,
        size: Int = 20,
        account: String? = null,
        timeFrom: String? = null,
        timeTo: String? = null,
        turnoverType: String? = null,
        searchKeyword: String? = null,
    ): CampusCardBillPage = withValidToken { _, token ->
        api.getBillList(
            token = token,
            current = current,
            size = size,
            account = account,
            timeFrom = timeFrom,
            timeTo = timeTo,
            turnoverType = turnoverType,
            searchKeyword = searchKeyword,
        )
    }

    data class BillQuery(
        val from: String?,
        val to: String?,
        val type: String?,
        val keyword: String?,
    ) {
        val key: String
            get() = listOf(from, to, type, keyword).joinToString("") {
                if (it == null) "-:" else "${it.length}:$it"
            }
    }

    data class CachedBills(
        val page: CampusCardBillPage,
        val nextPage: Int,
        val updatedAt: Long,
        val summary: CampusCardTurnoverCount,
    )

    private suspend fun prepareCacheStudentLocked(studentId: String) {
        check(currentPortalStudentId() == studentId) { "一卡通账号已切换" }
        if (!billCacheVersionChecked) {
            val savedVersion = store.data.first()[Keys.billCacheVersion] ?: 1
            if (savedVersion < BILL_CACHE_VERSION) {
                billCache.clear()
                billCacheGeneration++
                billCacheStudentId = null
                store.edit { it[Keys.billCacheVersion] = BILL_CACHE_VERSION }
            }
            billCacheVersionChecked = true
        }
        if (billCacheStudentId != studentId) {
            billCache.clearExceptStudent(studentId)
            billCacheGeneration++
            billCacheStudentId = studentId
        }
    }

    suspend fun readCachedBills(
        studentId: String,
        account: String,
        query: BillQuery,
    ): CachedBills? = billCacheMutex.withLock {
        if (currentPortalStudentId() != studentId) return@withLock null
        prepareCacheStudentLocked(studentId)
        val metadata = billCache.getSyncState(studentId, account, query.key) ?: return@withLock null
        val records = billCache.loadBills(studentId, account, query.key).map { it.toBill() }
        CachedBills(
            page = CampusCardBillPage(metadata.total, records),
            nextPage = metadata.nextPage,
            updatedAt = metadata.lastSuccessfulSyncAt,
            summary = CampusCardTurnoverCount(metadata.expensesFen, metadata.incomeFen),
        )
    }

    suspend fun syncBills(
        studentId: String,
        account: String,
        query: BillQuery,
        startPage: Int,
        full: Boolean = false,
    ): CachedBills {
        val cached = readCachedBills(studentId, account, query)
        val generation = billCacheMutex.withLock {
            prepareCacheStudentLocked(studentId)
            billCacheGeneration
        }
        val known = cached?.page?.records.orEmpty().mapTo(HashSet()) { it.orderId }
        val fetched = mutableListOf<com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardBillItem>()
        var pageNumber = startPage
        var total: Int
        var exhausted: Boolean
        while (true) {
            val fetchedPage = pageNumber
            val page = withValidToken { authenticatedStudent, token ->
                check(authenticatedStudent == studentId) { "一卡通账号已切换" }
                api.getBillList(
                    token = token,
                    current = fetchedPage,
                    size = 20,
                    account = account,
                    timeFrom = query.from,
                    timeTo = query.to,
                    turnoverType = query.type,
                    searchKeyword = query.keyword,
                )
            }
            total = page.total
            fetched += page.records
            exhausted = page.records.isEmpty() || fetchedPage.toLong() * 20 >= total
            pageNumber = fetchedPage + 1

            val overlapFound = page.records.takeLast(3).let { tail ->
                tail.isNotEmpty() && tail.all { it.orderId in known }
            }
            val cappedIncrementalSync = !full && startPage == 1 && pageNumber > 5
            if (exhausted || startPage > 1 || (!full && startPage == 1 &&
                    (cached == null || overlapFound || cappedIncrementalSync))
            ) break
        }

        val updatedAt = if (startPage == 1) Clock.System.now().toEpochMilliseconds()
            else cached?.updatedAt ?: 0L
        val nextPage = when {
            exhausted -> 0
            startPage > 1 -> pageNumber
            cached?.nextPage == 0 -> 0
            else -> maxOf(cached?.nextPage ?: 1, pageNumber)
        }
        return billCacheMutex.withLock {
            currentCoroutineContext().ensureActive()
            prepareCacheStudentLocked(studentId)
            check(generation == billCacheGeneration) { "一卡通账号已切换" }
            val currentState = billCache.getSyncState(studentId, account, query.key)
            val state = CampusCardSyncStateEntity(
                studentId = studentId,
                account = account,
                filterKey = query.key,
                total = total,
                nextPage = nextPage,
                lastSuccessfulSyncAt = updatedAt,
                expensesFen = currentState?.expensesFen ?: 0L,
                incomeFen = currentState?.incomeFen ?: 0L,
            )
            billCache.save(
                items = fetched.map { it.toCache(studentId, account, query.key) },
                state = state,
            )
            CachedBills(
                page = CampusCardBillPage(
                    total,
                    billCache.loadBills(studentId, account, query.key).map { it.toBill() },
                ),
                nextPage = nextPage,
                updatedAt = updatedAt,
                summary = CampusCardTurnoverCount(state.expensesFen, state.incomeFen),
            )
        }
    }

    suspend fun saveCachedBillSummary(
        studentId: String,
        account: String,
        query: BillQuery,
        summary: CampusCardTurnoverCount,
    ) = billCacheMutex.withLock {
        if (currentPortalStudentId() != studentId) return@withLock
        prepareCacheStudentLocked(studentId)
        val cached = billCache.getSyncState(studentId, account, query.key) ?: return@withLock
        billCache.upsertSyncState(
            cached.copy(expensesFen = summary.expensesFen, incomeFen = summary.incomeFen)
        )
    }

    suspend fun getTurnoverCount(
        timeFrom: String? = null,
        timeTo: String? = null,
        turnoverType: String? = null,
    ): CampusCardTurnoverCount = withValidToken { _, token ->
        api.getTurnoverCount(token, timeFrom, timeTo, turnoverType)
    }

    suspend fun getTurnoverTrend(dateStr: String, isYearly: Boolean): List<CampusCardTrendPoint> =
        withValidToken { _, token ->
            api.getTurnoverTrend(token, dateStr, isYearly)
        }

    suspend fun getTurnoverCategoryStats(
        timeFrom: String,
        timeTo: String,
        type: Int = 2,
    ): List<CampusCardCategoryStat> = withValidToken { _, token ->
        api.getTurnoverCategoryStats(token, timeFrom, timeTo, type)
    }

    suspend fun getSecureNumberKeyboard(): SecureNumberKeyboard = withValidToken { _, token ->
        api.getSecureNumberKeyboard(token)
    }

    suspend fun lostCard(account: String): String = withValidToken { _, token ->
        api.lostCard(token, account)
    }

    suspend fun unlostCard(account: String, encodedPassword: String?): String = withValidToken { _, token ->
        api.unlostCard(token, account, encodedPassword)
    }

    suspend fun modifyPayLimit(
        account: String,
        accType: String,
        dayCostLimitYuan: Double,
        singleLimitYuan: Double,
        nonPwdLimitYuan: Double,
    ): String = withValidToken { _, token ->
        api.modifyPayLimit(
            token = token,
            account = account,
            accType = accType,
            dayCostLimitYuan = dayCostLimitYuan,
            singleLimitYuan = singleLimitYuan,
            nonPwdLimitYuan = nonPwdLimitYuan,
        )
    }

    suspend fun getRechargeFeeConfig(
        feeItemId: String = CampusCardApi.RECHARGE_FEE_ITEM_ID,
    ): RechargeFeeConfig = withValidToken { _, token ->
        api.getRechargeFeeConfig(token, feeItemId)
    }

    suspend fun getElectricityLocations(
        level: Int,
        campusId: String? = null,
        buildingId: String? = null,
    ): List<ElecLocationOption> = withValidToken { _, token ->
        api.getElectricityLocations(token, level, campusId, buildingId)
    }

    suspend fun getElectricityRoomThirdData(
        campusId: String,
        buildingId: String,
        roomId: String,
        customInfo: String,
    ): ElecRoomThirdData = withValidToken { _, token ->
        api.getElectricityRoomThirdData(token, campusId, buildingId, roomId, customInfo)
    }

    suspend fun createElectricityOrderAndFetchCashier(
        campusId: String,
        buildingId: String,
        roomId: String,
        customInfo: String,
        amountYuan: Double,
        viewFlag: String,
    ): CashierOrderInfo = withValidToken { _, token ->
        val roomData = api.getElectricityRoomThirdData(token, campusId, buildingId, roomId, customInfo)
        val orderId = api.createElectricityOrder(
            token = token,
            amountYuan = amountYuan,
            thirdPartyJson = roomData.thirdPartyJson,
            viewFlag = viewFlag,
        )
        api.getCashierPayInfo(token, orderId)
    }

    suspend fun createOrderAndFetchCashier(
        targetAccountId: String,
        amountYuan: Double,
    ): CashierOrderInfo = withValidToken { _, token ->
        val orderId = api.createRechargeOrder(
            token = token,
            targetAccountId = targetAccountId,
            amountYuan = amountYuan,
        )
        api.getCashierPayInfo(token, orderId)
    }

    suspend fun submitPay(
        orderId: String,
        method: CashierPayMethod,
        encodedPassword: String? = null,
        fallbackAccountNo: String? = null,
        fallbackCccType: String? = null,
    ): CashierPayResult = withValidToken { _, token ->
        var resolvedAcc = fallbackAccountNo
        var resolvedCcc = fallbackCccType
        if (method.isCardOrAccount) {
            val (acc, ccc) = runCatching {
                api.fetchCashierDeductAccount(token, orderId, method)
            }.getOrDefault(null to null)
            if (!acc.isNullOrBlank()) resolvedAcc = acc
            if (!ccc.isNullOrBlank()) resolvedCcc = ccc
        }
        api.submitCashierPay(
            token = token,
            orderId = orderId,
            method = method,
            encodedPassword = encodedPassword,
            accountNo = resolvedAcc,
            cccType = resolvedCcc,
        )
    }

    suspend fun queryOrderStatus(orderId: String, payId: String? = null): CashierOrderStatus? =
        withValidToken { _, token ->
            api.queryOrderStatus(token, orderId, payId)
        }

    suspend fun cancelOrder(orderId: String) {
        runCatching {
            withValidToken { _, token -> api.deleteOrder(token, orderId) }
        }
    }

    suspend fun clear() = authMutex.withLock {
        turnoverTypesGeneration++
        billCacheMutex.withLock {
            billCacheGeneration++
            billCacheStudentId = null
            billCache.clear()
        }
        memoryStudentId = null
        memoryToken = null
        store.edit { prefs ->
            prefs.remove(Keys.legacyPlainToken)
            prefs.remove(Keys.tokenCipher)
            prefs.remove(Keys.tokenIv)
            prefs.remove(Keys.tokenStudent)
            prefs.remove(Keys.turnoverTypesCache)
            prefs.remove(Keys.summaryCache)
        }
    }

    override suspend fun onAccountSwitched(previousAccountId: String?, newAccountId: String) {
        if (previousAccountId == newAccountId) return
        clear()
    }

    override suspend fun onAccountUnbound() {
        clear()
    }

    private suspend fun saveSummaryCache(studentId: String, card: CampusCardAccount) {
        val summary = CampusCardSummaryCache(
            studentId = studentId,
            account = card.account,
            cardName = card.cardName,
            totalCardBalanceYuan = card.primaryDisplayBalanceYuan,
            elecBalanceYuan = card.elecBalanceYuan,
            isLost = card.isLost,
            isFrozen = card.isFrozen,
            maskedBankAcc = card.maskedBankAcc,
            updatedAt = Clock.System.now().toEpochMilliseconds(),
        )
        store.edit { prefs ->
            prefs[Keys.summaryCache] = json.encodeToString(summary)
        }
    }

    private fun extractCampusCardJwt(landingUrl: String): String? = runCatching {
        val url = Url(landingUrl)
        url.parameters["synjones-auth"]?.trim()?.takeIf(String::isNotEmpty)
            ?: url.parameters["ticket"]?.trim()?.takeIf(String::isNotEmpty)
    }.getOrNull()
}
