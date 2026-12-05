package com.wild0408.nanxinshiguang.ui.viewmodel.service

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardAccount
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardApi
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardBillItem
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardCategoryStat
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardTrendPoint
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardTurnoverCount
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardTurnoverType
import com.wild0408.nanxinshiguang.data.api.icard.CashierOrderInfo
import com.wild0408.nanxinshiguang.data.api.icard.CashierPayMethod
import com.wild0408.nanxinshiguang.data.api.icard.CashierPayResult
import com.wild0408.nanxinshiguang.data.api.icard.ElecLocationOption
import com.wild0408.nanxinshiguang.data.api.icard.RechargeFeeConfig
import com.wild0408.nanxinshiguang.data.api.icard.RechargeTargetOption
import com.wild0408.nanxinshiguang.data.api.icard.SecureNumberKeyboard
import com.wild0408.nanxinshiguang.data.repository.CampusCardRepository
import com.wild0408.nanxinshiguang.data.repository.ElectricityConfig
import com.wild0408.nanxinshiguang.data.repository.ElectricityRepository
import com.wild0408.nanxinshiguang.tool.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel
import java.util.Calendar
import java.util.Locale

enum class CampusCardTab { BILLS, STATS }

enum class RechargeMode {
    ELEC_ACCOUNT,
    ELECTRICITY,
}

enum class RechargeStep {
    AMOUNT,
    PAY_METHOD,
    QR_CODE,
    RESULT,
}

data class RechargeSheetState(
    val visible: Boolean = false,
    val mode: RechargeMode = RechargeMode.ELEC_ACCOUNT,
    val step: RechargeStep = RechargeStep.AMOUNT,
    val feeConfig: RechargeFeeConfig? = null,
    val targets: List<RechargeTargetOption> = emptyList(),
    val selectedTargetId: String = "",
    // 电费充值宿舍选择（默认读取电费页绑定宿舍，支持在弹窗内自行更改且不覆盖电费页绑定）
    val elecCampus: ElecLocationOption? = null,
    val elecBuilding: ElecLocationOption? = null,
    val elecRoom: ElecLocationOption? = null,
    val elecCampuses: List<ElecLocationOption> = emptyList(),
    val elecBuildings: List<ElecLocationOption> = emptyList(),
    val elecRooms: List<ElecLocationOption> = emptyList(),
    val elecLocationLoading: Boolean = false,
    val elecEditingRoom: Boolean = false,
    val elecRoomBalanceHint: String? = null,
    val amountInput: String = "50",
    val loading: Boolean = false,
    val orderInfo: CashierOrderInfo? = null,
    val selectedPayMethod: CashierPayMethod? = null,
    val qrCodeUrl: String? = null,
    val qrPayMethodName: String = "",
    val qrPolling: Boolean = false,
    val resultSuccess: Boolean = false,
    val resultTitle: String = "",
    val resultMessage: String = "",
    val resultAmountYuan: Double? = null,
    val error: String? = null,
)

data class SecureKeyboardDialogState(
    val visible: Boolean = false,
    val title: String = "",
    val subtitle: String = "",
    val loading: Boolean = false,
    val submitting: Boolean = false,
    val keyboard: SecureNumberKeyboard? = null,
    val inputMapped: String = "",
    val error: String? = null,
)

data class CampusCardUiState(
    val initialized: Boolean = false,
    val notLoggedIn: Boolean = false,
    val loadingOverview: Boolean = false,
    val cachedSummary: CampusCardSummaryCache? = null,
    val card: CampusCardAccount? = null,
    val error: String? = null,
    val toastMessage: String? = null,

    val activeTab: CampusCardTab = CampusCardTab.BILLS,

    // 账单流水
    val turnoverTypes: List<CampusCardTurnoverType> = emptyList(),
    val selectedTypeId: String? = null,
    val searchQuery: String = "",
    val selectedYearMonth: String = currentYearMonthString(),
    val filterByMonth: Boolean = true,
    val bills: List<CampusCardBillItem> = emptyList(),
    val billsTotal: Int = 0,
    val billsPage: Int = 1,
    val billsNextPage: Int = 2,
    val loadingBills: Boolean = false,
    val loadingMoreBills: Boolean = false,
    val billSyncing: Boolean = false,
    val billLastSyncedAt: Long? = null,
    val billSummary: CampusCardTurnoverCount = CampusCardTurnoverCount(0L, 0L),

    // 消费统计
    val statsYearly: Boolean = false,
    val statsYear: Int = currentYearInt(),
    val statsMonth: Int = currentMonthInt(),
    val statsLoading: Boolean = false,
    val statsSummary: CampusCardTurnoverCount = CampusCardTurnoverCount(0L, 0L),
    val trendPoints: List<CampusCardTrendPoint> = emptyList(),
    val expenseCategories: List<CampusCardCategoryStat> = emptyList(),

    // 挂失/解挂 & 限额操作状态
    val actionLoading: Boolean = false,
    val keyboardDialog: SecureKeyboardDialogState = SecureKeyboardDialogState(),
    val rechargeSheet: RechargeSheetState = RechargeSheetState(),
) {
    val canShiftBillMonthForward: Boolean
        get() {
            val (y, m) = parseYearMonth(selectedYearMonth)
            val curY = currentYearInt()
            val curM = currentMonthInt()
            return y < curY || (y == curY && m < curM)
        }

    val canShiftStatsPeriodForward: Boolean
        get() {
            val curY = currentYearInt()
            val curM = currentMonthInt()
            return if (statsYearly) {
                statsYear < curY
            } else {
                statsYear < curY || (statsYear == curY && statsMonth < curM)
            }
        }
}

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
    private var billsJob: Job? = null
    private var statsJob: Job? = null
    private var elecLocationJob: Job? = null
    private var elecBalanceJob: Job? = null
    private var keyboardJob: Job? = null
    private var qrPollJob: Job? = null
    private var feeConfigPreloadJob: Job? = null
    private var cachedElecAccountFeeConfig: RechargeFeeConfig? = null
    private var cachedElectricityFeeConfig: RechargeFeeConfig? = null
    private var cachedBoundElectricity: ElectricityConfig? = null
    private var electricityConfigLoaded: Boolean = false
    private var keyboardPurpose: KeyboardPurpose = KeyboardPurpose.UNLOST_CARD

    init {
        viewModelScope.launch {
            repository.summaryCacheFlow.collect { cached ->
                val studentId = repository.currentPortalStudentId()
                _state.update { state ->
                    state.copy(cachedSummary = cached?.takeIf { studentId != null && it.studentId == studentId })
                }
            }
        }
        viewModelScope.launch {
            electricityRepository.configFlow.collect { cfg ->
                cachedBoundElectricity = cfg
                electricityConfigLoaded = true
            }
        }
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

    fun refreshAll(forceNetwork: Boolean = false) {
        refreshJob?.cancel()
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
                preloadRechargeFeeConfigs()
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
        val (y, m) = parseYearMonth(_state.value.selectedYearMonth)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        val nextY = cal.get(Calendar.YEAR)
        val nextM = cal.get(Calendar.MONTH) + 1
        val curY = currentYearInt()
        val curM = currentMonthInt()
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
            monthDateBounds(current.selectedYearMonth)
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
                val currentMonthStart = monthDateBounds(currentYearMonthString()).first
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
            monthDateBounds(state.selectedYearMonth)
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
        val curY = currentYearInt()
        val curM = currentMonthInt()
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
            monthDateBounds(dateStr)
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
                    executeCashierPay(order.orderId, method, encodedPassword)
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

    // ==================== 原生充值（电子账户充值 + 宿舍电费充值） ====================

    private fun preloadRechargeFeeConfigs() {
        if (cachedElecAccountFeeConfig != null && cachedElectricityFeeConfig != null) return
        feeConfigPreloadJob?.cancel()
        feeConfigPreloadJob = viewModelScope.launch {
            delay(400L)
            if (cachedElecAccountFeeConfig == null) {
                cachedElecAccountFeeConfig = runCatching {
                    repository.getRechargeFeeConfig(CampusCardApi.RECHARGE_FEE_ITEM_ID)
                }.getOrNull()
            }
            if (cachedElectricityFeeConfig == null) {
                cachedElectricityFeeConfig = runCatching {
                    repository.getRechargeFeeConfig(CampusCardApi.ELECTRICITY_FEE_ITEM_ID)
                }.getOrNull()
            }
        }
    }

    private fun defaultQuickAmountText(cfg: RechargeFeeConfig?): String {
        val quick = cfg?.quickAmounts?.firstOrNull() ?: 50.0
        return if (quick % 1.0 == 0.0) quick.toLong().toString() else String.format(Locale.US, "%.2f", quick)
    }

    fun openRechargeSheet() {
        val card = _state.value.card ?: return
        // 仅保留电子账户作为充值目标（移除校园卡主账户）
        val targets = card.subAccounts.map { sub ->
            RechargeTargetOption(
                id = sub.type,
                title = sub.name,
                balanceYuan = sub.balanceYuan,
                isLost = card.isLost,
            )
        }
        val defaultTarget = targets.firstOrNull { !it.isLost }?.id ?: targets.firstOrNull()?.id.orEmpty()
        val cachedCfg = cachedElecAccountFeeConfig
        _state.update {
            it.copy(
                rechargeSheet = RechargeSheetState(
                    visible = true,
                    mode = RechargeMode.ELEC_ACCOUNT,
                    step = RechargeStep.AMOUNT,
                    feeConfig = cachedCfg,
                    targets = targets,
                    selectedTargetId = defaultTarget,
                    amountInput = defaultQuickAmountText(cachedCfg),
                    loading = cachedCfg == null,
                ),
            )
        }
        if (cachedCfg == null) {
            viewModelScope.launch {
                val cfg = runCatching { repository.getRechargeFeeConfig(CampusCardApi.RECHARGE_FEE_ITEM_ID) }.getOrNull()
                if (cfg != null) cachedElecAccountFeeConfig = cfg
                _state.update { state ->
                    if (!state.rechargeSheet.visible || state.rechargeSheet.mode != RechargeMode.ELEC_ACCOUNT) {
                        return@update state
                    }
                    state.copy(
                        rechargeSheet = state.rechargeSheet.copy(
                            loading = false,
                            feeConfig = cfg,
                            amountInput = if (cfg != null) defaultQuickAmountText(cfg) else state.rechargeSheet.amountInput,
                        ),
                    )
                }
            }
        }
    }

    fun openElectricityRechargeSheet() {
        val cachedCfg = cachedElectricityFeeConfig
        val preBound = cachedBoundElectricity
        val initCampus = preBound?.let { ElecLocationOption(it.campus.name, it.campus.value) }
        val initBuilding = preBound?.let { ElecLocationOption(it.building.name, it.building.value) }
        val initRoom = preBound?.let { ElecLocationOption(it.room.name, it.room.value) }
        val initBalanceHint = preBound?.cachedBalance?.let {
            "当前约余 ${String.format(Locale.US, "%.2f", it)} 度"
        }

        _state.update {
            it.copy(
                rechargeSheet = RechargeSheetState(
                    visible = true,
                    mode = RechargeMode.ELECTRICITY,
                    step = RechargeStep.AMOUNT,
                    feeConfig = cachedCfg,
                    elecCampus = initCampus,
                    elecBuilding = initBuilding,
                    elecRoom = initRoom,
                    elecEditingRoom = electricityConfigLoaded && initRoom == null,
                    elecRoomBalanceHint = initBalanceHint,
                    amountInput = defaultQuickAmountText(cachedCfg),
                    loading = cachedCfg == null,
                ),
            )
        }
        val needsLoadBound = !electricityConfigLoaded
        viewModelScope.launch {
            // 只读读取电费页已绑定宿舍作为默认值，绝不修改电费页配置
            val (boundElec, cfg) = coroutineScope {
                val boundElecDeferred = if (!needsLoadBound) {
                    null
                } else {
                    async { runCatching { electricityRepository.configFlow.first() }.getOrNull() }
                }
                val cfgDeferred = if (cachedCfg == null) {
                    async {
                        runCatching {
                            repository.getRechargeFeeConfig(CampusCardApi.ELECTRICITY_FEE_ITEM_ID)
                        }.getOrNull()
                    }
                } else {
                    null
                }
                val resolvedBound = boundElecDeferred?.await()?.also {
                    cachedBoundElectricity = it
                    electricityConfigLoaded = true
                } ?: preBound
                val resolvedCfg = cfgDeferred?.await()?.also { cachedElectricityFeeConfig = it } ?: cachedCfg
                resolvedBound to resolvedCfg
            }

            val defaultCampus = boundElec?.let { ElecLocationOption(it.campus.name, it.campus.value) }
            val defaultBuilding = boundElec?.let { ElecLocationOption(it.building.name, it.building.value) }
            val defaultRoom = boundElec?.let { ElecLocationOption(it.room.name, it.room.value) }
            val balanceHint = boundElec?.cachedBalance?.let {
                "当前约余 ${String.format(Locale.US, "%.2f", it)} 度"
            }

            if (needsLoadBound || cachedCfg == null) {
                _state.update { state ->
                    if (!state.rechargeSheet.visible || state.rechargeSheet.mode != RechargeMode.ELECTRICITY) {
                        return@update state
                    }
                    state.copy(
                        rechargeSheet = state.rechargeSheet.copy(
                            loading = false,
                            feeConfig = cfg,
                            elecCampus = state.rechargeSheet.elecCampus ?: defaultCampus,
                            elecBuilding = state.rechargeSheet.elecBuilding ?: defaultBuilding,
                            elecRoom = state.rechargeSheet.elecRoom ?: defaultRoom,
                            elecEditingRoom = (state.rechargeSheet.elecRoom ?: defaultRoom) == null,
                            elecRoomBalanceHint = state.rechargeSheet.elecRoomBalanceHint ?: balanceHint,
                            amountInput = if (cachedCfg == null && cfg != null) {
                                defaultQuickAmountText(cfg)
                            } else {
                                state.rechargeSheet.amountInput
                            },
                        ),
                    )
                }
            }
            if (defaultRoom == null) {
                loadElecCampuses()
            } else {
                refreshElecRoomBalanceHint(defaultCampus!!, defaultBuilding!!, defaultRoom)
            }
        }
    }

    fun startEditingElecRoom() {
        _state.update {
            it.copy(rechargeSheet = it.rechargeSheet.copy(elecEditingRoom = true, error = null))
        }
        if (_state.value.rechargeSheet.elecCampuses.isEmpty()) {
            loadElecCampuses()
        }
    }

    fun cancelEditingElecRoom() {
        if (_state.value.rechargeSheet.elecRoom != null) {
            _state.update {
                it.copy(rechargeSheet = it.rechargeSheet.copy(elecEditingRoom = false, error = null))
            }
        }
    }

    private fun loadElecCampuses() {
        elecLocationJob?.cancel()
        elecLocationJob = viewModelScope.launch {
            _state.update {
                it.copy(rechargeSheet = it.rechargeSheet.copy(elecLocationLoading = true, error = null))
            }
            try {
                val list = repository.getElectricityLocations(level = 0)
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            elecCampuses = list,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            error = e.message ?: "加载校区列表失败",
                        ),
                    )
                }
            }
        }
    }

    fun selectElecCampus(campus: ElecLocationOption) {
        _state.update {
            it.copy(
                rechargeSheet = it.rechargeSheet.copy(
                    elecCampus = campus,
                    elecBuilding = null,
                    elecRoom = null,
                    elecBuildings = emptyList(),
                    elecRooms = emptyList(),
                    elecRoomBalanceHint = null,
                    elecLocationLoading = true,
                    error = null,
                ),
            )
        }
        elecLocationJob?.cancel()
        elecLocationJob = viewModelScope.launch {
            try {
                val buildings = repository.getElectricityLocations(level = 1, campusId = campus.value)
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            elecBuildings = buildings,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            error = e.message ?: "加载楼栋列表失败",
                        ),
                    )
                }
            }
        }
    }

    fun selectElecBuilding(building: ElecLocationOption) {
        val campus = _state.value.rechargeSheet.elecCampus ?: return
        _state.update {
            it.copy(
                rechargeSheet = it.rechargeSheet.copy(
                    elecBuilding = building,
                    elecRoom = null,
                    elecRooms = emptyList(),
                    elecRoomBalanceHint = null,
                    elecLocationLoading = true,
                    error = null,
                ),
            )
        }
        elecLocationJob?.cancel()
        elecLocationJob = viewModelScope.launch {
            try {
                val rooms = repository.getElectricityLocations(
                    level = 2,
                    campusId = campus.value,
                    buildingId = building.value,
                )
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            elecRooms = rooms,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            error = e.message ?: "加载房间列表失败",
                        ),
                    )
                }
            }
        }
    }

    fun selectElecRoom(room: ElecLocationOption) {
        val sheet = _state.value.rechargeSheet
        val campus = sheet.elecCampus ?: return
        val building = sheet.elecBuilding ?: return
        _state.update {
            it.copy(
                rechargeSheet = it.rechargeSheet.copy(
                    elecRoom = room,
                    elecEditingRoom = false,
                    elecRoomBalanceHint = "正在查询剩余电量...",
                    error = null,
                ),
            )
        }
        refreshElecRoomBalanceHint(campus, building, room)
    }

    private fun refreshElecRoomBalanceHint(
        campus: ElecLocationOption,
        building: ElecLocationOption,
        room: ElecLocationOption,
    ) {
        elecBalanceJob?.cancel()
        elecBalanceJob = viewModelScope.launch {
            val customInfo = "${campus.name} ${building.name} ${room.name}"
            val hint = runCatching {
                repository.getElectricityRoomThirdData(
                    campusId = campus.value,
                    buildingId = building.value,
                    roomId = room.value,
                    customInfo = customInfo,
                ).balanceText?.let { "当前剩余电量 $it 度" }
            }.getOrNull()
            if (hint != null) {
                _state.update { state ->
                    if (state.rechargeSheet.elecRoom?.value == room.value) {
                        state.copy(rechargeSheet = state.rechargeSheet.copy(elecRoomBalanceHint = hint))
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun updateRechargeTarget(targetId: String) {
        _state.update {
            it.copy(rechargeSheet = it.rechargeSheet.copy(selectedTargetId = targetId, error = null))
        }
    }

    fun updateRechargeAmount(raw: String) {
        val onlyInt = _state.value.rechargeSheet.feeConfig?.onlyInt == true
        val filtered = if (onlyInt) {
            raw.filter { it.isDigit() }
        } else {
            val base = raw.filter { it.isDigit() || it == '.' }
            if (base.count { it == '.' } > 1) return
            val normalized = if (base.startsWith(".")) "0$base" else base
            val dotIdx = normalized.indexOf('.')
            if (dotIdx >= 0 && normalized.length - dotIdx - 1 > 2) return
            normalized
        }
        _state.update {
            it.copy(rechargeSheet = it.rechargeSheet.copy(amountInput = filtered, error = null))
        }
    }

    fun proceedToPayMethod() {
        val sheet = _state.value.rechargeSheet
        if (sheet.loading) return
        val amount = sheet.amountInput.toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            _state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "请输入正确的充值金额")) }
            return
        }
        val cfg = sheet.feeConfig
        if (cfg?.onlyInt == true && amount % 1.0 != 0.0) {
            _state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "当前仅支持整数金额充值")) }
            return
        }
        if (cfg?.minAmount != null && amount < cfg.minAmount) {
            _state.update {
                it.copy(rechargeSheet = it.rechargeSheet.copy(error = "单次充值不能低于 ${cfg.minAmount} 元"))
            }
            return
        }
        if (cfg?.maxAmount != null && amount > cfg.maxAmount) {
            _state.update {
                it.copy(rechargeSheet = it.rechargeSheet.copy(error = "单次充值不能超过 ${cfg.maxAmount} 元"))
            }
            return
        }

        if (sheet.mode == RechargeMode.ELEC_ACCOUNT) {
            if (sheet.selectedTargetId.isBlank()) {
                _state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "未检测到可充值的电子账户")) }
                return
            }
        } else {
            if (sheet.elecCampus == null || sheet.elecBuilding == null || sheet.elecRoom == null) {
                _state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "请先选择要充值的宿舍房间")) }
                return
            }
        }

        viewModelScope.launch {
            _state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(loading = true, error = null)) }
            try {
                val orderInfo = if (sheet.mode == RechargeMode.ELEC_ACCOUNT) {
                    repository.createOrderAndFetchCashier(
                        targetAccountId = sheet.selectedTargetId,
                        amountYuan = amount,
                    )
                } else {
                    val c = sheet.elecCampus!!
                    val b = sheet.elecBuilding!!
                    val r = sheet.elecRoom!!
                    repository.createElectricityOrderAndFetchCashier(
                        campusId = c.value,
                        buildingId = b.value,
                        roomId = r.value,
                        customInfo = "${c.name} ${b.name} ${r.name}",
                        amountYuan = amount,
                        viewFlag = cfg?.viewFlag ?: "choose",
                    )
                }
                val preferredMethod = orderInfo.payMethods.firstOrNull { it.isBankCard }
                    ?: orderInfo.payMethods.firstOrNull()
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            loading = false,
                            step = RechargeStep.PAY_METHOD,
                            orderInfo = orderInfo,
                            selectedPayMethod = preferredMethod,
                            error = null,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            loading = false,
                            error = e.message ?: "生成充值订单失败",
                        ),
                    )
                }
            }
        }
    }

    fun selectPayMethod(method: CashierPayMethod) {
        _state.update {
            it.copy(rechargeSheet = it.rechargeSheet.copy(selectedPayMethod = method, error = null))
        }
    }

    fun confirmCashierPay() {
        val sheet = _state.value.rechargeSheet
        if (sheet.loading) return
        val order = sheet.orderInfo ?: return
        val method = sheet.selectedPayMethod ?: return
        if (!method.noPassword && method.isCardOrAccount) {
            keyboardPurpose = KeyboardPurpose.CASHIER_PAY
            openSecureKeyboard(
                title = "输入支付密码",
                subtitle = "${method.name} · ¥${String.format(Locale.US, "%.2f", order.tranAmtYuan)}",
            )
            return
        }
        executeCashierPay(order.orderId, method, encodedPassword = null)
    }

    private fun executeCashierPay(
        orderId: String,
        method: CashierPayMethod,
        encodedPassword: String?,
    ) {
        val card = _state.value.card
        val fallbackAcc = card?.account
        val fallbackCcc = card?.subAccounts?.firstOrNull()?.type
        viewModelScope.launch {
            _state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(loading = true, error = null)) }
            try {
                when (
                    val result = repository.submitPay(
                        orderId = orderId,
                        method = method,
                        encodedPassword = encodedPassword,
                        fallbackAccountNo = fallbackAcc,
                        fallbackCccType = fallbackCcc,
                    )
                ) {
                    is CashierPayResult.DirectSuccess -> {
                        // 银行卡/电子账户直充完成后轮询一次最终订单状态确认入账
                        val status = runCatching {
                            delay(800L)
                            repository.queryOrderStatus(orderId, result.payId)
                        }.getOrNull()
                        val confirmedPaid = status?.isPaid == true
                        val isPending = status == null || status.status == 0
                        _state.update {
                            it.copy(
                                rechargeSheet = it.rechargeSheet.copy(
                                    loading = false,
                                    step = RechargeStep.RESULT,
                                    resultSuccess = confirmedPaid,
                                    resultTitle = when {
                                        confirmedPaid -> "支付成功"
                                        isPending -> "支付处理中"
                                        else -> "支付未确认"
                                    },
                                    resultMessage = when {
                                        confirmedPaid -> status.successDate.takeIf { d -> d.isNotBlank() }
                                            ?.let { d -> "${method.name}已到账 · $d" }
                                            ?: "${method.name}已成功到账，余额将自动更新"
                                        isPending -> "${method.name}已受理，入账可能存在短暂延迟，请稍后刷新余额或查看账单确认"
                                        else -> status.detail.takeIf { d -> d.isNotBlank() }
                                            ?: "订单状态异常（code=${status.status}），请查看账单确认"
                                    },
                                    resultAmountYuan = status?.actualAmtYuan ?: it.rechargeSheet.orderInfo?.tranAmtYuan,
                                ),
                            )
                        }
                        refreshAll()
                    }

                    is CashierPayResult.QrCodeRequired -> {
                        _state.update {
                            it.copy(
                                rechargeSheet = it.rechargeSheet.copy(
                                    loading = false,
                                    step = RechargeStep.QR_CODE,
                                    qrCodeUrl = result.qrCodeUrl,
                                    qrPayMethodName = result.payMethodName,
                                    qrPolling = true,
                                    error = null,
                                ),
                            )
                        }
                        startQrOrderPolling(result.orderId, result.payId)
                    }

                    is CashierPayResult.BankCardNotBound -> {
                        _state.update {
                            it.copy(
                                rechargeSheet = it.rechargeSheet.copy(
                                    loading = false,
                                    error = result.message,
                                ),
                            )
                        }
                    }

                    is CashierPayResult.ExternalUrl -> {
                        _state.update {
                            it.copy(
                                rechargeSheet = it.rechargeSheet.copy(
                                    loading = false,
                                    step = RechargeStep.QR_CODE,
                                    qrCodeUrl = result.url,
                                    qrPayMethodName = method.name,
                                    qrPolling = true,
                                    error = null,
                                ),
                            )
                        }
                        startQrOrderPolling(result.orderId, result.payId)
                    }

                    is CashierPayResult.NeedPassword -> {
                        _state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(loading = false)) }
                        keyboardPurpose = KeyboardPurpose.CASHIER_PAY
                        openSecureKeyboard(title = "输入支付密码", subtitle = result.message)
                    }

                    is CashierPayResult.Failure -> {
                        _state.update {
                            it.copy(
                                rechargeSheet = it.rechargeSheet.copy(
                                    loading = false,
                                    error = result.message,
                                ),
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            loading = false,
                            error = e.message ?: "发起支付失败",
                        ),
                    )
                }
            }
        }
    }

    private fun startQrOrderPolling(orderId: String, payId: String) {
        qrPollJob?.cancel()
        qrPollJob = viewModelScope.launch {
            var attempts = 0
            while (isActive && attempts < 72) { // 最长约 3 分钟
                delay(2_500L)
                attempts++
                val status = runCatching { repository.queryOrderStatus(orderId, payId) }.getOrNull()
                if (status != null && status.isPaid) {
                    _state.update {
                        it.copy(
                            rechargeSheet = it.rechargeSheet.copy(
                                qrPolling = false,
                                step = RechargeStep.RESULT,
                                resultSuccess = true,
                                resultTitle = "充值成功",
                                resultMessage = status.successDate.takeIf { d -> d.isNotBlank() }
                                    ?.let { d -> "支付已到账 · $d" }
                                    ?: "扫码支付已成功到账",
                                resultAmountYuan = status.actualAmtYuan,
                            ),
                        )
                    }
                    refreshAll()
                    return@launch
                }
            }
            _state.update {
                it.copy(rechargeSheet = it.rechargeSheet.copy(qrPolling = false))
            }
        }
    }

    fun checkQrPaymentNow() {
        val sheet = _state.value.rechargeSheet
        val orderId = sheet.orderInfo?.orderId ?: return
        val payId = sheet.selectedPayMethod?.payId
        viewModelScope.launch {
            _state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(loading = true, error = null)) }
            val status = runCatching { repository.queryOrderStatus(orderId, payId) }.getOrNull()
            if (status != null && status.isPaid) {
                qrPollJob?.cancel()
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            loading = false,
                            qrPolling = false,
                            step = RechargeStep.RESULT,
                            resultSuccess = true,
                            resultTitle = "充值成功",
                            resultMessage = "扫码支付已成功到账",
                            resultAmountYuan = status.actualAmtYuan,
                        ),
                    )
                }
                refreshAll()
            } else {
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            loading = false,
                            error = "暂未检测到到账，如已完成支付请稍候再试",
                        ),
                    )
                }
            }
        }
    }

    fun stepBackRechargeSheet() {
        val sheet = _state.value.rechargeSheet
        if (sheet.loading) return
        when (sheet.step) {
            RechargeStep.PAY_METHOD -> {
                val draftOrderId = sheet.orderInfo?.orderId
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            step = RechargeStep.AMOUNT,
                            orderInfo = null,
                            selectedPayMethod = null,
                            error = null,
                        ),
                    )
                }
                if (!draftOrderId.isNullOrBlank()) {
                    viewModelScope.launch { repository.cancelOrder(draftOrderId) }
                }
            }

            RechargeStep.QR_CODE -> {
                qrPollJob?.cancel()
                qrPollJob = null
                _state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            step = RechargeStep.PAY_METHOD,
                            qrCodeUrl = null,
                            qrPolling = false,
                            error = null,
                        ),
                    )
                }
            }

            else -> Unit
        }
    }

    fun dismissRechargeSheet() {
        qrPollJob?.cancel()
        qrPollJob = null
        val sheet = _state.value.rechargeSheet
        // 仅在尚未发起支付的收银台草稿态取消订单；进入扫码页后不再自动删单，避免误删刚支付成功的订单
        val draftOrderId = if (sheet.step == RechargeStep.PAY_METHOD) sheet.orderInfo?.orderId else null
        _state.update { it.copy(rechargeSheet = RechargeSheetState()) }
        if (!draftOrderId.isNullOrBlank()) {
            viewModelScope.launch { repository.cancelOrder(draftOrderId) }
        }
    }

    override fun onCleared() {
        qrPollJob?.cancel()
        super.onCleared()
    }
}

private fun currentYearInt(): Int = Calendar.getInstance().get(Calendar.YEAR)
private fun currentMonthInt(): Int = Calendar.getInstance().get(Calendar.MONTH) + 1
private fun currentYearMonthString(): String =
    String.format(Locale.US, "%04d-%02d", currentYearInt(), currentMonthInt())

private fun parseYearMonth(ym: String): Pair<Int, Int> {
    val parts = ym.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull() ?: currentYearInt()
    val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 12) ?: currentMonthInt()
    return y to m
}

private fun monthDateBounds(ym: String): Pair<String, String> {
    val (y, m) = parseYearMonth(ym)
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, y)
        set(Calendar.MONTH, m - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    return String.format(Locale.US, "%04d-%02d-01", y, m) to
        String.format(Locale.US, "%04d-%02d-%02d", y, m, maxDay)
}
