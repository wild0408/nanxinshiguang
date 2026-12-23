package com.wild0408.nanxinshiguang.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.GridView
import com.haooz.nexioui.icon.extended.Home
import com.haooz.nexioui.icon.extended.ListView
import com.haooz.nexioui.icon.extended.Settings
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaydialog.NexioPopupHost
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCombinedBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.AppBottomBar
import com.wild0408.nanxinshiguang.core.ui.components.HorizontalPageSwitch
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.rememberPageSwitchState
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.theme.NanxinBaseTheme
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinActions
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinContent
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinListUiState
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleSnapshot
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleState
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleStatus
import com.wild0408.nanxinshiguang.feature.exam.ui.ExamScheduleContent
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcelSource
import com.wild0408.nanxinshiguang.feature.express.data.ExpressSmsParser
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressActions
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContent
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContentUiState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.schedule.data.DEFAULT_SCHEDULE_COLOR_MAPS
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuote
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleTimeSlotModel
import com.wild0408.nanxinshiguang.feature.schedule.data.mergeScheduleCourseItems
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleActions
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleContent
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleUiState
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayStatus
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleActions
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleContent
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleContentState
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherState
import com.wild0408.nanxinshiguang.feature.servicehub.data.NowBriefInput
import com.wild0408.nanxinshiguang.feature.servicehub.data.NowCourseSlot
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardSpan
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardType
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutCodec
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutConfig
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceNowBriefEngine
import com.wild0408.nanxinshiguang.feature.servicehub.data.createCampusWeatherApi
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceBentoRenderData
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceContent
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceHubActions
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceHubTarget
import com.wild0408.nanxinshiguang.feature.servicehub.ui.UpcomingExamBrief
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContentUiState
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsActions
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsUiState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOverviewState
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.nav_course_schedule
import com.wild0408.nanxinshiguang.uishared.resources.nav_service
import com.wild0408.nanxinshiguang.uishared.resources.nav_settings
import com.wild0408.nanxinshiguang.uishared.resources.nav_today_schedule
import com.wild0408.nanxinshiguang.uishared.resources.wb_sunny_24px
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import kotlin.time.Clock

/**
 * 宿主元数据：供 iOS / 鸿蒙 / 桌面端共享入口展示平台标识与版本号。
 */
@Immutable
data class MultiplatformHostInfo(
    val platformLabel: String,
    val versionName: String = "2.17.0",
    val versionCode: Int = 35,
)

private enum class SharedHostRoute {
    SHELL,
    EXAM,
    EXPRESS,
    BULLETIN,
    THEME_SETTINGS,
    STYLE_SETTINGS,
    MORE_OPTIONS,
}

/**
 * 跨平台统一根 Composable（供 iOS `MainViewController`、鸿蒙 `OhosMain` 及精简宿主直接挂载）：
 * - 注入 [PlatformUiHost] 与 [ToastManager]；
 * - 完整承载 4 主 Tab（今日 / 课表 / 服务 / 设置）与核心共享二级页；
 * - 天气与雷达实时对接 `:shared` 纯 Ktor 网络客户端。
 */
@Composable
fun NanxinMultiplatformRoot(
    platformHost: PlatformUiHost,
    hostInfo: MultiplatformHostInfo,
    initialTab: Int = 2,
) {
    LaunchedEffect(platformHost) {
        ToastManager.install { message -> platformHost.showToast(message) }
    }

    var themeMode by remember { mutableStateOf(SharedThemeMode.LIGHT) }
    var materialLevel by remember { mutableStateOf(NexioMaterialLevel.Soft) }
    var trueProgressiveBlur by remember { mutableStateOf(true) }
    var scheduleStyle by remember { mutableStateOf(ScheduleGridStyleComposed.DEFAULT) }
    var showWeekends by remember { mutableStateOf(false) }
    var showNonCurrentWeek by remember { mutableStateOf(false) }
    var showExamsInSchedule by remember { mutableStateOf(true) }
    var startScreen by remember { mutableStateOf(SharedStartScreen.COURSE_SCHEDULE) }
    var route by remember { mutableStateOf(SharedHostRoute.SHELL) }
    var activeTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 3)) }

    val darkTheme = themeMode == SharedThemeMode.DARK

    val scope = rememberCoroutineScope()
    val weatherApi = remember { createCampusWeatherApi() }
    var weatherState by remember { mutableStateOf(CampusWeatherState(isRefreshing = true)) }
    fun refreshWeather() {
        scope.launch {
            weatherState = weatherState.copy(isRefreshing = true, errorMessage = null)
            val snap = runCatching { weatherApi.fetchNuistWeather() }.getOrNull()
            weatherState = weatherState.copy(
                snapshot = snap ?: weatherState.snapshot,
                isRefreshing = false,
                errorMessage = if (snap == null) "天气请求失败" else null,
            )
        }
    }
    LaunchedEffect(Unit) { refreshWeather() }

    var expressParcels by remember {
        mutableStateOf(
            listOf(
                ExpressParcel(
                    id = "exp_seed_1",
                    pickupCode = "213-1-7599",
                    station = "南信大气象谷驿站",
                    carrier = "圆通快递",
                    trackingTail = "3861",
                    rawSms = "【圆通快递】尾号3861包裹已到南信大气象谷驿站，凭213-1-7599取件",
                    source = ExpressParcelSource.MANUAL,
                    receivedAtMillis = currentTimeMillis(),
                ),
            ),
        )
    }
    var expressUiState by remember { mutableStateOf(ExpressContentUiState()) }

    val todayDate = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date }
    val upcomingExams = remember(todayDate) {
        listOf(
            UpcomingExamBrief(
                record = ExamRecord(
                    id = "kmp_exam_1",
                    courseCode = "ATMS201",
                    courseName = "大气物理学",
                    date = todayDate.plus(2, DateTimeUnit.DAY).toString(),
                    startTime = "09:00",
                    endTime = "11:00",
                    location = "气象楼 302",
                    remark = "座位号 18",
                ),
                daysUntil = 2,
            ),
        )
    }

    val bulletinSeed = remember(todayDate) {
        listOf(
            BulletinItem(
                id = "kmp_b1",
                title = "关于当前学期教学运行与考试周安排的通知",
                url = "https://jwc.nuist.edu.cn/",
                publisher = "教务处",
                publishDate = todayDate.toString(),
                categoryLabel = BulletinCategory.TEACHING_EXAM.label,
            ),
        )
    }
    var bulletinState by remember(bulletinSeed) {
        mutableStateOf(
            BulletinListUiState(
                items = bulletinSeed,
                totalCount = bulletinSeed.size,
            ),
        )
    }

    CompositionLocalProvider(LocalPlatformUiHost provides platformHost) {
        NanxinBaseTheme(
            darkTheme = darkTheme,
            materialLevel = materialLevel,
            trueProgressiveBlur = trueProgressiveBlur,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                when (route) {
                    SharedHostRoute.SHELL -> SharedMainTabShell(
                        selectedTab = activeTab,
                        onSelectTab = { activeTab = it },
                        darkTheme = darkTheme,
                        themeMode = themeMode,
                        scheduleStyle = scheduleStyle,
                        showWeekends = showWeekends,
                        showNonCurrentWeek = showNonCurrentWeek,
                        showExamsInSchedule = showExamsInSchedule,
                        startScreen = startScreen,
                        weatherState = weatherState,
                        expressParcels = expressParcels,
                        upcomingExams = upcomingExams,
                        onRefreshWeather = ::refreshWeather,
                        onEnsureRadarLoaded = {
                            if (weatherState.radarSnapshot == null && !weatherState.radarLoading) {
                                scope.launch {
                                    weatherState = weatherState.copy(radarLoading = true)
                                    val radar = runCatching { weatherApi.fetchRainRadar() }.getOrNull()
                                    weatherState = weatherState.copy(radarSnapshot = radar, radarLoading = false)
                                }
                            }
                        },
                        onFetchRadarTileBytes = { url ->
                            runCatching { weatherApi.fetchTileBytes(url) }.getOrNull()
                        },
                        onMarkExpressPickedUp = { id ->
                            expressParcels = expressParcels.map {
                                if (it.id == id) it.copy(isPickedUp = true) else it
                            }
                        },
                        onToggleDark = { isDark ->
                            themeMode = if (isDark) SharedThemeMode.DARK else SharedThemeMode.LIGHT
                        },
                        onShowWeekendsChanged = { showWeekends = it },
                        onShowNonCurrentWeekChanged = { showNonCurrentWeek = it },
                        onShowExamsInScheduleChanged = { showExamsInSchedule = it },
                        onStartScreenChanged = { startScreen = it },
                        onNavigateSubRoute = { route = it },
                    )

                    SharedHostRoute.EXAM -> ExamScheduleContent(
                        state = ExamScheduleState(
                            snapshot = ExamScheduleSnapshot(
                                semesterName = "当前学期",
                                exams = upcomingExams.map { it.record },
                            ),
                            status = ExamScheduleStatus.Success,
                        ),
                        onRefresh = { ToastManager.show("请先在原生宿主绑定统一门户后刷新") },
                        onOpenPortalAccount = { ToastManager.show("请先在原生宿主绑定统一门户") },
                        onBack = { route = SharedHostRoute.SHELL },
                    )

                    SharedHostRoute.EXPRESS -> ExpressContent(
                        expressState = ExpressState(
                            parcels = expressParcels,
                            lastSyncMillis = currentTimeMillis(),
                            isLoaded = true,
                        ),
                        uiState = expressUiState,
                        actions = ExpressActions(
                            onBack = { route = SharedHostRoute.SHELL },
                            onSelectTab = { tab ->
                                expressUiState = expressUiState.copy(selectedTab = tab, selectedStation = null)
                            },
                            onSelectStation = { station ->
                                expressUiState = expressUiState.copy(selectedStation = station)
                            },
                            onImportSmsText = { raw, onDone ->
                                val parsed = ExpressSmsParser.parseBatch(raw)
                                if (parsed.isEmpty()) {
                                    ToastManager.show("未识别到取件码")
                                    onDone(false)
                                } else {
                                    val now = currentTimeMillis()
                                    val added = parsed.mapIndexed { idx, item ->
                                        ExpressParcel(
                                            id = "kmp_${now}_$idx",
                                            pickupCode = item.pickupCode,
                                            station = item.station,
                                            carrier = item.carrier,
                                            platform = item.platform,
                                            trackingTail = item.trackingTail,
                                            rawSms = item.rawSms,
                                            receivedAtMillis = now,
                                            source = ExpressParcelSource.CLIPBOARD_PASTE,
                                        )
                                    }
                                    expressParcels = added + expressParcels
                                    onDone(true)
                                }
                            },
                            onAddManualParcel = { code, station, carrier, onDone ->
                                val now = currentTimeMillis()
                                expressParcels = listOf(
                                    ExpressParcel(
                                        id = "manual_$now",
                                        pickupCode = code.trim(),
                                        station = station.trim(),
                                        carrier = carrier.trim().ifBlank { "快递包裹" },
                                        receivedAtMillis = now,
                                        source = ExpressParcelSource.MANUAL,
                                    ),
                                ) + expressParcels
                                onDone(true)
                            },
                            onUpdateParcel = { id, code, station, carrier ->
                                expressParcels = expressParcels.map {
                                    if (it.id == id) {
                                        it.copy(
                                            pickupCode = code,
                                            station = station,
                                            carrier = carrier.ifBlank { it.carrier },
                                        )
                                    } else {
                                        it
                                    }
                                }
                            },
                            onTogglePickedUp = { target ->
                                expressParcels = expressParcels.map {
                                    if (it.id == target.id) it.copy(isPickedUp = !it.isPickedUp) else it
                                }
                            },
                            onMarkStationPickedUp = { station ->
                                expressParcels = expressParcels.map {
                                    if (!it.isPickedUp && it.station == station) it.copy(isPickedUp = true) else it
                                }
                            },
                            onDeleteParcel = { id ->
                                expressParcels = expressParcels.filterNot { it.id == id }
                            },
                            onClearPickedUp = {
                                expressParcels = expressParcels.filterNot { it.isPickedUp }
                            },
                            onOpenCampusMap = { ToastManager.show("地图定位请在宿主接入校园地图后使用") },
                        ),
                    )

                    SharedHostRoute.BULLETIN -> BulletinContent(
                        uiState = bulletinState,
                        isVpnConnecting = false,
                        supportsBackgroundNotify = false,
                        actions = BulletinActions(
                            onBack = { route = SharedHostRoute.SHELL },
                            onRefreshCurrentTab = { ToastManager.show("已刷新校园公告") },
                            onUpdateSearchQuery = { q -> bulletinState = bulletinState.copy(searchQuery = q) },
                            onSetSearchScope = { s -> bulletinState = bulletinState.copy(searchScope = s) },
                            onSubmitSearch = {
                                val q = bulletinState.searchQuery.trim()
                                val filtered = if (q.isEmpty()) bulletinSeed else bulletinSeed.filter {
                                    it.title.contains(q, ignoreCase = true) || it.publisher.contains(q, ignoreCase = true)
                                }
                                bulletinState = bulletinState.copy(
                                    activeSearchQuery = q,
                                    items = filtered,
                                    totalCount = filtered.size,
                                )
                            },
                            onClearSearch = {
                                bulletinState = bulletinState.copy(
                                    searchQuery = "",
                                    activeSearchQuery = "",
                                    items = bulletinSeed,
                                    totalCount = bulletinSeed.size,
                                )
                            },
                            onOpenArticle = { item -> platformHost.openUrl(item.url) },
                        ),
                    )

                    SharedHostRoute.THEME_SETTINGS -> ThemeSettingsContent(
                        uiState = ThemeSettingsUiState(
                            themeMode = themeMode,
                            materialLevel = materialLevel,
                            trueProgressiveBlur = trueProgressiveBlur,
                            showInteractionSection = false,
                        ),
                        actions = ThemeSettingsActions(
                            onThemeModeChanged = { themeMode = it },
                            onMaterialLevelChanged = { materialLevel = it },
                            onTrueProgressiveBlurChanged = { trueProgressiveBlur = it },
                        ),
                        onBack = { route = SharedHostRoute.SHELL },
                    )

                    SharedHostRoute.STYLE_SETTINGS -> StyleSettingsContent(
                        style = scheduleStyle,
                        savedWallpaperDim = 0f,
                        savedWallpaperBlur = 0f,
                        wallpaperBitmap = null,
                        showWallpaperSection = false,
                        actions = StyleSettingsContentActions(
                            onUpdateSectionHeight = { scheduleStyle = scheduleStyle.copy(sectionHeight = it.dp) },
                            onUpdateCornerRadius = { scheduleStyle = scheduleStyle.copy(courseBlockCornerRadius = it.dp) },
                            onUpdateAlpha = { scheduleStyle = scheduleStyle.copy(courseBlockAlpha = it) },
                            onUpdateFontScale = { scheduleStyle = scheduleStyle.copy(fontScale = it) },
                            onUpdateHideGridLines = { scheduleStyle = scheduleStyle.copy(hideGridLines = it) },
                            onUpdateHideSectionTime = { scheduleStyle = scheduleStyle.copy(hideSectionTime = it) },
                            onUpdateHideDateUnderDay = { scheduleStyle = scheduleStyle.copy(hideDateUnderDay = it) },
                            onUpdateHideLocation = { scheduleStyle = scheduleStyle.copy(hideLocation = it) },
                            onUpdateHideTeacher = { scheduleStyle = scheduleStyle.copy(hideTeacher = it) },
                            onUpdateTextAlignCenterHorizontal = {
                                scheduleStyle = scheduleStyle.copy(textAlignCenterHorizontal = it)
                            },
                            onResetStyleSettings = { scheduleStyle = ScheduleGridStyleComposed.DEFAULT },
                        ),
                        onBack = { route = SharedHostRoute.SHELL },
                    )

                    SharedHostRoute.MORE_OPTIONS -> MoreOptionsContent(
                        state = MoreOptionsContentState(
                            versionName = hostInfo.versionName,
                            versionCode = hostInfo.versionCode,
                            platformFooterLabel = hostInfo.platformLabel,
                            diagnosticsText = "南信拾光 · ${hostInfo.platformLabel} v${hostInfo.versionName} (${hostInfo.versionCode})",
                            showUpdateSection = false,
                            showReplayOnboarding = false,
                            showSystemDiagnostics = false,
                            showOpenSourceLicenses = false,
                        ),
                        actions = MoreOptionsContentActions(),
                        onBack = { route = SharedHostRoute.SHELL },
                    )
                }
            }
        }
    }
}

@Composable
private fun SharedMainTabShell(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    darkTheme: Boolean,
    themeMode: SharedThemeMode,
    scheduleStyle: ScheduleGridStyleComposed,
    showWeekends: Boolean,
    showNonCurrentWeek: Boolean,
    showExamsInSchedule: Boolean,
    startScreen: SharedStartScreen,
    weatherState: CampusWeatherState,
    expressParcels: List<ExpressParcel>,
    upcomingExams: List<UpcomingExamBrief>,
    onRefreshWeather: () -> Unit,
    onEnsureRadarLoaded: () -> Unit,
    onFetchRadarTileBytes: suspend (String) -> ByteArray?,
    onMarkExpressPickedUp: (String) -> Unit,
    onToggleDark: (Boolean) -> Unit,
    onShowWeekendsChanged: (Boolean) -> Unit,
    onShowNonCurrentWeekChanged: (Boolean) -> Unit,
    onShowExamsInScheduleChanged: (Boolean) -> Unit,
    onStartScreenChanged: (SharedStartScreen) -> Unit,
    onNavigateSubRoute: (SharedHostRoute) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pageSwitchState = rememberPageSwitchState(initialPage = selectedTab, pageCount = 4)
    var todayReselect by remember { mutableIntStateOf(0) }
    var serviceReselect by remember { mutableIntStateOf(0) }
    var settingsReselect by remember { mutableIntStateOf(0) }
    var serviceEditMode by remember { mutableStateOf(false) }

    LaunchedEffect(selectedTab) {
        if (pageSwitchState.currentPage != selectedTab) {
            pageSwitchState.animateTo(selectedTab)
        }
    }

    val navItems = listOf(
        BottomBarItem(icon = NexioIcons.ListView, label = stringResource(Res.string.nav_today_schedule)),
        BottomBarItem(icon = NexioIcons.Home, label = stringResource(Res.string.nav_course_schedule)),
        BottomBarItem(icon = NexioIcons.GridView, label = stringResource(Res.string.nav_service)),
        BottomBarItem(icon = NexioIcons.Settings, label = stringResource(Res.string.nav_settings)),
    )

    val surfaceColor = NexioTheme.colorScheme.surface
    val surfaceBackdrop = rememberLayerBackdrop()
    val todayBackdrop = rememberLayerBackdrop()
    val scheduleBackdrop = rememberLayerBackdrop()
    val serviceBackdrop = rememberLayerBackdrop()
    val settingsBackdrop = rememberLayerBackdrop()
    val bottomBarSampleBackdrop = rememberLayerBackdrop()
    val mainContentBackdrop = rememberCombinedBackdrop(
        surfaceBackdrop,
        todayBackdrop,
        scheduleBackdrop,
        serviceBackdrop,
        settingsBackdrop,
    )
    val overlayGlassBackdrop = rememberCombinedBackdrop(mainContentBackdrop, bottomBarSampleBackdrop)

    val todayDate = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date }
    val mondayDate = remember(todayDate) {
        todayDate.minus(todayDate.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
    }
    var pagerMonday by remember { mutableStateOf(mondayDate) }
    val semesterStart = remember(mondayDate) { mondayDate.minus(49, DateTimeUnit.DAY) }

    val timeSlots = remember {
        listOf(
            ScheduleTimeSlotModel(1, "08:00", "08:45"),
            ScheduleTimeSlotModel(2, "08:55", "09:40"),
            ScheduleTimeSlotModel(3, "10:10", "10:55"),
            ScheduleTimeSlotModel(4, "11:05", "11:50"),
            ScheduleTimeSlotModel(5, "13:45", "14:30"),
            ScheduleTimeSlotModel(6, "14:40", "15:25"),
            ScheduleTimeSlotModel(7, "15:55", "16:40"),
            ScheduleTimeSlotModel(8, "16:50", "17:35"),
        )
    }
    val sampleCourses = remember {
        listOf(
            ScheduleCourseItem("c1", "大气物理学", "张教授", "气象楼 302", 1, 1, 2, colorInt = 0, weeks = (1..16).toList()),
            ScheduleCourseItem("c2", "数值天气预报", "王教授", "学科一号楼 S308", 2, 1, 2, colorInt = 2, weeks = (1..16).toList()),
            ScheduleCourseItem("c3", "气象卫星遥感", "赵老师", "气象楼 410", 3, 3, 4, colorInt = 4, weeks = (1..16).toList()),
        )
    }
    val mergedWeek = remember(sampleCourses, timeSlots) {
        mergeScheduleCourseItems(courses = sampleCourses, timeSlots = timeSlots, currentWeek = 8)
    }
    val todayCourses = remember(sampleCourses, todayDate, timeSlots) {
        val day = todayDate.dayOfWeek.isoDayNumber
        val matched = sampleCourses.filter { it.day == day }.ifEmpty { sampleCourses.take(2) }
        matched.map { c ->
            TodayCourseItem(
                course = c,
                startTime = timeSlots.firstOrNull { it.number == c.startSection }?.startTime,
                endTime = timeSlots.firstOrNull { it.number == c.endSection }?.endTime,
            )
        }
    }

    var layoutItems by remember { mutableStateOf(ServiceLayoutConfig.defaultItems()) }
    var lastAddedCardEvent by remember { mutableStateOf<Pair<String, Long>?>(null) }

    val nowBrief = remember(todayCourses, weatherState.snapshot, expressParcels) {
        val nowLocal = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        ServiceNowBriefEngine.compute(
            NowBriefInput(
                nowMinuteOfDay = nowLocal.hour * 60 + nowLocal.minute,
                todayCourses = todayCourses.map { tc ->
                    NowCourseSlot(
                        name = tc.course.name,
                        location = tc.course.position,
                        startMinuteOfDay = 8 * 60,
                        endMinuteOfDay = 9 * 60 + 40,
                        startTimeText = tc.startTime ?: "08:00",
                        endTimeText = tc.endTime ?: "09:40",
                    )
                },
                tomorrowCourses = emptyList(),
                weather = weatherState.snapshot,
                pendingParcels = expressParcels.filter { !it.isPickedUp },
                sevenMaRiding = false,
                sevenMaRidingCar = null,
                sevenMaUnpaidAmount = null,
                electricityBalance = null,
            ),
        )
    }

    val renderData = ServiceBentoRenderData(
        portalBound = false,
        cardSummary = null,
        electricityConfigured = false,
        electricityBalance = null,
        electricityRoomLabel = null,
        academicSummary = null,
        upcomingExams = upcomingExams,
        puAuthState = PocketUniAuthState.LoggedOut,
        puCreditSummary = null,
        sevenMaAuthState = SevenMaAuthState.LoggedOut,
        sevenMaOverviewState = SevenMaOverviewState(),
        pendingExpressParcels = expressParcels.filter { !it.isPickedUp },
        weatherState = weatherState,
        nowBrief = nowBrief,
        bulletinItems = emptyList(),
        bulletinReadIds = emptySet(),
        bulletinLoading = false,
        bulletinError = null,
        bulletinHasSubscription = false,
    )

    CompositionLocalProvider(
        LocalOverlayDialogBackdrop provides if (NexioMaterial.isNone()) null else overlayGlassBackdrop,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = surfaceColor,
            popupHost = { NexioPopupHost() },
            bottomBar = {
                Box(
                    modifier = if (NexioMaterial.isNone()) {
                        Modifier
                    } else {
                        Modifier.layerBackdrop(
                            backdrop = bottomBarSampleBackdrop,
                            recordKey = Pair(selectedTab, surfaceColor.value),
                        )
                    },
                ) {
                    AppBottomBar(
                        items = navItems,
                        selectedTab = selectedTab,
                        onTabSelected = { index ->
                            if (index == selectedTab) {
                                if (index == 0) todayReselect++
                                if (index == 2) serviceReselect++
                                if (index == 3) settingsReselect++
                            } else {
                                serviceEditMode = false
                                onSelectTab(index)
                                scope.launch { pageSwitchState.animateTo(index) }
                            }
                        },
                        liquidGlassBackdrop = mainContentBackdrop,
                    )
                }
            },
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(surfaceColor)
                        .then(
                            if (NexioMaterial.isNone()) {
                                Modifier
                            } else {
                                Modifier.layerBackdrop(
                                    backdrop = surfaceBackdrop,
                                    recordKey = surfaceColor.value,
                                )
                            },
                        ),
                )

                HorizontalPageSwitch(
                    pageCount = 4,
                    state = pageSwitchState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    when (page) {
                        0 -> TodayScheduleContent(
                            uiState = TodayScheduleUiState.Success(
                                courses = todayCourses,
                                weekIndex = 8,
                                today = todayDate,
                                status = TodayStatus.Normal,
                                startDate = semesterStart,
                                totalWeeks = 20,
                                firstDayOfWeek = DayOfWeek.MONDAY.isoDayNumber,
                            ),
                            courseColorMaps = DEFAULT_SCHEDULE_COLOR_MAPS,
                            dailyQuote = DailyQuote("明德格物，立己达人。", "——《南信大校训》"),
                            nextSoonExam = null,
                            contentBackdrop = todayBackdrop,
                            tabReselectTrigger = todayReselect,
                            actions = TodayScheduleActions(
                                onOpenStyleSettings = { onNavigateSubRoute(SharedHostRoute.STYLE_SETTINGS) },
                                onOpenExamSchedule = { onNavigateSubRoute(SharedHostRoute.EXAM) },
                            ),
                        )

                        1 -> WeeklyScheduleContent(
                            uiState = WeeklyScheduleContentState(
                                style = scheduleStyle,
                                showWeekends = showWeekends,
                                totalWeeks = 20,
                                timeSlots = timeSlots,
                                courseCache = mapOf(pagerMonday.toString() to mergedWeek),
                                currentMergedCourses = mergedWeek,
                                isSemesterSet = true,
                                semesterStartDate = semesterStart,
                                firstDayOfWeek = DayOfWeek.MONDAY.isoDayNumber,
                                currentWeekNumber = 8,
                                pagerMondayDate = pagerMonday,
                                currentSectionIndex = 1,
                            ),
                            contentBackdrop = scheduleBackdrop,
                            actions = WeeklyScheduleActions(
                                onUpdatePagerDate = { pagerMonday = it },
                                onOpenStyleSettings = { onNavigateSubRoute(SharedHostRoute.STYLE_SETTINGS) },
                                onOpenExamSchedule = { onNavigateSubRoute(SharedHostRoute.EXAM) },
                            ),
                        )

                        2 -> ServiceContent(
                            layoutItems = layoutItems,
                            renderData = renderData,
                            lastAddedCardEvent = lastAddedCardEvent,
                            contentBackdrop = serviceBackdrop,
                            isEditMode = serviceEditMode,
                            onEditModeChange = { serviceEditMode = it },
                            isTabActive = selectedTab == 2,
                            reselectCounter = serviceReselect,
                            idleEndAction = { backdropAlpha, shadowAlpha, backdrop ->
                                IconButton(
                                    onClick = { onToggleDark(!darkTheme) },
                                    backdrop = backdrop,
                                    icon = vectorResource(Res.drawable.wb_sunny_24px),
                                    contentDescription = "切换深浅色模式",
                                    backdropAlpha = backdropAlpha,
                                    shadowAlpha = shadowAlpha,
                                )
                            },
                            actions = ServiceHubActions(
                                onNavigate = { target ->
                                    when (target) {
                                        ServiceHubTarget.ExamSchedule -> onNavigateSubRoute(SharedHostRoute.EXAM)
                                        ServiceHubTarget.ExpressDelivery -> onNavigateSubRoute(SharedHostRoute.EXPRESS)
                                        is ServiceHubTarget.Bulletin -> onNavigateSubRoute(SharedHostRoute.BULLETIN)
                                        ServiceHubTarget.TodaySchedule -> onSelectTab(0)
                                        ServiceHubTarget.ServiceHome -> onSelectTab(2)
                                        else -> ToastManager.show("该校园服务需在宿主接入统一门户会话后启用")
                                    }
                                },
                                onBulletinItemClick = { onNavigateSubRoute(SharedHostRoute.BULLETIN) },
                                onBulletinRetry = { ToastManager.show("已刷新校园公告") },
                                onMarkExpressPickedUp = onMarkExpressPickedUp,
                                onRefreshWeather = onRefreshWeather,
                                onEnsureWeatherRadarLoaded = onEnsureRadarLoaded,
                                onFetchRadarTileBytes = onFetchRadarTileBytes,
                                onConsumeLastAddedCardEvent = { lastAddedCardEvent = null },
                                onSaveLayoutOrder = { layoutItems = it },
                                onResizeLayoutItem = { id, span ->
                                    layoutItems = layoutItems.map {
                                        if (it.id == id) it.copy(span = it.type.normalizeSpan(span)) else it
                                    }
                                },
                                onRemoveLayoutItem = { id ->
                                    layoutItems = layoutItems.filterNot { it.id == id }
                                },
                                onAddFunctionalCard = { type, span ->
                                    val newItem = ServiceLayoutItem(type.name, type, type.normalizeSpan(span))
                                    layoutItems = layoutItems.filterNot { it.type == type } + newItem
                                    lastAddedCardEvent = newItem.id to currentTimeMillis()
                                },
                                onAddSectionHeader = { presetKey, customTitle ->
                                    val newItem = ServiceLayoutItem(
                                        id = "section_${presetKey ?: currentTimeMillis()}",
                                        type = ServiceCardType.SECTION_HEADER,
                                        span = ServiceCardSpan.FOUR_BY_ONE,
                                        sectionPresetKey = presetKey,
                                        customTitle = customTitle,
                                    )
                                    layoutItems = layoutItems + newItem
                                    lastAddedCardEvent = newItem.id to currentTimeMillis()
                                },
                                onRenameSectionHeader = { id, newTitle ->
                                    layoutItems = layoutItems.map {
                                        if (it.id == id) it.copy(customTitle = newTitle) else it
                                    }
                                },
                                onApplyLayoutPreset = { preset ->
                                    layoutItems = ServiceLayoutConfig.presetItems(preset)
                                },
                                onExportLayoutShareCode = { ServiceLayoutCodec.encode(layoutItems) },
                                onImportLayoutShareCode = { raw, cb ->
                                    val decoded = ServiceLayoutCodec.decode(raw)
                                    if (decoded != null) {
                                        layoutItems = decoded
                                        cb(true)
                                    } else {
                                        cb(false)
                                    }
                                },
                                onResetLayoutToDefault = {
                                    layoutItems = ServiceLayoutConfig.defaultItems()
                                },
                            ),
                        )

                        else -> SettingsContent(
                            uiState = SettingsContentUiState(
                                dailyAutoSyncSchedule = false,
                                showWeekends = showWeekends,
                                showNonCurrentWeekCourses = showNonCurrentWeek,
                                showExamsInSchedule = showExamsInSchedule,
                                themeMode = themeMode,
                                startScreen = startScreen,
                                showCourseTableConversionEntry = false,
                                showReminderEntry = false,
                                showWidgetEntry = false,
                                showLanguageSelector = false,
                            ),
                            contentBackdrop = settingsBackdrop,
                            reselectCounter = settingsReselect,
                            actions = SettingsContentActions(
                                onOpenStyleSettings = { onNavigateSubRoute(SharedHostRoute.STYLE_SETTINGS) },
                                onShowWeekendsChanged = onShowWeekendsChanged,
                                onShowNonCurrentWeekChanged = onShowNonCurrentWeekChanged,
                                onShowExamsInScheduleChanged = onShowExamsInScheduleChanged,
                                onOpenThemeSettings = { onNavigateSubRoute(SharedHostRoute.THEME_SETTINGS) },
                                onStartScreenChanged = onStartScreenChanged,
                                onOpenMoreOptions = { onNavigateSubRoute(SharedHostRoute.MORE_OPTIONS) },
                            ),
                        )
                    }
                }
            }
        }
    }
}
