package com.wild0408.nanxinshiguang.feature.campuscard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverCount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CashierPayMethod
import com.wild0408.nanxinshiguang.feature.campuscard.data.ElecLocationOption
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardRepository
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityRepository
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel
import java.util.Calendar
import java.util.Locale

private enum class KeyboardPurpose {
    UNLOST_CARD,
    CASHIER_PAY,
}

@KoinViewModel
class CampusCardViewModel(
    private val repository: CampusCardRepository,
    private val electricityRepository: ElectricityRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CampusCardUiState())
    val state: StateFlow<CampusCardUiState> = _state.asStateFlow()

    private var turnoverTypesStudentId: String? = null
    private var refreshJob: Job? = null
    private var resumeOverviewJob: Job? = null
    private var billsJob: Job? = null
    private var statsJob: Job? = null
    private var keyboardJob: Job? = null
    private var keyboardPurpose: KeyboardPurpose = KeyboardPurpose.UNLOST_CARD
    @Volatile private var lastCardLoadedAt: Long = 0L
    @Volatile private var lastOverviewRefreshAt: Long = 0L

    private companion object {
        const val RESUME_REFRESH_THROTTLE_MS = 2_500L
    }

    private val elecLocationHelper = CampusCardElectricityLocationHelper(
        scope = viewModelScope,
        repository = repository,
        electricityRepository = electricityRepository,
        state = _state,
    )

    private val rechargeDelegate = CampusCardRechargeDelegate(
        scope = viewModelScope,
        repository = repository,
        state = _state,
        elecLocationHelper = elecLocationHelper,
        onRefreshAll = { refreshAll(forceNetwork = true) },
        onRequestCashierPassword = { title, subtitle ->
            keyboardPurpose = KeyboardPurpose.CASHIER_PAY
            openSecureKeyboard(title = title, subtitle = subtitle)
        },
    )

    init {
        viewModelScope.launch {
            repository.summaryCacheFlow.collect { cached ->
                val studentId = repository.currentPortalStudentId()
                val matching = cached?.takeIf { studentId != null && it.studentId == studentId }
                var clearedStaleCard = false
                _state.update { state ->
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

    fun consumeToast() {
        _state.update { it.copy(toastMessage = null) }
    }

    fun switchTab(tab: CampusCardTab) {
        _state.update { it.copy(activeTab = tab) }
        if (tab == CampusCardTab.STATS && _state.value.trendPoints.isEmpty() && !_state.value.statsLoading) {
            loadStats()
        }
    }

    fun refreshOverviewOnResume(ignoreThrottle: Boolean = false) {
        val now = System.currentTimeMillis()
        if (refreshJob?.isActive == true || resumeOverviewJob?.isActive == true) return
        if (!ignoreThrottle && now - lastOverviewRefreshAt < RESUME_REFRESH_THROTTLE_MS) return
        lastOverviewRefreshAt = now
        resumeOverviewJob = viewModelScope.launch {
            val studentId = repository.currentPortalStudentId()
            if (studentId.isNullOrBlank()) return@launch
            if (_state.value.notLoggedIn) {
                refreshAll(forceNetwork = true)
                return@launch
            }
            val previousCard = _state.value.card
            _state.update { it.copy(loadingOverview = true) }
            try {
                val card = repository.loadCardOverview()
                lastCardLoadedAt = System.currentTimeMillis()
                val balanceChanged = previousCard == null ||
                    previousCard.account != card.account ||
                    kotlin.math.abs(previousCard.primaryDisplayBalanceYuan - card.primaryDisplayBalanceYuan) >= 0.005
                _state.update {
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
                _state.update { it.copy(loadingOverview = false) }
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
                _state.update { it.copy(turnoverTypes = emptyList(), selectedTypeId = null) }
            }
            if (studentId.isNullOrBlank()) {
                _state.update {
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

            val previous = _state.value
            val persistedSummary = previous.cachedSummary ?: repository.readSummaryCache()
            val currentSummary = persistedSummary?.takeIf { it.studentId == studentId }
            val hasMatchingCache = previous.cachedSummary?.studentId == studentId
            if (!hasMatchingCache) {
                billsJob?.cancel()
                _state.update {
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
            _state.update { it.copy(notLoggedIn = false, loadingOverview = true, error = null) }
            launch {
                repository.turnoverTypes(studentId, forceNetwork)
                    .catch { AppLog.d("CampusCardVM", "Transaction types refresh failed") }
                    .collect { types ->
                        if (repository.currentPortalStudentId() == studentId) {
                            _state.update { it.copy(turnoverTypes = types) }
                        }
                    }
            }
            val cachedAccount = _state.value.card?.account
                ?: _state.value.cachedSummary?.takeIf { it.studentId == studentId }?.account
            if (!cachedAccount.isNullOrBlank()) {
                loadBills(reset = true, forceNetwork = forceNetwork)
            }
            if (_state.value.activeTab == CampusCardTab.STATS) {
                loadStats()
            }

            val t0 = System.currentTimeMillis()
            try {
                val card = repository.loadCardOverview()
                lastCardLoadedAt = System.currentTimeMillis()
                AppLog.d("CampusCardVM", "card overview ready in ${System.currentTimeMillis() - t0}ms")
                val accountChanged = cachedAccount != card.account
                _state.update {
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
                _state.update {
                    it.copy(
                        initialized = true,
                        loadingOverview = false,
                        error = e.message ?: "校园一卡通数据加载失败",
                    )
                }
            }
        }
    }

    // ==================== 账单流水 ====================

    fun updateSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun clearSearch() {
        if (_state.value.searchQuery.isEmpty()) return
        _state.update { it.copy(searchQuery = "") }
        loadBills(reset = true)
    }

    fun submitSearch() {
        loadBills(reset = true)
    }

    fun selectTurnoverType(typeId: String?) {
        _state.update { it.copy(selectedTypeId = typeId) }
        loadBills(reset = true)
    }

    fun shiftBillMonth(delta: Int) {
        val (y, m) = campusCardParseYearMonth(_state.value.selectedYearMonth)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        val nextY = cal.get(Calendar.YEAR)
        val nextM = cal.get(Calendar.MONTH) + 1
        val curY = campusCardCurrentYearInt()
        val curM = campusCardCurrentMonthInt()
        if (nextY > curY || (nextY == curY && nextM > curM)) return
        val nextYm = String.format(Locale.US, "%04d-%02d", nextY, nextM)
        _state.update { it.copy(selectedYearMonth = nextYm, filterByMonth = true) }
        loadBills(reset = true)
    }

    fun toggleFilterByMonth(enabled: Boolean) {
        _state.update { it.copy(filterByMonth = enabled) }
        loadBills(reset = true)
    }

    fun loadBills(reset: Boolean, forceNetwork: Boolean = false) {
        val current = _state.value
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
            _state.update {
                if (reset) it.copy(loadingBills = true, loadingMoreBills = false, billSyncing = false)
                else it.copy(loadingMoreBills = true)
            }
            try {
                val studentId = repository.currentPortalStudentId()
                    ?.takeIf { it.isNotBlank() }
                    ?: error("请先绑定统一身份认证")

                val cached = repository.readCachedBills(studentId, account, query)
                if (reset) {
                    _state.update { state ->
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
                    _state.update { state ->
                        if (!isCurrentBillQuery(state, query, account)) state
                        else state.copy(loadingBills = false, billSyncing = false)
                    }
                    return@launch
                }

                _state.update {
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
                _state.update { state ->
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
                _state.update {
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

    // ==================== 消费统计 ====================

    fun setStatsYearly(yearly: Boolean) {
        _state.update { it.copy(statsYearly = yearly) }
        loadStats()
    }

    fun shiftStatsPeriod(delta: Int) {
        val cur = _state.value
        val curY = campusCardCurrentYearInt()
        val curM = campusCardCurrentMonthInt()
        if (cur.statsYearly) {
            val nextY = (cur.statsYear + delta).coerceIn(2015, curY)
            if (nextY == cur.statsYear) return
            _state.update { it.copy(statsYear = nextY) }
        } else {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, cur.statsYear)
                set(Calendar.MONTH, cur.statsMonth - 1)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, delta)
            }
            val nextY = cal.get(Calendar.YEAR)
            val nextM = cal.get(Calendar.MONTH) + 1
            if (nextY > curY || (nextY == curY && nextM > curM)) return
            _state.update {
                it.copy(
                    statsYear = nextY,
                    statsMonth = nextM,
                )
            }
        }
        loadStats()
    }

    fun loadStats() {
        val cur = _state.value
        if (cur.notLoggedIn) return
        val dateStr = if (cur.statsYearly) {
            cur.statsYear.toString()
        } else {
            String.format(Locale.US, "%04d-%02d", cur.statsYear, cur.statsMonth)
        }
        val (timeFrom, timeTo) = if (cur.statsYearly) {
            "${cur.statsYear}-01-01" to "${cur.statsYear}-12-31"
        } else {
            campusCardMonthDateBounds(dateStr)
        }

        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            _state.update { it.copy(statsLoading = true) }
            try {
                val (summary, trend, categories) = coroutineScope {
                    val countDeferred = async { repository.getTurnoverCount(timeFrom, timeTo) }
                    val trendDeferred = async { repository.getTurnoverTrend(dateStr, cur.statsYearly) }
                    val catDeferred = async { repository.getTurnoverCategoryStats(timeFrom, timeTo, type = 2) }
                    Triple(countDeferred.await(), trendDeferred.await(), catDeferred.await())
                }
                _state.update {
                    it.copy(
                        statsLoading = false,
                        statsSummary = summary,
                        trendPoints = trend,
                        expenseCategories = categories,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        statsLoading = false,
                        toastMessage = e.message ?: "消费统计加载失败",
                    )
                }
            }
        }
    }

    // ==================== 挂失 / 安全键盘解挂 / 限额修改 ====================

    fun lostCard() {
        val account = _state.value.card?.account ?: return
        viewModelScope.launch {
            _state.update { it.copy(actionLoading = true) }
            try {
                val msg = repository.lostCard(account)
                _state.update { it.copy(actionLoading = false, toastMessage = msg) }
                refreshAll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(actionLoading = false, toastMessage = e.message ?: "挂失失败") }
            }
        }
    }

    fun openUnlostKeyboard() {
        keyboardPurpose = KeyboardPurpose.UNLOST_CARD
        openSecureKeyboard(
            title = "输入校园卡密码解挂",
            subtitle = "请点击下方安全键盘输入 6 位查询密码",
        )
    }

    private fun openSecureKeyboard(title: String, subtitle: String) {
        _state.update {
            it.copy(
                keyboardDialog = SecureKeyboardDialogState(
                    visible = true,
                    title = title,
                    subtitle = subtitle,
                    loading = true,
                ),
            )
        }
        reloadSecureKeyboard()
    }

    fun reloadSecureKeyboard() {
        keyboardJob?.cancel()
        keyboardJob = viewModelScope.launch {
            _state.update {
                it.copy(keyboardDialog = it.keyboardDialog.copy(loading = true, inputMapped = "", error = null))
            }
            try {
                val kb = repository.getSecureNumberKeyboard()
                _state.update {
                    it.copy(keyboardDialog = it.keyboardDialog.copy(loading = false, keyboard = kb))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        keyboardDialog = it.keyboardDialog.copy(
                            loading = false,
                            error = e.message ?: "安全键盘加载失败",
                        ),
                    )
                }
            }
        }
    }

    fun dismissSecureKeyboard() {
        _state.update { it.copy(keyboardDialog = SecureKeyboardDialogState()) }
    }

    fun onSecureKeyClick(index: Int) {
        val dlg = _state.value.keyboardDialog
        if (dlg.submitting || dlg.loading) return
        val kb = dlg.keyboard ?: return
        val mapped = kb.charAt(index) ?: return
        if (dlg.inputMapped.length >= 6) return
        val updated = dlg.inputMapped + mapped
        _state.update {
            it.copy(keyboardDialog = it.keyboardDialog.copy(inputMapped = updated, error = null))
        }
        if (updated.length == 6) {
            submitSecureKeyboardPassword(kb.encodePassword(updated))
        }
    }

    fun onSecureKeyBackspace() {
        val dlg = _state.value.keyboardDialog
        if (dlg.submitting || dlg.inputMapped.isEmpty()) return
        _state.update {
            it.copy(keyboardDialog = it.keyboardDialog.copy(inputMapped = dlg.inputMapped.dropLast(1)))
        }
    }

    private fun submitSecureKeyboardPassword(encodedPassword: String) {
        viewModelScope.launch {
            _state.update { it.copy(keyboardDialog = it.keyboardDialog.copy(submitting = true, error = null)) }
            when (keyboardPurpose) {
                KeyboardPurpose.UNLOST_CARD -> {
                    val account = _state.value.card?.account ?: return@launch
                    try {
                        val msg = repository.unlostCard(account, encodedPassword)
                        _state.update {
                            it.copy(
                                keyboardDialog = SecureKeyboardDialogState(),
                                toastMessage = msg,
                            )
                        }
                        refreshAll()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _state.update {
                            it.copy(
                                keyboardDialog = it.keyboardDialog.copy(
                                    submitting = false,
                                    inputMapped = "",
                                    error = e.message ?: "密码错误或解挂失败",
                                ),
                            )
                        }
                        reloadSecureKeyboard()
                    }
                }

                KeyboardPurpose.CASHIER_PAY -> {
                    val sheet = _state.value.rechargeSheet
                    val order = sheet.orderInfo ?: return@launch
                    val method = sheet.selectedPayMethod ?: return@launch
                    _state.update { it.copy(keyboardDialog = SecureKeyboardDialogState()) }
                    rechargeDelegate.executeCashierPay(order.orderId, method, encodedPassword)
                }
            }
        }
    }

    fun modifyPayLimit(
        accType: String,
        dayCostLimitYuan: Double,
        singleLimitYuan: Double,
        nonPwdLimitYuan: Double,
        onSuccess: () -> Unit,
    ) {
        val account = _state.value.card?.account ?: return
        viewModelScope.launch {
            _state.update { it.copy(actionLoading = true) }
            try {
                val msg = repository.modifyPayLimit(
                    account = account,
                    accType = accType,
                    dayCostLimitYuan = dayCostLimitYuan,
                    singleLimitYuan = singleLimitYuan,
                    nonPwdLimitYuan = nonPwdLimitYuan,
                )
                _state.update { it.copy(actionLoading = false, toastMessage = msg) }
                onSuccess()
                refreshAll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(actionLoading = false, toastMessage = e.message ?: "限额修改失败") }
            }
        }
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
