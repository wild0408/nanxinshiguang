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
    fun refresh() {
        if (!services.bound) return bind()
        if (!services.exams.loading) scope.launch { services.loadExams() }
    }
    LaunchedEffect(services) { if (services.bound && services.exams.snapshot == null) refresh() }
    ExamScheduleContent(state = services.exams, onRefresh = ::refresh, onOpenPortalAccount = bind, onBack = back)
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
        }.onFailure { state = state.copy(loadingBuildings = false, error = it.message ?: "教学楼加载失败") }
    }
    LaunchedEffect(state.selectedBuilding, state.date, state.loadingBuildings, retry) {
        val building = state.selectedBuilding ?: return@LaunchedEffect
        if (state.loadingBuildings) return@LaunchedEffect
        state = state.copy(loadingRooms = true, week = null, classrooms = emptyList(), selectedFloor = null, error = null)
        request { services.portal.freeRooms(state.date.toString(), building) }.onSuccess {
            state = state.copy(loadingRooms = false, periodGroups = it.periodGroups, week = it.week, classrooms = it.classrooms)
        }.onFailure { state = state.copy(loadingRooms = false, error = it.message ?: "教室查询失败") }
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
    var grade by remember { mutableStateOf(GradeCenterUiState()) }
    var sync by remember { mutableStateOf(GradeSyncUiState()) }
    var labor by remember { mutableStateOf(LaborScoreState(status =
        if (services.bound) LaborScoreStatus.Idle else LaborScoreStatus.NotLoggedIn)) }
    var innovation by remember { mutableStateOf(InnovationCreditState(status =
        if (services.bound) InnovationCreditStatus.Idle else InnovationCreditStatus.NotLoggedIn)) }
    var job by remember { mutableStateOf<Job?>(null) }
    fun refresh(target: GradePage = page) {
        if (!services.bound) return bind()
        if (job?.isActive == true) return
        job = scope.launch {
            if (target == GradePage.HOME) services.loadAcademic()
            if (target == GradePage.HOME || target == GradePage.GRADES) {
                sync = GradeSyncUiState(loading = true)
                services.portal.fetchGrades().onSuccess { records ->
                    val semesters = records.map { it.semester }.distinct().sortedDescending()
                    val summaries = semesters.associateWith { sem -> summarizeGradeRecords(records.filter { it.semester == sem }, sem) }
                    val selected = semesters.firstOrNull()
                    grade = GradeCenterUiState(semesters = semesters, selectedSemester = selected,
                        records = records, semesterSummaries = summaries, summary = selected?.let { summaries[it] })
                    sync = GradeSyncUiState()
                }.onFailure { sync = GradeSyncUiState(errorMessage = it.message ?: "成绩同步失败") }
            }
            if (target == GradePage.HOME || target == GradePage.LABOR) {
                labor = labor.copy(loading = true, status = LaborScoreStatus.Loading)
                labor = request { services.portal.laborScore() }.fold(
                    { LaborScoreState(score = it, status = LaborScoreStatus.Success) },
                    { LaborScoreState(error = it.message, status = LaborScoreStatus.Error) })
            }
            if (target == GradePage.HOME || target == GradePage.INNOVATION) {
                innovation = innovation.copy(loading = true, status = InnovationCreditStatus.Loading)
                innovation = request { services.portal.innovationCredits() }.fold(
                    { InnovationCreditState(snapshot = it, status = InnovationCreditStatus.Success) },
                    { InnovationCreditState(error = it.message, status = InnovationCreditStatus.Error) })
            }
        }
    }
    fun exit() { if (page == GradePage.HOME) back() else page = GradePage.HOME }
    LaunchedEffect(services) { if (services.bound) refresh() }
    when (page) {
        GradePage.LABOR -> LaborScoreDetailsContent(labor, { refresh() }, bind, ::exit)
        GradePage.INNOVATION -> InnovationCreditContent(
            innovation,
            vpnState is CampusVpnGateway.State.Connecting,
            { refresh() },
            bind,
            ::exit,
        )
        else -> GradeCenterContent(page == GradePage.GRADES, grade, sync, services.academic, labor, innovation,
            { refresh(GradePage.HOME) }, { refresh(GradePage.GRADES) }, { refresh(GradePage.LABOR) }, bind,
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
                .onFailure { state = state.copy(searchError = it.message ?: "检索失败") }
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
                .onFailure { state = state.copy(loansError = it.message ?: "获取借阅信息失败") }
            state = state.copy(loadingLoans = false, loadingMoreLoans = false)
        }
    }
    LaunchedEffect(state.detailSheet?.bibId) {
        val sheet = state.detailSheet ?: return@LaunchedEffect
        val info = request { client.detail(sheet.bibId) }
        val holdings = request { client.holdings(sheet.bibId) }
        state = state.copy(detailSheet = sheet.copy(loading = false, detail = info.getOrNull(),
            holdings = holdings.getOrNull().orEmpty(), error = (info.exceptionOrNull() ?: holdings.exceptionOrNull())?.message))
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
