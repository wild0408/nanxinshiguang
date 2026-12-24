package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.classroom.ui.*
import com.wild0408.nanxinshiguang.feature.exam.ui.ExamScheduleContent
import com.wild0408.nanxinshiguang.feature.grade.data.*
import com.wild0408.nanxinshiguang.feature.grade.ui.*
import com.wild0408.nanxinshiguang.feature.library.ui.*
import kotlinx.coroutines.*

@Composable
fun LiveExams(services: CampusServices, bind: () -> Unit, back: () -> Unit) {
    val scope = rememberCoroutineScope()
    fun refresh(force: Boolean = false) {
        if (!services.bound) return bind()
        if (!services.exams.loading) scope.launch { services.loadExams(force = force) }
    }
    LaunchedEffect(services) {
        services.hydrateCache()
        if (services.bound) refresh(force = false)
    }
    ExamScheduleContent(
        state = services.exams,
        onRefresh = { refresh(force = true) },
        onOpenPortalAccount = bind,
        onBack = back,
    )
}

@Composable
fun LiveClassrooms(services: CampusServices, bind: () -> Unit, back: () -> Unit) = key(services) {
    var state by remember { mutableStateOf(FreeClassroomUiState(notLoggedIn = !services.bound)) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(retry) {
        if (!services.bound) return@LaunchedEffect
        state = state.copy(loadingBuildings = true, error = null)
        request { services.portal.buildings() }.onSuccess { buildings ->
            val selected = buildings.find { it.code == state.selectedBuilding?.code } ?: buildings.first()
            state = state.copy(buildings = buildings, selectedBuilding = selected, loadingBuildings = false)
        }.onFailure { state = state.copy(loadingBuildings = false, error = friendlyErrorMessage(it, "教学楼加载失败")) }
    }
    LaunchedEffect(state.selectedBuilding, state.date, state.loadingBuildings, retry) {
        val building = state.selectedBuilding ?: return@LaunchedEffect
        if (state.loadingBuildings) return@LaunchedEffect
        state = state.copy(loadingRooms = true, week = null, classrooms = emptyList(), selectedFloor = null, error = null)
        request { services.portal.freeRooms(state.date.toString(), building) }.onSuccess {
            state = state.copy(loadingRooms = false, periodGroups = it.periodGroups, week = it.week, classrooms = it.classrooms)
        }.onFailure { state = state.copy(loadingRooms = false, error = friendlyErrorMessage(it, "教室查询失败")) }
    }
    FreeClassroomContent(state = state,
        onSelectDate = { state = state.copy(date = it) },
        onSelectBuilding = { state = state.copy(selectedBuilding = it) },
        onTogglePeriodGroup = {
            val set = state.selectedPeriodGroupIndices
            state = state.copy(selectedPeriodGroupIndices = if (it in set) set - it else set + it)
        },
        onSelectFloor = { state = state.copy(selectedFloor = it) },
        onRefresh = { if (services.bound) retry++ else bind() }, onOpenPortalAccount = bind, onBack = back)
}

private enum class GradePage { HOME, GRADES, LABOR, INNOVATION }

@Composable
fun LiveGrades(services: CampusServices, bind: () -> Unit, back: () -> Unit) = key(services) {
    val scope = rememberCoroutineScope()
    val vpnState by services.vpnState.collectAsState()
    var page by remember { mutableStateOf(GradePage.HOME) }
    var job by remember { mutableStateOf<Job?>(null) }
    fun refresh(target: GradePage = page, force: Boolean = false) {
        if (!services.bound) return bind()
        if (job?.isActive == true) return
        job = scope.launch {
            if (target == GradePage.HOME) services.loadAcademic(force = force)
            if (target == GradePage.HOME || target == GradePage.GRADES) {
                services.loadGrades(force = force)
            }
            if (target == GradePage.HOME || target == GradePage.LABOR) services.loadLabor(force = force)
            if (target == GradePage.HOME || target == GradePage.INNOVATION) services.loadInnovation(force = force)
        }
    }
    fun exit() { if (page == GradePage.HOME) back() else page = GradePage.HOME }
    LaunchedEffect(services) {
        services.hydrateCache()
        if (services.bound) refresh(target = GradePage.HOME, force = false)
    }
    when (page) {
        GradePage.LABOR -> LaborScoreDetailsContent(
            services.labor,
            { refresh(target = GradePage.LABOR, force = true) },
            bind,
            ::exit,
        )
        GradePage.INNOVATION -> InnovationCreditContent(
            services.innovation,
            vpnState is CampusVpnGateway.State.Connecting,
            { refresh(target = GradePage.INNOVATION, force = true) },
            bind,
            ::exit,
        )
        else -> GradeCenterContent(page == GradePage.GRADES, services.grades, services.gradeSync,
            services.academic, services.labor, services.innovation,
            { refresh(GradePage.HOME, force = true) },
            { refresh(GradePage.GRADES, force = true) },
            { refresh(GradePage.LABOR, force = true) }, bind,
            { page = GradePage.GRADES }, { page = GradePage.LABOR }, { page = GradePage.INNOVATION }, ::exit)
    }
}

@Composable
fun LiveLibrary(services: CampusServices, bind: () -> Unit, back: () -> Unit) = key(services) {
    val client = services.runtime.libraryClient
    val scope = rememberCoroutineScope()
    val vpnState by services.vpnState.collectAsState()
    var state by remember { mutableStateOf(LibraryUiState(loansNotLoggedIn = !services.bound)) }
    var submitted by remember { mutableStateOf(state.query to state.field) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var loansJob by remember { mutableStateOf<Job?>(null) }
    var detailJob by remember { mutableStateOf<Job?>(null) }
    var loansLoadedOnce by remember { mutableStateOf(false) }
    fun search(more: Boolean) {
        val keyword = if (more) submitted.first else state.query.trim()
        if (!more && keyword.isEmpty()) {
            state = state.copy(hasSearched = true, searchError = "请输入书名、作者或 ISBN 关键词")
            return
        }
        if (more && (state.searching || state.loadingMoreSearch || state.searchResults.size >= state.searchTotal)) return
        if (!more) {
            submitted = keyword to state.field
            searchJob?.cancel()
        } else if (searchJob?.isActive == true) {
            return
        }
        val field = if (more) submitted.second else state.field
        val page = if (more) state.searchPage + 1 else 1
        state = state.copy(
            hasSearched = true,
            searching = !more,
            loadingMoreSearch = more,
            searchError = null,
            searchPage = if (more) state.searchPage else 1,
        )
        searchJob = scope.launch {
            request { client.search(keyword, field, page).getOrThrow() }
                .onSuccess { result ->
                    state = if (more) {
                        val merged = (state.searchResults + result.items).distinctBy { b ->
                            b.bibId.ifBlank { b.title + b.callNumber }
                        }
                        state.copy(
                            searching = false,
                            loadingMoreSearch = false,
                            searchResults = merged,
                            searchTotal = result.total,
                            searchPage = page,
                            searchError = null,
                        )
                    } else {
                        state.copy(
                            searching = false,
                            loadingMoreSearch = false,
                            searchResults = result.items,
                            searchTotal = result.total,
                            searchPage = 1,
                            searchError = null,
                        )
                    }
                }
                .onFailure { err ->
                    state = state.copy(
                        searching = false,
                        loadingMoreSearch = false,
                        searchError = friendlyErrorMessage(
                            err,
                            if (more) "加载更多结果失败" else "馆藏检索失败，请稍后重试",
                        ),
                    )
                }
        }
    }
    fun loans(more: Boolean) {
        if (!services.bound) {
            state = state.copy(
                loadingLoans = false,
                loadingMoreLoans = false,
                loansNotLoggedIn = true,
                loansError = null,
            )
            return
        }
        if (more && (state.loadingLoans || state.loadingMoreLoans || state.loans.size >= state.loansTotal)) return
        if (!more) loansJob?.cancel()
        val page = if (more) state.loansPage + 1 else 1
        loansLoadedOnce = true
        state = state.copy(
            loadingLoans = !more,
            loadingMoreLoans = more,
            loansNotLoggedIn = false,
            loansError = null,
        )
        loansJob = scope.launch {
            request { services.portal.libraryLoans(page) }
                .onSuccess { result ->
                    state = state.copy(
                        loadingLoans = false,
                        loadingMoreLoans = false,
                        loans = if (more) state.loans + result.items else result.items,
                        loansPage = page,
                        loansTotal = result.total,
                        loansError = null,
                    )
                }
                .onFailure { err ->
                    state = state.copy(
                        loadingLoans = false,
                        loadingMoreLoans = false,
                        loansError = friendlyErrorMessage(
                            err,
                            if (more) "加载更多结果失败" else "获取借阅信息失败",
                        ),
                    )
                }
        }
    }
    fun openBookDetail(bibId: String, title: String) {
        if (bibId.isBlank()) return
        detailJob?.cancel()
        state = state.copy(
            detailSheet = LibraryDetailSheetState(
                bibId = bibId,
                fallbackTitle = title,
                loading = true,
            ),
        )
        detailJob = scope.launch {
            val detailDeferred = async { request { client.detail(bibId) } }
            val holdingsDeferred = async { request { client.holdings(bibId) } }
            val detailRes = detailDeferred.await()
            val holdingsRes = holdingsDeferred.await()
            val errorMsg = if (detailRes.isFailure && holdingsRes.isFailure) {
                friendlyErrorMessage(detailRes.exceptionOrNull(), "书目详情与馆藏加载失败")
            } else {
                null
            }
            val detail = detailRes.getOrNull()
            val sheet = state.detailSheet ?: return@launch
            if (sheet.bibId != bibId) return@launch
            val hasIsbns = !detail?.isbns.isNullOrEmpty()
            state = state.copy(
                detailSheet = sheet.copy(
                    loading = false,
                    detail = detail,
                    loadingCover = hasIsbns,
                    holdings = holdingsRes.getOrNull().orEmpty(),
                    error = errorMsg,
                ),
            )
            if (detail != null && detail.isbns.isNotEmpty()) {
                val cover = client.fetchCover(bibId, detail.isbns)
                val currentSheet = state.detailSheet ?: return@launch
                if (currentSheet.bibId != bibId) return@launch
                state = state.copy(
                    detailSheet = currentSheet.copy(
                        coverBytes = cover,
                        loadingCover = false,
                    ),
                )
            }
        }
    }
    LibraryContent(uiState = state, isTunnelConnecting = vpnState is CampusVpnGateway.State.Connecting,
        onSelectTab = {
            state = state.copy(activeTab = it)
            if (it == LibraryTab.LOANS && !loansLoadedOnce) loans(false)
        },
        onUpdateQuery = { state = state.copy(query = it) },
        onSelectField = { field ->
            if (state.field != field) {
                state = state.copy(field = field)
                if (state.hasSearched && state.query.isNotBlank()) search(false)
            }
        },
        onSubmitSearch = { search(false) }, onLoadMoreSearch = { search(true) },
        onRefreshLoans = { loans(false) }, onLoadMoreLoans = { loans(true) },
        onOpenBookDetail = { id, title -> openBookDetail(id, title) },
        onDismissBookDetail = {
            detailJob?.cancel()
            state = state.copy(detailSheet = null)
        },
        onOpenPortalBind = bind,
        onBack = back,
    )
}
