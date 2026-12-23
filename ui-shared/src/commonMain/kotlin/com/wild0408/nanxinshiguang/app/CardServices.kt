package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.feature.campuscard.ui.*
import com.wild0408.nanxinshiguang.feature.electricity.data.DormReading
import com.wild0408.nanxinshiguang.feature.electricity.ui.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun LiveDorm(services: CampusServices, bind: () -> Unit, back: () -> Unit) = key(services) {
    val scope = rememberCoroutineScope()
    val api = services.runtime.electricityApi
    var job by remember { mutableStateOf<Job?>(null) }
    fun initial(): ElectricityUiState {
        val d = services.dorm
        return ElectricityUiState(isInitializing = false, isConfigured = d != null, studentId = services.account.orEmpty(),
            selectedCampus = d?.campus, selectedBuilding = d?.building, selectedRoom = d?.room,
            history = d?.history.orEmpty(), balance = d?.history?.lastOrNull()?.second, lastUpdated = d?.history?.lastOrNull()?.first)
    }
    var state by remember { mutableStateOf(initial()) }
    fun runQuery(select: Boolean, block: suspend () -> Unit) {
        if (!services.bound) return bind()
        job?.cancel()
        state = state.copy(isLoadingLocations = select, isLoading = !select, errorMessage = null)
        job = scope.launch {
            val result = request { block() }
            state = state.copy(isLoadingLocations = false, isLoading = false, errorMessage = result.exceptionOrNull()?.message)
            if (result.isFailure) ToastManager.show("电费服务请求失败，请检查网络和门户登录状态")
        }
    }
    fun configure() = runQuery(true) {
        state = state.copy(editing = true)
        val list = services.withCard { api.locations(it, 0) }
        state = ElectricityUiState(isInitializing = false, editing = true, isLoggedIn = true,
            campuses = list.ifEmpty { error("未获得校区列表") })
    }
    fun query() {
        val c = state.selectedCampus ?: return
        val b = state.selectedBuilding ?: return
        val r = state.selectedRoom ?: return
        runQuery(false) {
            val saved = services.dorm?.takeIf { it.campus == c && it.building == b && it.room == r }
            services.queryDorm(saved ?: DormReading(c, b, r))
            state = initial()
        }
    }
    LaunchedEffect(services) {
        if (services.bound) {
            request { services.dormStore?.read() } .getOrNull()?.let { services.dorm = it }
            state = initial()
            if (state.isConfigured) query() else configure()
        }
    }
    ElectricityCenterContent(state = state, onBack = back, onEditConfiguration = ::configure,
        onLoginAndLoadCampuses = ::configure, onRefresh = ::query, onSaveAndQuery = ::query,
        onSelectCampus = { c ->
            state = state.copy(selectedCampus = c, selectedBuilding = null, selectedRoom = null,
                buildings = emptyList(), rooms = emptyList())
            runQuery(true) {
                val list = services.withCard { api.locations(it, 1, c.value) }
                state = state.copy(buildings = list.ifEmpty { error("未获得楼栋列表") })
            }
        },
        onSelectBuilding = { b ->
            val campus = state.selectedCampus
            state = state.copy(selectedBuilding = b, selectedRoom = null, rooms = emptyList())
            runQuery(true) {
                val list = services.withCard { api.locations(it, 2, campus?.value, b.value) }
                state = state.copy(rooms = list.ifEmpty { error("未获得房间列表") })
            }
        },
        onSelectRoom = { state = state.copy(selectedRoom = it) },
    )
}

@Composable
fun LiveCard(services: CampusServices, bind: () -> Unit, back: () -> Unit) = key(services) {
    val scope = rememberCoroutineScope()
    val host = LocalPlatformUiHost.current
    val api = services.runtime.campusCardApi
    var state by remember { mutableStateOf(CampusCardUiState(
        initialized = true, notLoggedIn = !services.bound, card = services.card, cachedSummary = services.summary)) }
    var job by remember { mutableStateOf<Job?>(null) }
    var keyword by remember { mutableStateOf("") }

    fun refresh(overview: Boolean = false, more: Boolean = false) {
        if (!services.bound) return bind()
        val current = state
        val stats = current.activeTab == CampusCardTab.STATS
        val search = keyword.takeIf { it.isNotBlank() }
        job?.cancel()
        state = current.copy(error = null, loadingOverview = overview, statsLoading = stats,
            loadingBills = !stats && !more, loadingMoreBills = more)
        job = scope.launch {
            val response = request {
                if (overview || services.card == null) {
                    services.loadCard()
                    state = state.copy(card = services.card, cachedSummary = services.summary, loadingOverview = false)
                    request { services.withCard { api.getTurnoverTypes(it) } }.onSuccess { state = state.copy(turnoverTypes = it) }
                }
                services.withCard { token ->
                    if (stats) {
                        val y = current.statsYear
                        val yearly = current.statsYearly
                        val date = if (yearly) "$y" else "$y-" + current.statsMonth.toString().padStart(2, '0')
                        val (from, to) = if (yearly) "$y-01-01" to "$y-12-31" else campusCardMonthDateBounds(date)
                        val total = api.getTurnoverCount(token, from, to)
                        val trend = api.getTurnoverTrend(token, date, yearly)
                        val categories = api.getTurnoverCategoryStats(token, from, to)
                        state = state.copy(statsSummary = total, trendPoints = trend, expenseCategories = categories)
                    } else {
                        val (from, to) = if (current.filterByMonth && search == null)
                            campusCardMonthDateBounds(current.selectedYearMonth) else null to null
                        val page = if (more) current.billsPage + 1 else 1
                        val result = api.getBillList(token, current = page, account = services.card?.account,
                            timeFrom = from, timeTo = to, turnoverType = current.selectedTypeId, searchKeyword = search)
                        val records = if (more) current.bills + result.records else result.records
                        state = state.copy(bills = records, billsPage = page, billsTotal = result.total,
                            billsNextPage = if (records.size < result.total && result.records.isNotEmpty()) page + 1 else 0,
                            billLastSyncedAt = currentTimeMillis())
                        if (!more) {
                            val total = api.getTurnoverCount(token, from, to, current.selectedTypeId)
                            state = state.copy(billSummary = total)
                        }
                    }
                }
            }
            state = state.copy(loadingOverview = false, loadingBills = false, statsLoading = false,
                loadingMoreBills = false, error = response.exceptionOrNull()?.message)
            if (response.isFailure) ToastManager.show("一卡通查询失败，请检查校园网或重新验证门户")
        }
    }
    fun change(next: CampusCardUiState) {
        state = next.copy(bills = emptyList(), billsNextPage = 0, trendPoints = emptyList(), expenseCategories = emptyList())
        refresh()
    }
    fun openCardSite() { host.openUrl("https://icard.nuist.edu.cn/campus-card-pc/") }
    LaunchedEffect(services) { if (services.bound) refresh(true) }
    CampusCardContent(state, CampusCardActions(
        onRefreshAll = { refresh(true) },
        onSwitchTab = { change(state.copy(activeTab = it)) },
        onUpdateSearchQuery = { state = state.copy(searchQuery = it) },
        onSubmitSearch = { keyword = state.searchQuery.trim()
            change(state) },
        onClearSearch = { keyword = ""
            change(state.copy(searchQuery = "")) },
        onLoadMoreBills = { if (job?.isActive != true && state.billsNextPage > 0) refresh(more = true) },
        onSelectTurnoverType = { change(state.copy(selectedTypeId = it)) },
        onToggleFilterByMonth = { change(state.copy(filterByMonth = it)) },
        onShiftBillMonth = { delta ->
            val (y, m) = campusCardParseYearMonth(state.selectedYearMonth)
            val n = y * 12 + m - 1 + delta
            change(state.copy(selectedYearMonth = (n / 12).toString() + "-" + (n % 12 + 1).toString().padStart(2, '0')))
        },
        onSetStatsYearly = { change(state.copy(statsYearly = it)) },
        onShiftStatsPeriod = { delta ->
            val n = state.statsYear * 12 + state.statsMonth - 1 + delta * (if (state.statsYearly) 12 else 1)
            change(state.copy(statsYear = n / 12, statsMonth = n % 12 + 1))
        },
        onOpenRechargeSheet = ::openCardSite, onOpenElectricityRechargeSheet = ::openCardSite,
    ), bind, back, onManageExternally = ::openCardSite)
}
