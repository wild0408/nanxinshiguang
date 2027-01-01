package com.wild0408.nanxinshiguang.core.navigation

import com.wild0408.nanxinshiguang.core.ui.components.PlatformBackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.booking.ui.CampusBookingContent
import com.wild0408.nanxinshiguang.feature.booking.ui.CampusBookingTab
import com.wild0408.nanxinshiguang.feature.booking.ui.CampusBookingViewModel
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapContent
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapViewModel
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomContent
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomViewModel
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityCenterContent
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityViewModel
import com.wild0408.nanxinshiguang.feature.exam.ui.ExamScheduleContent
import com.wild0408.nanxinshiguang.feature.exam.ui.ExamScheduleViewModel
import com.wild0408.nanxinshiguang.feature.grade.ui.InnovationCreditContent
import com.wild0408.nanxinshiguang.feature.grade.ui.InnovationCreditViewModel
import com.wild0408.nanxinshiguang.feature.grade.ui.LaborScoreDetailsContent
import com.wild0408.nanxinshiguang.feature.grade.ui.LaborScoreViewModel
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryContent
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryViewModel
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.PocketUniContent
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.PocketUniViewModel
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupContent
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupContentUiState
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupTestStatus
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupViewModel
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseNameListContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseNameListViewModel
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseNameSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseTableSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.ManageCourseTablesContent
import com.wild0408.nanxinshiguang.feature.settings.ui.ManageCourseTablesViewModel
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickActionsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsViewModel
import com.wild0408.nanxinshiguang.feature.settings.ui.TestResult
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsActions
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsUiState
import com.wild0408.nanxinshiguang.feature.settings.ui.toAppThemeMode
import com.wild0408.nanxinshiguang.feature.settings.ui.toShared
import org.koin.compose.viewmodel.koinViewModel

/**
 * 集中收敛 Android 端 14 个纯状态转发型薄壳 Screen，
 * 避免在各 feature 目录下散落大量 20~35 行的单函数胶水文件。
 */

@Composable
internal fun CampusBookingScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: CampusBookingViewModel = koinViewModel(),
) {
    val uiState by viewModel.controller.uiState.collectAsStateWithLifecycle()
    val isViewingVenueDetail =
        uiState.activeTab == CampusBookingTab.VENUES && uiState.selectedVenue != null
    PlatformBackHandler(enabled = isViewingVenueDetail) { viewModel.controller.closeVenue() }
    CampusBookingContent(
        uiState = uiState,
        actions = viewModel.controller.actions,
        onOpenPortalBind = { onNavigate(Destination.PortalBind) },
        onBack = onBack,
    )
}

@Composable
internal fun PocketUniScreen(
    onBack: () -> Unit,
    viewModel: PocketUniViewModel = koinViewModel(),
) {
    val authState by viewModel.controller.authState.collectAsStateWithLifecycle()
    val profile by viewModel.controller.profile.collectAsStateWithLifecycle()
    val creditSummary by viewModel.controller.creditSummary.collectAsStateWithLifecycle()
    val uiState by viewModel.controller.uiState.collectAsStateWithLifecycle()
    PocketUniContent(
        authState = authState,
        profile = profile,
        creditSummary = creditSummary,
        uiState = uiState,
        actions = viewModel.controller.actions,
        onBack = onBack,
    )
}

@Composable
internal fun ExamScheduleScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: ExamScheduleViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ExamScheduleContent(
        state = state,
        onRefresh = viewModel::refresh,
        onOpenPortalAccount = { onNavigate(Destination.PortalAccount) },
        onBack = onBack,
    )
}

@Composable
internal fun LaborScoreDetailsScreen(
    onBack: () -> Unit,
    onBind: () -> Unit,
    viewModel: LaborScoreViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaborScoreDetailsContent(
        state = state,
        onRefresh = viewModel::refresh,
        onBind = onBind,
        onBack = onBack,
    )
}

@Composable
internal fun InnovationCreditScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: InnovationCreditViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    InnovationCreditContent(
        state = state,
        isTunnelConnecting = vpnState is CampusVpnGateway.State.Connecting,
        onRefresh = viewModel::refresh,
        onOpenPortalAccount = { onNavigate(Destination.PortalAccount) },
        onBack = onBack,
    )
}

@Composable
internal fun ElectricityCenterScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: ElectricityViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lowThresholdKwh by viewModel.lowThresholdKwh.collectAsStateWithLifecycle()
    ElectricityCenterContent(
        state = state,
        onBack = onBack,
        onEditConfiguration = viewModel::editConfiguration,
        onRefresh = viewModel::refresh,
        onLoginAndLoadCampuses = viewModel::loginAndLoadCampuses,
        onSelectCampus = viewModel::selectCampus,
        onSelectBuilding = viewModel::selectBuilding,
        onSelectRoom = viewModel::selectRoom,
        onSaveAndQuery = viewModel::saveAndQuery,
        lowThresholdKwh = lowThresholdKwh.toDouble(),
        onLowThresholdChanged = { next -> viewModel.setLowThresholdKwh(next.toFloat()) },
        onGoRecharge = { onNavigate(Destination.CampusCard) },
    )
}

@Composable
internal fun FreeClassroomScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: FreeClassroomViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    FreeClassroomContent(
        state = state,
        onSelectDate = viewModel::selectDate,
        onSelectBuilding = viewModel::selectBuilding,
        onTogglePeriodGroup = viewModel::togglePeriodGroup,
        onSelectFloor = viewModel::selectFloor,
        onRefresh = viewModel::refresh,
        onOpenPortalAccount = { onNavigate(Destination.PortalAccount) },
        onBack = onBack,
    )
}

@Composable
internal fun BusMapScreen(
    onBack: () -> Unit,
    viewModel: BusMapViewModel = koinViewModel(),
) {
    val mapState by viewModel.uiState.collectAsStateWithLifecycle()
    val tileRevision by viewModel.tileRevision.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.startPolling()
        onPauseOrDispose { viewModel.stopPolling() }
    }
    BusMapContent(
        mapState = mapState,
        tileRevision = tileRevision,
        peekTileImage = { coord -> viewModel.peekTileBitmap(coord)?.asImageBitmap() },
        onRequestTiles = viewModel::requestTiles,
        onRefresh = viewModel::refresh,
        onBack = onBack,
    )
}

@Composable
internal fun LibraryScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    LibraryContent(
        uiState = uiState,
        isTunnelConnecting = vpnState is CampusVpnGateway.State.Connecting,
        onSelectTab = viewModel::selectTab,
        onUpdateQuery = viewModel::updateQuery,
        onSelectField = viewModel::selectField,
        onSubmitSearch = viewModel::submitSearch,
        onLoadMoreSearch = viewModel::loadMoreSearch,
        onRefreshLoans = viewModel::refreshLoans,
        onLoadMoreLoans = viewModel::loadMoreLoans,
        onOpenBookDetail = viewModel::openBookDetail,
        onDismissBookDetail = viewModel::dismissBookDetail,
        onOpenPortalBind = { onNavigate(Destination.PortalBind) },
        onBack = onBack,
    )
}

@Composable
internal fun QuickActionsScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
) {
    QuickActionsContent(
        onOpenTweakSchedule = { onNavigate(Destination.TweakSchedule) },
        onOpenQuickDelete = { onNavigate(Destination.QuickDelete) },
        onOpenTimeScheduleManagement = { onNavigate(Destination.TimeScheduleManagement) },
        onBack = onBack,
    )
}

@Composable
internal fun CourseNameListScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: CourseNameListViewModel = koinViewModel(),
) {
    val courses by viewModel.uniqueCourseNames.collectAsStateWithLifecycle()
    val summaryItems = remember(courses) {
        courses.map { CourseNameSummaryItem(name = it.name, count = it.count) }
    }
    CourseNameListContent(
        courses = summaryItems,
        onAddCourse = { onNavigate(Destination.AddEditCourse(null)) },
        onOpenCourseDetail = { name -> onNavigate(Destination.CourseManagementDetail(name)) },
        onBack = onBack,
    )
}

@Composable
internal fun ThemeSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.appSettings
    ThemeSettingsContent(
        uiState = ThemeSettingsUiState(
            themeMode = settings.themeMode.toShared(),
            materialLevel = settings.materialLevel,
            trueProgressiveBlur = settings.trueProgressiveBlur,
            predictiveBackEnabled = settings.predictiveBackEnabled,
            hapticFeedbackEnabled = settings.hapticFeedbackEnabled,
        ),
        actions = remember(viewModel) {
            ThemeSettingsActions(
                onThemeModeChanged = { viewModel.onThemeModeChanged(it.toAppThemeMode()) },
                onMaterialLevelChanged = viewModel::onMaterialLevelChanged,
                onTrueProgressiveBlurChanged = viewModel::onTrueProgressiveBlurChanged,
                onPredictiveBackEnabledChanged = viewModel::onPredictiveBackEnabledChanged,
                onHapticFeedbackEnabledChanged = viewModel::onHapticFeedbackEnabledChanged,
            )
        },
        onBack = onBack,
    )
}

@Composable
internal fun ManageCourseTablesScreen(
    onBack: () -> Unit,
    viewModel: ManageCourseTablesViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val summaryItems = remember(uiState.courseTables) {
        uiState.courseTables.map { CourseTableSummaryItem(id = it.id, name = it.name) }
    }
    ManageCourseTablesContent(
        courseTables = summaryItems,
        currentActiveTableId = uiState.currentActiveTableId.orEmpty(),
        onSwitchCourseTable = viewModel::switchCourseTable,
        onCreateNewCourseTable = viewModel::createNewCourseTable,
        onRenameCourseTable = { id, newName ->
            uiState.courseTables.firstOrNull { it.id == id }?.let { table ->
                viewModel.updateCourseTable(table.copy(name = newName))
            }
        },
        onDeleteCourseTable = { id ->
            uiState.courseTables.firstOrNull { it.id == id }?.let { table ->
                viewModel.deleteCourseTable(table)
            }
        },
        onBack = onBack,
    )
}

@Composable
internal fun BackupScreen(
    onBack: () -> Unit,
    viewModel: BackupViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val testStatus = when (val res = uiState.testResult) {
        TestResult.Idle -> BackupTestStatus.Idle
        TestResult.Success -> BackupTestStatus.Success
        is TestResult.Error -> BackupTestStatus.Error(res.message)
    }
    BackupContent(
        uiState = BackupContentUiState(
            baseUrl = uiState.baseUrl,
            username = uiState.username,
            rootPath = uiState.rootPath,
            hasSavedPassword = uiState.hasSavedPassword,
            isTesting = uiState.isTesting,
            isBusy = uiState.isBusy,
            testStatus = testStatus,
        ),
        actions = remember(viewModel) {
            BackupContentActions(
                onTestConnection = viewModel::testWebDavConnection,
                onDisconnect = viewModel::disconnectWebDav,
                onBackupToWebDav = viewModel::backupToWebDav,
                onRestoreFromWebDav = viewModel::restoreFromWebDav,
            )
        },
        onBack = onBack,
    )
}
