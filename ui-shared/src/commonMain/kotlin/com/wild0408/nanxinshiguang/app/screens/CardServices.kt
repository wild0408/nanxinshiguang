package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.feature.campuscard.ui.*
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverCount
import com.wild0408.nanxinshiguang.feature.campuscard.ui.SharedCampusCardRechargeController
import com.wild0408.nanxinshiguang.core.ui.qr.renderQrPngBytes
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
            state = state.copy(
                isLoadingLocations = false,
                isLoading = false,
                errorMessage = result.exceptionOrNull()?.let { friendlyErrorMessage(it, "电费服务请求失败") },
            )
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

    fun stateWithCachedData(next: CampusCardUiState): CampusCardUiState {
        val billKey = buildCardBillQueryKey(
            filterByMonth = next.filterByMonth,
            yearMonth = next.selectedYearMonth,
            typeId = next.selectedTypeId,
            keyword = keyword.takeIf { it.isNotBlank() },
        )
        val billCache = services.cachedBillsFor(billKey)
        val statsKey = buildCardStatsQueryKey(next.statsYearly, next.statsYear, next.statsMonth)
        val statsCache = services.cachedCardStatsFor(statsKey)
        return next.copy(
            initialized = true,
            card = next.card ?: services.card,
            cachedSummary = next.cachedSummary ?: services.summary,
            turnoverTypes = next.turnoverTypes.ifEmpty { services.turnoverTypes },
            bills = billCache?.bills.orEmpty(),
            billsTotal = billCache?.total ?: 0,
            billsPage = billCache?.page ?: 1,
            billsNextPage = billCache?.nextPage ?: 0,
            billSummary = billCache?.summary ?: CampusCardTurnoverCount(0L, 0L),
            billLastSyncedAt = billCache?.updatedAt,
            statsSummary = statsCache?.periodOverview ?: CampusCardTurnoverCount(0L, 0L),
            trendPoints = statsCache?.trend.orEmpty(),
            expenseCategories = statsCache?.categories.orEmpty(),
        )
    }

    fun refresh(overview: Boolean = false, more: Boolean = false, force: Boolean = false) {
        if (!services.bound) return bind()
        val current = state
        val stats = current.activeTab == CampusCardTab.STATS
        val search = keyword.takeIf { it.isNotBlank() }
        val billQueryKey = buildCardBillQueryKey(
            filterByMonth = current.filterByMonth,
            yearMonth = current.selectedYearMonth,
            typeId = current.selectedTypeId,
            keyword = search,
        )
        val statsQueryKey = buildCardStatsQueryKey(current.statsYearly, current.statsYear, current.statsMonth)
        job?.cancel()
        val hasCachedBills = !stats && !more && current.bills.isNotEmpty()
        state = current.copy(
            error = null,
            loadingOverview = overview,
            statsLoading = stats,
            loadingBills = !stats && !more && !hasCachedBills,
            billSyncing = !stats && !more && hasCachedBills,
            loadingMoreBills = more,
        )
        job = scope.launch {
            val response = request {
                if (overview || services.card == null) {
                    services.loadCard(force = force)
                    state = state.copy(card = services.card, cachedSummary = services.summary, loadingOverview = false)
                }
                if (services.turnoverTypes.isEmpty() || overview) {
                    services.loadTurnoverTypes(force = force)
                        .onSuccess { state = state.copy(turnoverTypes = it) }
                }
                if (stats) {
                    val cachedStats = services.cachedCardStatsFor(statsQueryKey)
                    val statsFresh = cachedStats != null &&
                        currentTimeMillis() - cachedStats.updatedAt < FEATURE_CACHE_FRESH_MS
                    if (!force && statsFresh) {
                        state = state.copy(
                            statsSummary = cachedStats!!.periodOverview,
                            trendPoints = cachedStats.trend,
                            expenseCategories = cachedStats.categories,
                        )
                        return@request
                    }
                    services.withCard { token ->
                        val y = current.statsYear
                        val yearly = current.statsYearly
                        val date = if (yearly) "$y" else "$y-" + current.statsMonth.toString().padStart(2, '0')
                        val (from, to) = if (yearly) "$y-01-01" to "$y-12-31" else campusCardMonthDateBounds(date)
                        val total = api.getTurnoverCount(token, from, to)
                        val trend = api.getTurnoverTrend(token, date, yearly)
                        val categories = api.getTurnoverCategoryStats(token, from, to)
                        val now = currentTimeMillis()
                        state = state.copy(statsSummary = total, trendPoints = trend, expenseCategories = categories)
                        services.saveCachedCardStats(
                            CachedCardStatsEntry(
                                queryKey = statsQueryKey,
                                periodOverview = total,
                                trend = trend,
                                categories = categories,
                                updatedAt = now,
                            ),
                        )
                    }
                } else {
                    val cachedBills = services.cachedBillsFor(billQueryKey)
                    if (!more) {
                        if (cachedBills != null) {
                            state = state.copy(
                                bills = cachedBills.bills,
                                billsTotal = cachedBills.total,
                                billsPage = cachedBills.page,
                                billsNextPage = cachedBills.nextPage,
                                billSummary = cachedBills.summary,
                                billLastSyncedAt = cachedBills.updatedAt,
                            )
                        }
                        val cacheFresh = cachedBills != null &&
                            currentTimeMillis() - cachedBills.updatedAt < CARD_BILL_CACHE_FRESH_MS
                        if (!force && cacheFresh) return@request
                    }
                    services.withCard { token ->
                        val (from, to) = if (current.filterByMonth && search == null)
                            campusCardMonthDateBounds(current.selectedYearMonth) else null to null
                        val page = if (more) current.billsPage + 1 else 1
                        val result = api.getBillList(token, current = page, account = services.card?.account,
                            timeFrom = from, timeTo = to, turnoverType = current.selectedTypeId, searchKeyword = search)
                        val baseBills = if (more) {
                            if (current.bills.isNotEmpty()) current.bills else cachedBills?.bills.orEmpty()
                        } else emptyList()
                        val records = (baseBills + result.records).distinctBy { it.orderId }
                        val now = currentTimeMillis()
                        val nextPage = if (records.size < result.total && result.records.isNotEmpty()) page + 1 else 0
                        val summaryCount = if (!more) {
                            runCatching {
                                api.getTurnoverCount(token, from, to, current.selectedTypeId)
                            }.getOrElse { state.billSummary }
                        } else {
                            state.billSummary
                        }
                        state = state.copy(
                            bills = records,
                            billsPage = page,
                            billsTotal = result.total,
                            billsNextPage = nextPage,
                            billLastSyncedAt = now,
                            billSummary = summaryCount,
                        )
                        services.saveCachedBills(
                            CachedCardBillEntry(
                                queryKey = billQueryKey,
                                bills = records,
                                total = result.total,
                                page = page,
                                nextPage = nextPage,
                                summary = summaryCount,
                                updatedAt = now,
                            ),
                        )
                    }
                }
            }
            state = state.copy(
                loadingOverview = false,
                loadingBills = false,
                billSyncing = false,
                statsLoading = false,
                loadingMoreBills = false,
                error = if (state.bills.isEmpty() && state.card == null && state.cachedSummary == null) {
                    response.exceptionOrNull()?.let { friendlyErrorMessage(it, "一卡通查询失败") }
                } else null,
            )
            if (response.isFailure) ToastManager.show("一卡通查询失败，请检查校园网或重新验证门户")
        }
    }
    fun change(next: CampusCardUiState) {
        state = stateWithCachedData(
            next.copy(
                bills = emptyList(),
                billsNextPage = 0,
                trendPoints = emptyList(),
                expenseCategories = emptyList(),
            ),
        )
        refresh()
    }
    fun openCardSite() { host.openUrl("https://icard.nuist.edu.cn/campus-card-pc/") }
    val controller = remember(services, scope) {
        SharedCampusCardRechargeController(
            scope = scope,
            services = services,
            getState = { state },
            setState = { state = it },
            onRefreshAll = { refresh(overview = true, force = true) },
        )
    }
    DisposableEffect(controller) {
        onDispose { controller.onCleared() }
    }
    LaunchedEffect(services) {
        services.hydrateCache()
        state = stateWithCachedData(state.copy(
            initialized = true,
            notLoggedIn = !services.bound,
            card = services.card,
            cachedSummary = services.summary,
            turnoverTypes = services.turnoverTypes,
        ))
        if (services.bound) refresh(overview = true, force = false)
        controller.preloadRechargeFeeConfigs()
    }
    CampusCardContent(state, CampusCardActions(
        onConsumeToast = { state = state.copy(toastMessage = null) },
        onRefreshAll = { forceNetwork -> refresh(overview = true, force = forceNetwork) },
        onSwitchTab = { change(state.copy(activeTab = it)) },
        onUpdateSearchQuery = { state = state.copy(searchQuery = it) },
        onSubmitSearch = { keyword = state.searchQuery.trim()
            change(state) },
        onClearSearch = { keyword = ""
            change(state.copy(searchQuery = "")) },
        onLoadMoreBills = { if (job?.isActive != true && state.billsNextPage > 0) refresh(more = true, force = true) },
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
        onOpenRechargeSheet = controller::openRechargeSheet,
        onOpenElectricityRechargeSheet = controller::openElectricityRechargeSheet,
        onOpenUnlostKeyboard = controller::openUnlostKeyboard,
        onLostCard = controller::lostCard,
        onDismissRechargeSheet = controller::dismissRechargeSheet,
        onStepBackRechargeSheet = controller::stepBackRechargeSheet,
        onUpdateRechargeTarget = controller::updateRechargeTarget,
        onUpdateRechargeAmount = controller::updateRechargeAmount,
        onStartEditingElecRoom = controller::startEditingElecRoom,
        onCancelEditingElecRoom = controller::cancelEditingElecRoom,
        onSelectElecCampus = controller::selectElecCampus,
        onSelectElecBuilding = controller::selectElecBuilding,
        onSelectElecRoom = controller::selectElecRoom,
        onProceedToPayMethod = controller::proceedToPayMethod,
        onSelectPayMethod = controller::selectPayMethod,
        onConfirmCashierPay = controller::confirmCashierPay,
        onCheckQrPaymentNow = controller::checkQrPaymentNow,
        onDismissSecureKeyboard = controller::dismissSecureKeyboard,
        onSecureKeyClick = controller::onSecureKeyClick,
        onSecureKeyBackspace = controller::onSecureKeyBackspace,
        onReloadSecureKeyboard = controller::reloadSecureKeyboard,
        onModifyPayLimit = { accType, dayLimit, singleLimit, nonPwdLimit, onSuccess ->
            controller.modifyPayLimit(accType, dayLimit, singleLimit, nonPwdLimit, onSuccess)
        },
        onSaveQrCode = { qrUrl, fileName ->
            val png = renderQrPngBytes(qrUrl, 560)
            if (png == null) {
                ToastManager.show("二维码生成失败")
            } else {
                val safeName = if (fileName.endsWith(".png")) fileName else "$fileName.png"
                val started = host.saveFileBytes(safeName, png) { saved ->
                    if (saved) ToastManager.show("二维码已保存，可打开扫一扫付款")
                    else ToastManager.show("保存二维码已取消或失败")
                }
                if (!started) ToastManager.show("当前平台暂不支持保存二维码")
            }
        },
    ), bind, back)
}
