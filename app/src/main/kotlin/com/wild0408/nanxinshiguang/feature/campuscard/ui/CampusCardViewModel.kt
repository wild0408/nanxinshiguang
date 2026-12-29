package com.wild0408.nanxinshiguang.feature.campuscard.ui

import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.ui.viewmodel.SharedCampusCardViewModel
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardRepository
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverCount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CashierPayMethod
import com.wild0408.nanxinshiguang.feature.campuscard.data.ElecLocationOption
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityRepository
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

private class AndroidCampusCardDataSource(
    private val repository: CampusCardRepository,
) : CampusCardControllerDataSource {
    @Volatile
    var onReloadBills: (reset: Boolean, forceNetwork: Boolean) -> Unit = { _, _ -> }

    @Volatile
    var onRefreshAll: (forceNetwork: Boolean) -> Unit = {}

    @Volatile
    var onCashierPassword: suspend (String) -> Unit = {}

    override suspend fun getTurnoverCount(
        timeFrom: String?,
        timeTo: String?,
        turnoverType: String?,
    ) = repository.getTurnoverCount(timeFrom, timeTo, turnoverType)

    override suspend fun getTurnoverTrend(dateStr: String, yearly: Boolean) =
        repository.getTurnoverTrend(dateStr, yearly)

    override suspend fun getTurnoverCategoryStats(
        timeFrom: String,
        timeTo: String,
        type: Int,
    ) = repository.getTurnoverCategoryStats(timeFrom, timeTo, type)

    override suspend fun lostCard(account: String) = repository.lostCard(account)

    override suspend fun unlostCard(account: String, encodedPassword: String) =
        repository.unlostCard(account, encodedPassword)

    override suspend fun getSecureNumberKeyboard() = repository.getSecureNumberKeyboard()

    override suspend fun modifyPayLimit(
        account: String,
        accType: String,
        dayCostLimitYuan: Double,
        singleLimitYuan: Double,
        nonPwdLimitYuan: Double,
    ) = repository.modifyPayLimit(
        account = account,
        accType = accType,
        dayCostLimitYuan = dayCostLimitYuan,
        singleLimitYuan = singleLimitYuan,
        nonPwdLimitYuan = nonPwdLimitYuan,
    )

    override fun onReloadBillsRequested(reset: Boolean, forceNetwork: Boolean) =
        onReloadBills(reset, forceNetwork)

    override fun onRefreshAllRequested(forceNetwork: Boolean) = onRefreshAll(forceNetwork)

    override suspend fun onCashierPasswordSubmitted(encodedPassword: String) =
        onCashierPassword(encodedPassword)
}

@KoinViewModel
class CampusCardViewModel(
    private val repository: CampusCardRepository,
    private val electricityRepository: ElectricityRepository,
    private val appSettingsRepository: AppSettingsRepository,
) : SharedCampusCardViewModel(
    cardDataSource = AndroidCampusCardDataSource(repository),
) {

    val lowThresholdYuan: StateFlow<Float> = appSettingsRepository.getAppSettings()
        .map { it.campusCardLowThresholdYuan }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 20f)

    fun setLowThresholdYuan(thresholdYuan: Float) {
        viewModelScope.launch {
            appSettingsRepository.setCampusCardLowThreshold(thresholdYuan)
        }
    }

    private var turnoverTypesStudentId: String? = null
    private var refreshJob: Job? = null
    private var resumeOverviewJob: Job? = null
    private var billsJob: Job? = null
    @Volatile private var lastCardLoadedAt: Long = 0L
    @Volatile private var lastOverviewRefreshAt: Long = 0L

    private companion object {
        const val RESUME_REFRESH_THROTTLE_MS = 2_500L
    }

    private val elecLocationHelper = CampusCardElectricityLocationHelper(
        scope = viewModelScope,
        repository = repository,
        electricityRepository = electricityRepository,
        state = mutableState,
    )

    private val rechargeDelegate = CampusCardRechargeDelegate(
        scope = viewModelScope,
        repository = repository,
        state = mutableState,
        elecLocationHelper = elecLocationHelper,
        onRefreshAll = { refreshAll(forceNetwork = true) },
        onRequestCashierPassword = { title, subtitle ->
            openCashierKeyboard(title = title, subtitle = subtitle)
        },
    )

    init {
        val ds = cardDataSource as AndroidCampusCardDataSource
        ds.onReloadBills = ::loadBills
        ds.onRefreshAll = ::refreshAll
        ds.onCashierPassword = { encodedPassword ->
            val sheet = mutableState.value.rechargeSheet
            val order = sheet.orderInfo
            val method = sheet.selectedPayMethod
            if (order != null && method != null) {
                rechargeDelegate.executeCashierPay(order.orderId, method, encodedPassword)
            }
        }

        viewModelScope.launch {
            repository.summaryCacheFlow.collect { cached ->
                val studentId = repository.currentPortalStudentId()
                val matching = cached?.takeIf { studentId != null && it.studentId == studentId }
                var clearedStaleCard = false
                mutableState.update { state ->
                    val currentCard = state.card
                    val staleCard = matching != null &&
                        currentCard != null &&
                        matching.updatedAt > lastCardLoadedAt &&
                        (
                            matching.account != currentCard.account ||
                                kotlin.math.abs(matching.elecBalanceYuan - currentCard.primaryDisplayBalanceYuan) >= 0.005 ||
                                matching.isLost != currentCard.isLost ||
                                matching.isFrozen != currentCard.isFrozen
                            )
                    if (staleCard) clearedStaleCard = true
                    state.copy(
                        cachedSummary = matching,
                        card = if (staleCard) null else currentCard,
                    )
                }
                if (clearedStaleCard) {
                    refreshOverviewOnResume(ignoreThrottle = true)
                }
            }
        }
        elecLocationHelper.observeConfig()
        refreshAll()
    }

    fun refreshOverviewOnResume(ignoreThrottle: Boolean = false) {
        val now = System.currentTimeMillis()
        if (refreshJob?.isActive == true || resumeOverviewJob?.isActive == true) return
        if (!ignoreThrottle && now - lastOverviewRefreshAt < RESUME_REFRESH_THROTTLE_MS) return
        lastOverviewRefreshAt = now
        resumeOverviewJob = viewModelScope.launch {
            val studentId = repository.currentPortalStudentId()
            if (studentId.isNullOrBlank()) return@launch
            if (mutableState.value.notLoggedIn) {
                refreshAll(forceNetwork = true)
                return@launch
            }
            val previousCard = mutableState.value.card
            mutableState.update { it.copy(loadingOverview = true) }
            try {
                val card = repository.loadCardOverview()
                lastCardLoadedAt = System.currentTimeMillis()
                val balanceChanged = previousCard == null ||
                    previousCard.account != card.account ||
                    kotlin.math.abs(previousCard.primaryDisplayBalanceYuan - card.primaryDisplayBalanceYuan) >= 0.005
                mutableState.update {
                    it.copy(
                        initialized = true,
                        loadingOverview = false,
                        card = card,
                        error = null,
                    )
                }
                if (balanceChanged) {
                    loadBills(reset = true, forceNetwork = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutableState.update { it.copy(loadingOverview = false) }
            }
        }
    }

    fun refreshAll(forceNetwork: Boolean = false) {
        resumeOverviewJob?.cancel()
        refreshJob?.cancel()
        lastOverviewRefreshAt = System.currentTimeMillis()
        refreshJob = viewModelScope.launch {
            val studentId = repository.currentPortalStudentId()
            if (turnoverTypesStudentId != studentId) {
                turnoverTypesStudentId = studentId
                mutableState.update { it.copy(turnoverTypes = emptyList(), selectedTypeId = null) }
            }
            if (studentId.isNullOrBlank()) {
                mutableState.update {
                    it.copy(
                        initialized = true,
                        notLoggedIn = true,
                        loadingOverview = false,
                        cachedSummary = null,
                        card = null,
                        bills = emptyList(),
                        billsTotal = 0,
                        billsPage = 1,
                        billsNextPage = 2,
                        billLastSyncedAt = null,
                        error = null,
                    )
                }
                return@launch
            }

            val previous = mutableState.value
            val persistedSummary = previous.cachedSummary ?: repository.readSummaryCache()
            val currentSummary = persistedSummary?.takeIf { it.studentId == studentId }
            val hasMatchingCache = previous.cachedSummary?.studentId == studentId
            if (!hasMatchingCache) {
                billsJob?.cancel()
                mutableState.update {
                    it.copy(
                        cachedSummary = currentSummary,
                        card = null,
                        bills = emptyList(),
                        billsTotal = 0,
                        billsPage = 1,
                        billsNextPage = 2,
                        loadingBills = false,
                        loadingMoreBills = false,
                        billSyncing = false,
                        billLastSyncedAt = null,
                        billSummary = CampusCardTurnoverCount(0L, 0L),
                    )
                }
            }
            mutableState.update { it.copy(notLoggedIn = false, loadingOverview = true, error = null) }
            launch {
                repository.turnoverTypes(studentId, forceNetwork)
                    .catch { AppLog.d("CampusCardVM", "Transaction types refresh failed") }
                    .collect { types ->
                        if (repository.currentPortalStudentId() == studentId) {
                            mutableState.update { it.copy(turnoverTypes = types) }
                        }
                    }
            }
            val cachedAccount = mutableState.value.card?.account
                ?: mutableState.value.cachedSummary?.takeIf { it.studentId == studentId }?.account
            if (!cachedAccount.isNullOrBlank()) {
                loadBills(reset = true, forceNetwork = forceNetwork)
            }
            if (mutableState.value.activeTab == CampusCardTab.STATS) {
                loadStats()
            }

            val t0 = System.currentTimeMillis()
            try {
                val card = repository.loadCardOverview()
                lastCardLoadedAt = System.currentTimeMillis()
                AppLog.d("CampusCardVM", "card overview ready in ${System.currentTimeMillis() - t0}ms")
                val accountChanged = cachedAccount != card.account
                mutableState.update {
                    it.copy(
                        initialized = true,
                        loadingOverview = false,
                        card = card,
                        error = null,
                    )
                }
                if (cachedAccount.isNullOrBlank() || accountChanged) {
                    loadBills(reset = true, forceNetwork = forceNetwork)
                }
                rechargeDelegate.preloadRechargeFeeConfigs()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    it.copy(
                        initialized = true,
                        loadingOverview = false,
                        error = e.message ?: "校园一卡通数据加载失败",
                    )
                }
            }
        }
    }

    // ==================== 账单流水（Android Room 增量缓存） ====================

    fun loadBills(reset: Boolean, forceNetwork: Boolean = false) {
        val current = mutableState.value
        if (current.notLoggedIn) return
        if (!reset && (
                current.loadingBills ||
                    current.loadingMoreBills ||
                    current.billsNextPage <= 0 ||
                    current.bills.size >= current.billsTotal
            )
        ) return

        val account = current.card?.account ?: current.cachedSummary?.account
        if (account.isNullOrBlank()) return

        val keyword = current.searchQuery.trim().takeIf { it.isNotEmpty() }
        val (timeFrom, timeTo) = if (current.filterByMonth && keyword == null) {
            campusCardMonthDateBounds(current.selectedYearMonth)
        } else {
            null to null
        }
        val query = CampusCardRepository.BillQuery(
            from = timeFrom,
            to = timeTo,
            type = if (keyword == null) current.selectedTypeId else null,
            keyword = keyword,
        )
        val targetPage = if (reset) 1 else current.billsNextPage

        if (reset) billsJob?.cancel()
        billsJob = viewModelScope.launch {
            mutableState.update {
                if (reset) it.copy(loadingBills = true, loadingMoreBills = false, billSyncing = false)
                else it.copy(loadingMoreBills = true)
            }
            try {
                val studentId = repository.currentPortalStudentId()
                    ?.takeIf { it.isNotBlank() }
                    ?: error("请先绑定统一身份认证")

                val cached = repository.readCachedBills(studentId, account, query)
                if (reset) {
                    mutableState.update { state ->
                        if (!isCurrentBillQuery(state, query, account)) {
                            state
                        } else if (cached != null) {
                            state.copy(
                                bills = cached.page.records,
                                billsTotal = cached.page.total,
                                billsPage = (cached.nextPage - 1).coerceAtLeast(1),
                                billsNextPage = cached.nextPage,
                                loadingBills = false,
                                loadingMoreBills = false,
                                billSyncing = false,
                                billLastSyncedAt = cached.updatedAt.takeIf { it > 0L },
                                billSummary = cached.summary,
                            )
                        } else {
                            // 新筛选条件没有缓存时，清掉上一条件的流水，避免旧账单留在当前列表中。
                            state.copy(
                                bills = emptyList(),
                                billsTotal = 0,
                                billsPage = 1,
                                billsNextPage = 2,
                                billLastSyncedAt = null,
                                billSummary = CampusCardTurnoverCount(0L, 0L),
                            )
                        }
                    }
                }

                val now = System.currentTimeMillis()
                val currentMonthStart = campusCardMonthDateBounds(campusCardCurrentYearMonthString()).first
                val freshnessWindow = when {
                    keyword != null -> 2 * 60 * 1000L
                    timeFrom == currentMonthStart -> 2 * 60 * 1000L
                    else -> 12 * 60 * 60 * 1000L
                }
                val cacheIsFresh = cached != null &&
                    cached.updatedAt > 0L &&
                    now - cached.updatedAt < freshnessWindow
                if (reset && cacheIsFresh && !forceNetwork) {
                    mutableState.update { state ->
                        if (!isCurrentBillQuery(state, query, account)) state
                        else state.copy(loadingBills = false, billSyncing = false)
                    }
                    return@launch
                }

                mutableState.update {
                    it.copy(
                        loadingBills = reset && it.bills.isEmpty(),
                        loadingMoreBills = !reset,
                        billSyncing = true,
                    )
                }

                val (synced, count) = coroutineScope {
                    val syncDeferred = async {
                        repository.syncBills(
                            studentId = studentId,
                            account = account,
                            query = query,
                            startPage = targetPage,
                        )
                    }
                    val countDeferred = if (reset) {
                        async {
                            runCatching {
                                repository.getTurnoverCount(
                                    timeFrom = timeFrom,
                                    timeTo = timeTo,
                                    turnoverType = query.type,
                                )
                            }.getOrNull()
                        }
                    } else null
                    syncDeferred.await() to countDeferred?.await()
                }

                if (reset && count != null) {
                    repository.saveCachedBillSummary(studentId, account, query, count)
                }
                mutableState.update { state ->
                    if (!isCurrentBillQuery(state, query, account)) state
                    else state.copy(
                        loadingBills = false,
                        loadingMoreBills = false,
                        billSyncing = false,
                        bills = synced.page.records,
                        billsTotal = synced.page.total,
                        billsPage = (synced.nextPage - 1).coerceAtLeast(1),
                        billsNextPage = synced.nextPage,
                        billSummary = count ?: synced.summary,
                        billLastSyncedAt = synced.updatedAt.takeIf { it > 0L },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    it.copy(
                        loadingBills = false,
                        loadingMoreBills = false,
                        billSyncing = false,
                        toastMessage = if (it.bills.isNotEmpty()) {
                            "账单同步失败，当前显示本地缓存"
                        } else {
                            e.message ?: "账单加载失败"
                        },
                    )
                }
            }
        }
    }

    private fun isCurrentBillQuery(
        state: CampusCardUiState,
        query: CampusCardRepository.BillQuery,
        account: String,
    ): Boolean {
        val keyword = state.searchQuery.trim().takeIf { it.isNotEmpty() }
        val (from, to) = if (state.filterByMonth && keyword == null) {
            campusCardMonthDateBounds(state.selectedYearMonth)
        } else {
            null to null
        }
        val currentQuery = CampusCardRepository.BillQuery(
            from = from,
            to = to,
            type = if (keyword == null) state.selectedTypeId else null,
            keyword = keyword,
        )
        val currentAccount = state.card?.account
            ?: state.cachedSummary?.account
        return currentQuery == query && currentAccount == account
    }

    // ==================== 原生充值（委托给 CampusCardRechargeDelegate） ====================

    fun openRechargeSheet() = rechargeDelegate.openRechargeSheet()
    fun openElectricityRechargeSheet() = rechargeDelegate.openElectricityRechargeSheet()
    fun startEditingElecRoom() = rechargeDelegate.startEditingElecRoom()
    fun cancelEditingElecRoom() = rechargeDelegate.cancelEditingElecRoom()
    fun selectElecCampus(campus: ElecLocationOption) = rechargeDelegate.selectElecCampus(campus)
    fun selectElecBuilding(building: ElecLocationOption) = rechargeDelegate.selectElecBuilding(building)
    fun selectElecRoom(room: ElecLocationOption) = rechargeDelegate.selectElecRoom(room)
    fun updateRechargeTarget(targetId: String) = rechargeDelegate.updateRechargeTarget(targetId)
    fun updateRechargeAmount(raw: String) = rechargeDelegate.updateRechargeAmount(raw)
    fun proceedToPayMethod() = rechargeDelegate.proceedToPayMethod()
    fun selectPayMethod(method: CashierPayMethod) = rechargeDelegate.selectPayMethod(method)
    fun confirmCashierPay() = rechargeDelegate.confirmCashierPay()
    fun checkQrPaymentNow() = rechargeDelegate.checkQrPaymentNow()
    fun stepBackRechargeSheet() = rechargeDelegate.stepBackRechargeSheet()
    fun dismissRechargeSheet() = rechargeDelegate.dismissRechargeSheet()

    override fun onCleared() {
        rechargeDelegate.onCleared()
        super.onCleared()
    }
}
