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
    fun search(more: Boolean) {
        if (more && searchJob?.isActive == true) return
        searchJob?.cancel()
        if (!more) submitted = state.query.trim() to state.field
        val page = if (more) state.searchPage + 1 else 1
        state = state.copy(searching = !more, loadingMoreSearch = more, searchError = null, hasSearched = true,
            searchResults = if (more) state.searchResults else emptyList(), searchTotal = if (more) state.searchTotal else 0)
        searchJob = scope.launch {
            request { client.search(submitted.first, submitted.second, page).getOrThrow() }
                .onSuccess { state = state.copy(searchResults = state.searchResults + it.items, searchPage = page, searchTotal = it.total) }
                .onFailure { state = state.copy(searchError = friendlyErrorMessage(it, "检索失败")) }
            state = state.copy(searching = false, loadingMoreSearch = false)
        }
    }
    fun loans(more: Boolean) {
        if (!services.bound || state.loadingLoans || state.loadingMoreLoans) return
        val page = if (more) state.loansPage + 1 else 1
        state = state.copy(loadingLoans = !more, loadingMoreLoans = more, loansError = null)
        scope.launch {
            request { services.portal.libraryLoans(page) }
                .onSuccess { state = state.copy(loans = if (more) state.loans + it.items else it.items, loansPage = page, loansTotal = it.total) }
                .onFailure { state = state.copy(loansError = friendlyErrorMessage(it, "获取借阅信息失败")) }
            state = state.copy(loadingLoans = false, loadingMoreLoans = false)
        }
    }
    LaunchedEffect(state.detailSheet?.bibId) {
        val sheet = state.detailSheet ?: return@LaunchedEffect
        val info = request { client.detail(sheet.bibId) }
        val holdings = request { client.holdings(sheet.bibId) }
        state = state.copy(detailSheet = sheet.copy(loading = false, detail = info.getOrNull(),
            holdings = holdings.getOrNull().orEmpty(),
            error = (info.exceptionOrNull() ?: holdings.exceptionOrNull())?.let {
                friendlyErrorMessage(it, "图书详情加载失败")
            }))
    }
    LibraryContent(uiState = state, isTunnelConnecting = vpnState is CampusVpnGateway.State.Connecting,
        onSelectTab = {
            state = state.copy(activeTab = it)
            if (it == LibraryTab.LOANS) loans(false)
        },
        onUpdateQuery = { state = state.copy(query = it) }, onSelectField = { state = state.copy(field = it) },
        onSubmitSearch = { search(false) }, onLoadMoreSearch = { search(true) },
        onRefreshLoans = { loans(false) }, onLoadMoreLoans = { loans(true) },
        onOpenBookDetail = { id, title -> state = state.copy(detailSheet = LibraryDetailSheetState(id, title)) },
        onDismissBookDetail = { state = state.copy(detailSheet = null) }, onOpenPortalBind = bind, onBack = back)
}
