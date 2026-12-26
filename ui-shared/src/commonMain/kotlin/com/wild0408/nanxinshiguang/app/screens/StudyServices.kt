package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.classroom.ui.*
import com.wild0408.nanxinshiguang.feature.exam.ui.ExamScheduleContent
import com.wild0408.nanxinshiguang.feature.grade.ui.*
import com.wild0408.nanxinshiguang.feature.library.data.LibrarySearchField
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
    val scope = rememberCoroutineScope()
    val controller = remember(services, scope) {
        FreeClassroomController(
            scope = scope,
            initialNotLoggedIn = !services.bound,
            dataSource = object : FreeClassroomDataSource {
                override suspend fun isLoggedIn(): Boolean = services.bound

                override suspend fun fetchBuildings(): FreeClassroomLoadOutcome<List<CampusBuilding>> =
                    request { services.portal.buildings() }.fold(
                        onSuccess = { FreeClassroomLoadOutcome.Success(it) },
                        onFailure = { FreeClassroomLoadOutcome.Error(friendlyErrorMessage(it, "教学楼加载失败")) },
                    )

                override suspend fun fetchClassrooms(
                    dateKey: String,
                    building: CampusBuilding,
                ) = request { services.portal.freeRooms(dateKey, building) }.fold(
                    onSuccess = { FreeClassroomLoadOutcome.Success(it) },
                    onFailure = { FreeClassroomLoadOutcome.Error(friendlyErrorMessage(it, "教室查询失败")) },
                )
            },
        )
    }
    LaunchedEffect(controller, services.bound) {
        if (services.bound) controller.loadBuildings()
    }
    val state by controller.uiState.collectAsState()
    FreeClassroomContent(
        state = state,
        onSelectDate = controller::selectDate,
        onSelectBuilding = controller::selectBuilding,
        onTogglePeriodGroup = controller::togglePeriodGroup,
        onSelectFloor = controller::selectFloor,
        onRefresh = { if (services.bound) controller.refresh() else bind() },
        onOpenPortalAccount = bind,
        onBack = back,
    )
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
        else -> GradeCenterContent(
            page == GradePage.GRADES,
            services.grades,
            services.gradeSync,
            services.academic,
            services.labor,
            services.innovation,
            { refresh(GradePage.HOME, force = true) },
            { refresh(GradePage.GRADES, force = true) },
            { refresh(GradePage.LABOR, force = true) },
            bind,
            { page = GradePage.GRADES },
            { page = GradePage.LABOR },
            { page = GradePage.INNOVATION },
            ::exit,
        )
    }
}

@Composable
fun LiveLibrary(services: CampusServices, bind: () -> Unit, back: () -> Unit) = key(services) {
    val client = services.runtime.libraryClient
    val scope = rememberCoroutineScope()
    val vpnState by services.vpnState.collectAsState()
    val controller = remember(services, scope) {
        LibraryController(
            scope = scope,
            initialLoansNotLoggedIn = !services.bound,
            formatError = { err, fallback -> friendlyErrorMessage(err, fallback) },
            dataSource = object : LibraryControllerDataSource {
                override fun isLoansLoggedIn(): Boolean = services.bound

                override suspend fun search(keyword: String, field: LibrarySearchField, page: Int) =
                    request { client.search(keyword, field, page).getOrThrow() }

                override suspend fun fetchLoans(page: Int): LibraryLoansOutcome =
                    request { services.portal.libraryLoans(page) }.fold(
                        onSuccess = { LibraryLoansOutcome.Success(it) },
                        onFailure = {
                            LibraryLoansOutcome.Error(
                                friendlyErrorMessage(
                                    it,
                                    if (page > 1) "加载更多结果失败" else "获取借阅信息失败",
                                ),
                            )
                        },
                    )

                override suspend fun fetchBookDetail(bibId: String) = request { client.detail(bibId) }
                override suspend fun fetchHoldings(bibId: String) = request { client.holdings(bibId) }
                override suspend fun fetchCover(bibId: String, isbns: List<String>) = client.fetchCover(bibId, isbns)
            },
        )
    }
    val state by controller.uiState.collectAsState()
    LibraryContent(
        uiState = state,
        isTunnelConnecting = vpnState is CampusVpnGateway.State.Connecting,
        onSelectTab = controller::selectTab,
        onUpdateQuery = controller::updateQuery,
        onSelectField = controller::selectField,
        onSubmitSearch = controller::submitSearch,
        onLoadMoreSearch = controller::loadMoreSearch,
        onRefreshLoans = controller::refreshLoans,
        onLoadMoreLoans = controller::loadMoreLoans,
        onOpenBookDetail = controller::openBookDetail,
        onDismissBookDetail = controller::dismissBookDetail,
        onOpenPortalBind = bind,
        onBack = back,
    )
}
