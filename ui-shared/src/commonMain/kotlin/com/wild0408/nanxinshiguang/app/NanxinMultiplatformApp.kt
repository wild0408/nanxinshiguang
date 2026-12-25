package com.wild0408.nanxinshiguang.app

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.motion.LiveMirroredMorphBackdrop
import com.haooz.nexioui.motion.LocalMorphSourceExclusions
import com.haooz.nexioui.motion.MorphOverlayPage
import com.haooz.nexioui.motion.TransitionLayerSnapshot
import com.haooz.nexioui.motion.rememberMorphSourceExclusions
import com.haooz.nexioui.motion.rememberMorphTransition
import com.haooz.nexioui.navstack.NavStackDirection
import com.haooz.nexioui.navstack.NexioNavStack
import com.haooz.nexioui.navstack.rememberNavTransitionState
import com.haooz.nexioui.navstack.skipDrawWhen
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.window.ScreenCornerRadiiPx
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.ScheduledCourseReminder
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.SYSTEM
import com.wild0408.nanxinshiguang.core.ui.theme.NanxinBaseTheme
import com.wild0408.nanxinshiguang.feature.booking.ui.LiveBooking
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressActions
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContent
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContentUiState
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingReleaseConfig
import com.wild0408.nanxinshiguang.feature.onboarding.ui.SharedOnboardingHost
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.LivePocketUni
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalLoginOutcome
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialImportResult
import com.wild0408.nanxinshiguang.feature.portal.data.resolvedAccountId
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalAccountContent
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalBindSheet
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalQrScanSheet
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedVerifyBadgeState
import com.wild0408.nanxinshiguang.feature.schedule.data.AcademicChangeItem
import com.wild0408.nanxinshiguang.feature.schedule.data.AcademicDataChangeDetector
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseReminderPlanner
import com.wild0408.nanxinshiguang.feature.schedule.data.DEFAULT_SCHEDULE_COLOR_MAPS
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuote
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleExamDateUtils
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed
import com.wild0408.nanxinshiguang.feature.settings.data.MultiplatformAppPrefs
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseSheetContent
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupContent
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupContentUiState
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupTestStatus
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseInstanceListContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseInstanceSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseNameListContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseNameSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseTableConversionContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseTableSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.ManageCourseTablesContent
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.OpenSourceLicensesContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedCourseScheme
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedNotificationSettingsActions
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedNotificationSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedNotificationSettingsState
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedSystemDiagnostics
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.SystemDiagnosticsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsActions
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsUiState
import com.wild0408.nanxinshiguang.feature.sevenma.ui.LiveSevenMa
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * 宿主元数据：供 iOS / 鸿蒙 / 桌面端共享入口展示平台标识与版本号。
 */
@Immutable
data class MultiplatformHostInfo(
    val platformLabel: String,
    val versionName: String = "2.18.0",
    val versionCode: Int = 36,
)

/** 正在通过 [MorphOverlayPage] 从服务页 Bento 卡片形变展开的页面记录。 */
private data class MorphRouteEntry(
    val route: SharedRoute,
    val sourceId: String,
    val cardRect: Rect,
    val snapshot: TransitionLayerSnapshot? = null,
)

private fun MultiplatformAppPrefs.toThemeMode(): SharedThemeMode =
    SharedThemeMode.entries.firstOrNull { it.name == themeModeName } ?: SharedThemeMode.LIGHT

private fun MultiplatformAppPrefs.toMaterialLevel(): NexioMaterialLevel =
    NexioMaterialLevel.entries.firstOrNull { it.name == materialLevelName } ?: NexioMaterialLevel.Liquid

private fun MultiplatformAppPrefs.toStartScreen(): SharedStartScreen =
    SharedStartScreen.entries.firstOrNull { it.name == startScreenName } ?: SharedStartScreen.COURSE_SCHEDULE

private fun MultiplatformAppPrefs.toScheduleStyle(): ScheduleGridStyleComposed =
    ScheduleGridStyleComposed.DEFAULT.copy(
        sectionHeight = sectionHeightDp.dp,
        courseBlockCornerRadius = courseCornerRadiusDp.dp,
        courseBlockAlpha = courseBlockAlpha,
        fontScale = fontScale,
        hideGridLines = hideGridLines,
        hideSectionTime = hideSectionTime,
        hideDateUnderDay = hideDateUnderDay,
        hideLocation = hideLocation,
        hideTeacher = hideTeacher,
        textAlignCenterHorizontal = textAlignCenterHorizontal,
    )

/**
 * 跨平台统一根 Composable（供 iOS `MainViewController`、鸿蒙 `OhosMain` 及精简宿主直接挂载）：
 * - 注入 [PlatformUiHost] 与 [ToastManager]；
 * - 通过 [MultiplatformRuntime] 接入真实跨平台磁盘持久化（外观设置、课表、Bento 布局、天气缓存、快递包裹、每日一言）；
 * - 完整承载 4 主 Tab（今日 / 课表 / 服务 / 设置）与核心共享二级页。
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun NanxinMultiplatformRoot(
    platformHost: PlatformUiHost,
    hostInfo: MultiplatformHostInfo,
    runtime: MultiplatformRuntime? = null,
) {
    val resolvedRuntime = runtime ?: remember { MultiplatformRuntime() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(platformHost) {
        ToastManager.install { message -> platformHost.showToast(message) }
    }
    LaunchedEffect(resolvedRuntime) {
        resolvedRuntime.warmLoad()
    }

    val prefs by resolvedRuntime.prefsRepository.state.collectAsState()
    val prefsLoaded by resolvedRuntime.prefsRepository.isLoaded.collectAsState()
    val scheduleState by resolvedRuntime.scheduleRepository.state.collectAsState()
    val layoutItems by resolvedRuntime.serviceLayoutRepository.items.collectAsState()
    val weatherState by resolvedRuntime.weatherRepository.state.collectAsState()
    val expressState by resolvedRuntime.expressRepository.state.collectAsState()
    val portalState by resolvedRuntime.portalCredentialRepository.state.collectAsState()
    val portalProfile by resolvedRuntime.portalCredentialRepository.profile.collectAsState()
    val portalOwner = (portalState as? PortalBindingState.Bound)?.bundle?.resolvedAccountId()

    // 门户凭据就绪/变更后立即触发校园 VPN 检查与建立，不等待天气等可能联网的预热项。
    LaunchedEffect(portalOwner) {
        val engine = resolvedRuntime.campusVpnEngine ?: return@LaunchedEffect
        if (portalOwner != null) {
            engine.onAppReady()
        } else {
            engine.reset()
        }
    }

    var showPortalBindSheet by remember { mutableStateOf(false) }
    var portalVerifying by remember { mutableStateOf(false) }
    var portalSyncingSchedule by remember { mutableStateOf(false) }
    var portalVerifyBadge by remember { mutableStateOf(SharedVerifyBadgeState.IDLE) }
    var portalVerifyDetail by remember { mutableStateOf<String?>(null) }
    var pendingImportKeyBytes by remember { mutableStateOf<ByteArray?>(null) }
    var showImportKeyPwdDialog by remember { mutableStateOf(false) }
    var onboardingReplay by remember { mutableStateOf(false) }
    var onboardingLoginContinuation by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showQrScanSheet by remember { mutableStateOf(false) }

    var showCourseSheet by remember { mutableStateOf(false) }
    var courseSheetToken by remember { mutableIntStateOf(0) }
    var editingOriginalCourseName by remember { mutableStateOf<String?>(null) }
    var draftCourseName by remember { mutableStateOf("") }
    var draftSchemes by remember { mutableStateOf(listOf<SharedCourseScheme>()) }

    val themeMode = prefs.toThemeMode()
    val materialLevel = prefs.toMaterialLevel()
    val startScreen = prefs.toStartScreen()
    val showOnboarding = prefsLoaded && OnboardingReleaseConfig.shouldShowOnboarding(
        hasCompletedLegacy = prefs.hasCompletedOnboarding,
        completedOnboardingVersion = prefs.completedOnboardingVersion,
        forceReplay = onboardingReplay,
    )
    val onboardingMode = OnboardingReleaseConfig.resolveMode(
        hasCompletedLegacy = prefs.hasCompletedOnboarding,
        completedOnboardingVersion = prefs.completedOnboardingVersion,
        forceReplay = onboardingReplay,
    )
    val scheduleStyle = prefs.toScheduleStyle()
    var wallpaperBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(prefs.wallpaperFileName) {
        val fileName = prefs.wallpaperFileName
        if (fileName.isBlank()) {
            wallpaperBitmap = null
        } else {
            wallpaperBitmap = withContext(resolvedRuntime.dispatchers.io) {
                runCatching {
                    val path = resolvedRuntime.filesDir / "wallpaper" / fileName
                    if (!FileSystem.SYSTEM.exists(path)) return@runCatching null
                    val bytes = FileSystem.SYSTEM.read(path) { readByteArray() }
                    decodeImageBitmap(bytes)
                }.getOrNull()
            }
        }
    }
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        SharedThemeMode.FOLLOW_SYSTEM -> systemDark
        SharedThemeMode.LIGHT -> false
        SharedThemeMode.DARK -> true
    }

    var subRoutes by remember { mutableStateOf(emptyList<SharedRoute>()) }
    var navDirection by remember { mutableStateOf(NavStackDirection.Push) }
    var lastPoppedRoute by remember { mutableStateOf<SharedRoute?>(null) }
    var morphEntry by remember { mutableStateOf<MorphRouteEntry?>(null) }
    var activeMorphClose by remember { mutableStateOf<(() -> Unit)?>(null) }
    val topRoute = subRoutes.lastOrNull() ?: morphEntry?.route ?: SharedRoute.Shell

    fun push(route: SharedRoute) {
        navDirection = NavStackDirection.Push
        lastPoppedRoute = null
        subRoutes = subRoutes + route
    }
    fun popRoute() {
        if (subRoutes.isNotEmpty()) {
            navDirection = NavStackDirection.Pop
            lastPoppedRoute = subRoutes.last()
            subRoutes = subRoutes.dropLast(1)
        } else if (morphEntry != null) {
            activeMorphClose?.invoke() ?: run { morphEntry = null }
        }
    }

    DisposableEffect(platformHost, resolvedRuntime) {
        val unsubscribe = platformHost.registerInboundSharedTextListener { sharedText ->
            scope.launch {
                resolvedRuntime.warmLoad()
                val result = resolvedRuntime.expressRepository.importFromSmsText(sharedText)
                if (topRoute != SharedRoute.Express) {
                    push(SharedRoute.Express)
                }
                when {
                    result.addedCount > 0 && result.duplicateCount > 0 ->
                        ToastManager.show("已从分享短信导入 ${result.addedCount} 条取件码（跳过 ${result.duplicateCount} 条重复）")
                    result.addedCount > 0 ->
                        ToastManager.show("已从分享短信导入 ${result.addedCount} 条取件码")
                    result.duplicateCount > 0 ->
                        ToastManager.show("分享短信中的取件码已在待取列表中")
                    else ->
                        ToastManager.show("未在分享文本中识别到取件码，可在快递页粘贴或手动添加")
                }
            }
        }
        onDispose { unsubscribe() }
    }

    BackHandler(
        enabled = showImportKeyPwdDialog ||
            showPortalBindSheet ||
            showQrScanSheet ||
            showCourseSheet ||
            subRoutes.isNotEmpty() ||
            morphEntry != null,
    ) {
        when {
            showImportKeyPwdDialog -> showImportKeyPwdDialog = false
            showPortalBindSheet -> showPortalBindSheet = false
            showQrScanSheet -> showQrScanSheet = false
            showCourseSheet -> showCourseSheet = false
            else -> popRoute()
        }
    }
    fun openCourseEditor(courseId: String?) {
        val totalWeeks = (scheduleState.activeTable?.totalWeeks ?: 20).coerceAtLeast(1)
        val target = courseId?.let { id -> scheduleState.activeCourses.firstOrNull { it.id == id } }
        if (target == null) {
            editingOriginalCourseName = null
            draftCourseName = ""
            draftSchemes = listOf(
                SharedCourseScheme(
                    id = "scheme_${randomUuidV4().take(8)}",
                    day = 1,
                    startSection = 1,
                    endSection = 2,
                    weeks = (1..totalWeeks).toSet(),
                ),
            )
        } else {
            editingOriginalCourseName = target.name
            draftCourseName = target.name
            val matched = scheduleState.activeCourses.filter { it.name == target.name }
            draftSchemes = matched.map { c ->
                val start = c.startSection ?: 1
                SharedCourseScheme(
                    id = c.id,
                    teacher = c.teacher,
                    position = c.position,
                    day = c.day,
                    startSection = start,
                    endSection = c.endSection ?: start,
                    weeks = c.weeks.toSet().ifEmpty { (1..totalWeeks).toSet() },
                    colorIndex = c.colorInt.coerceAtLeast(0),
                )
            }
        }
        courseSheetToken += 1
        showCourseSheet = true
    }

    val portalBound = portalState is PortalBindingState.Bound
    val supportsQrScan = platformHost.capabilities.supportsCameraQrScanner
    fun syncPortalSchedule(openPortalOnMissing: Boolean = true) {
        if (resolvedRuntime.portalCredentialRepository.state.value !is PortalBindingState.Bound) {
            ToastManager.show("请先绑定统一门户")
            if (openPortalOnMissing) push(SharedRoute.PortalAccount)
            return
        }
        if (portalSyncingSchedule) return
        scope.launch {
            portalSyncingSchedule = true
            resolvedRuntime.portalSession.fetchCurrentCourseSchedule()
                .onSuccess { synced ->
                    resolvedRuntime.scheduleRepository.importPortalSchedule(
                        semesterName = synced.semesterName,
                        semesterStartDateIso = synced.semesterStartDateIso,
                        totalWeeks = synced.totalWeeks,
                        timeSlots = synced.timeSlots,
                        courses = synced.courses,
                    )
                    ToastManager.show("已同步「${synced.semesterName}」共 ${synced.courses.size} 节课程")
                }
                .onFailure { err ->
                    ToastManager.show(friendlyErrorMessage(err, "同步教务课表失败"))
                }
            portalSyncingSchedule = false
        }
    }
    // 首屏必须跟随“启动主页”设置：今日课表 = Tab 0，周课表 = Tab 1。
    // 等本地设置加载完成后再决定首屏，避免先闪一下默认服务页。
    var activeTab by remember { mutableIntStateOf(-1) }
    LaunchedEffect(prefsLoaded, startScreen) {
        if (prefsLoaded && activeTab < 0) {
            activeTab = when (startScreen) {
                SharedStartScreen.TODAY_SCHEDULE -> 0
                SharedStartScreen.COURSE_SCHEDULE -> 1
            }
        }
    }
    val services = rememberCampusServices(
        resolvedRuntime,
        portalState,
        topRoute == SharedRoute.Shell && (activeTab == 2 || activeTab == 0),
        scheduleActive = topRoute == SharedRoute.Shell && activeTab == 1 && prefs.showExamsInSchedule,
    )
    val bindPortal: () -> Unit = { push(SharedRoute.PortalAccount) }
    var expressUiState by remember { mutableStateOf(ExpressContentUiState()) }

    val fallbackQuote = remember { DailyQuote("明德格物，立己达人。", "——《南信大校训》") }
    var dailyQuote by remember { mutableStateOf(fallbackQuote) }
    LaunchedEffect(resolvedRuntime) {
        resolvedRuntime.dailyQuoteRepository.current()?.let { dailyQuote = it }
    }

    // 每日打开应用自动静默同步课表、考试与成绩，有新增或变动时发送系统本地通知（iOS / 鸿蒙 / 桌面统一）
    var dailyAutoSyncRunning by remember { mutableStateOf(false) }
    LaunchedEffect(prefsLoaded, prefs.dailyAutoSyncSchedule, portalBound) {
        if (!prefsLoaded || !prefs.dailyAutoSyncSchedule || !portalBound || dailyAutoSyncRunning) {
            return@LaunchedEffect
        }
        val todayIso = Instant.fromEpochMilliseconds(currentTimeMillis())
            .toLocalDateTime(TimeZone.currentSystemDefault())
            .date
            .toString()
        if (prefs.lastScheduleAutoSyncDate == todayIso) return@LaunchedEffect

        dailyAutoSyncRunning = true
        try {
            kotlinx.coroutines.delay(1500L)
            val changes = mutableListOf<AcademicChangeItem>()
            var anySucceeded = false

            val prevCourses = resolvedRuntime.scheduleRepository.state.value.activeCourses
            resolvedRuntime.portalSession.fetchCurrentCourseSchedule()
                .onSuccess { synced ->
                    if (synced.courses.isNotEmpty()) {
                        resolvedRuntime.scheduleRepository.importPortalSchedule(
                            semesterName = synced.semesterName,
                            semesterStartDateIso = synced.semesterStartDateIso,
                            totalWeeks = synced.totalWeeks,
                            timeSlots = synced.timeSlots,
                            courses = synced.courses,
                        )
                        anySucceeded = true
                        AcademicDataChangeDetector.diffSchedule(
                            previous = prevCourses,
                            incoming = synced.courses,
                        )?.let { changes += it }
                    }
                }

            runCatching {
                val (examOk, examChange) = services.syncExamsForDiff()
                if (examOk) anySucceeded = true
                if (examChange != null) changes += examChange
            }

            runCatching {
                val (gradeOk, gradeChange) = services.syncGradesForDiff()
                if (gradeOk) anySucceeded = true
                if (gradeChange != null) changes += gradeChange
            }

            if (anySucceeded) {
                resolvedRuntime.prefsRepository.update {
                    it.copy(lastScheduleAutoSyncDate = todayIso)
                }
            }

            AcademicDataChangeDetector.buildNotification(changes)?.let { notice ->
                platformHost.sendLocalNotification(notice.title, notice.body)
                ToastManager.show("${notice.title}：${notice.body}")
            }
        } finally {
            dailyAutoSyncRunning = false
        }
    }

    val bulletinSubscription by resolvedRuntime.bulletinRepository.subscription.collectAsState()
    var scheduledReminderCount by remember { mutableStateOf(0) }
    LaunchedEffect(
        prefs.reminderEnabled,
        prefs.remindBeforeMinutes,
        prefs.skippedDates,
        prefs.showExamsInSchedule,
        scheduleState.activeTable,
        scheduleState.activeCourses,
        scheduleState.timeSlots,
        services.exams.snapshot,
    ) {
        if (!prefs.reminderEnabled || !platformHost.capabilities.supportsLocalNotifications) {
            platformHost.cancelCourseReminders()
            scheduledReminderCount = 0
        } else {
            val startDate = scheduleState.activeTable?.semesterStartDateIso
                ?.takeIf { it.isNotBlank() }
                ?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
            val timeSlots = scheduleState.timeSlots
            val baseCourses = scheduleState.activeCourses
            val examCourses = if (prefs.showExamsInSchedule && startDate != null) {
                services.exams.snapshot?.exams.orEmpty().mapNotNull { exam ->
                    val examDate = ScheduleExamDateUtils.parseExamDate(exam) ?: return@mapNotNull null
                    val diff = (examDate.toEpochDays() - startDate.toEpochDays()).toInt()
                    if (diff < 0) return@mapNotNull null
                    ScheduleExamDateUtils.toVirtualScheduleCourseItem(exam, weekNumber = diff / 7 + 1)
                }
            } else {
                emptyList()
            }
            val nowMs = currentTimeMillis()
            val todayDate = Instant.fromEpochMilliseconds(nowMs)
                .toLocalDateTime(TimeZone.currentSystemDefault()).date
            val planned = CourseReminderPlanner.planUpcoming(
                courses = baseCourses + examCourses,
                timeSlots = timeSlots,
                semesterStartDate = startDate,
                today = todayDate,
                nowEpochMillis = nowMs,
                remindBeforeMinutes = prefs.remindBeforeMinutes,
                skippedDates = prefs.skippedDates,
            )
            scheduledReminderCount = planned.size
            platformHost.scheduleCourseReminders(
                planned.map {
                    ScheduledCourseReminder(
                        id = it.id,
                        title = it.title,
                        body = it.body,
                        triggerEpochMillis = it.triggerEpochMillis,
                    )
                },
            )
        }
    }

    val morphExclusions = rememberMorphSourceExclusions()
    val mainTransition = rememberNavTransitionState(initialValue = 0f)
    var rootWidthPx by remember { mutableFloatStateOf(0f) }
    var rootHeightPx by remember { mutableFloatStateOf(0f) }

    CompositionLocalProvider(
        LocalPlatformUiHost provides platformHost,
        LocalMorphSourceExclusions provides morphExclusions,
    ) {
        NanxinBaseTheme(
            darkTheme = darkTheme,
            materialLevel = materialLevel,
            trueProgressiveBlur = prefs.trueProgressiveBlur,
        ) {
            val activeMorph = morphEntry
            val cardRect = activeMorph?.cardRect ?: Rect(0f, 0f, rootWidthPx.coerceAtLeast(1f), rootHeightPx.coerceAtLeast(1f))
            val morph = rememberMorphTransition(
                cardLeft = cardRect.left,
                cardTop = cardRect.top,
                cardWidth = cardRect.width.coerceAtLeast(1f),
                cardHeight = cardRect.height.coerceAtLeast(1f),
                screenWidth = rootWidthPx.coerceAtLeast(1f),
                screenHeight = rootHeightPx.coerceAtLeast(1f),
                screenCornerRadius = ScreenCornerRadiiPx.Zero,
                startCornerRadiusDp = 22f,
                onBackStart = {},
                onBack = { morphEntry = null },
                backEnabled = activeMorph != null && subRoutes.isEmpty(),
                autoStart = activeMorph != null,
                speed = 0.72f,
                sourceIds = activeMorph?.let { setOf<Any>(it.sourceId) } ?: emptySet(),
            )
            activeMorphClose = { morph.close() }

            @Composable
            fun renderSubRoute(entry: SharedRoute) {
                when (entry) {
                    SharedRoute.Shell -> Unit

                    SharedRoute.PortalAccount -> SharedPortalAccountContent(
                        portalState = portalState,
                        profile = portalProfile,
                        verifying = portalVerifying,
                        syncingSchedule = portalSyncingSchedule,
                        verifyBadge = portalVerifyBadge,
                        verifyDetail = portalVerifyDetail,
                        supportsKeyFileTransfer = platformHost.capabilities.supportsKeyFileTransfer,
                        onVerifyPasskey = {
                            scope.launch {
                                portalVerifying = true
                                portalVerifyDetail = null
                                when (val res = resolvedRuntime.portalSession.verifyCredential()) {
                                    is KtorPortalLoginOutcome.Success -> {
                                        portalVerifyBadge = SharedVerifyBadgeState.VERIFIED
                                        val prof = resolvedRuntime.portalSession.fetchUserProfile(force = false)
                                        portalVerifyDetail = if (prof.isSuccess) {
                                            "免密登录状态正常，已同步最新校园身份资料"
                                        } else {
                                            "通行密钥验证通过"
                                        }
                                    }
                                    is KtorPortalLoginOutcome.CredentialInvalid -> {
                                        portalVerifyBadge = SharedVerifyBadgeState.INVALID
                                        portalVerifyDetail = res.message
                                    }
                                    is KtorPortalLoginOutcome.NetworkError -> {
                                        portalVerifyBadge = SharedVerifyBadgeState.NETWORK_ERROR
                                        portalVerifyDetail = res.message
                                    }
                                    is KtorPortalLoginOutcome.MultiFactorRequired -> {
                                        portalVerifyBadge = SharedVerifyBadgeState.INVALID
                                        portalVerifyDetail = res.message
                                    }
                                    is KtorPortalLoginOutcome.Error -> {
                                        portalVerifyBadge = SharedVerifyBadgeState.INVALID
                                        portalVerifyDetail = res.message
                                    }
                                }
                                portalVerifying = false
                            }
                        },
                        onOpenBind = { showPortalBindSheet = true },
                        onExportKeyWithPassword = { pwd ->
                            val bound = portalState as? PortalBindingState.Bound
                            if (bound == null) {
                                ToastManager.show("尚未绑定统一门户")
                            } else {
                                val bytes = resolvedRuntime.portalCredentialTransfer
                                    .export(bound.bundle, portalProfile, pwd)
                                if (bytes == null) {
                                    ToastManager.show("导出密钥失败")
                                } else {
                                    val started = platformHost.saveFileBytes(
                                        suggestedFileName = resolvedRuntime.portalCredentialTransfer.defaultFileName(),
                                        bytes = bytes,
                                    ) { ok ->
                                        ToastManager.show(if (ok) "加密密钥已导出" else "导出已取消或失败")
                                    }
                                    if (!started) {
                                        ToastManager.show("当前平台暂不支持文件导出")
                                    }
                                }
                            }
                        },
                        onImportKeyFile = {
                            val started = platformHost.pickFileBytes { bytes ->
                                if (bytes != null) {
                                    pendingImportKeyBytes = bytes
                                    showImportKeyPwdDialog = true
                                }
                            }
                            if (!started) {
                                ToastManager.show("当前平台暂不支持文件导入")
                            }
                        },
                        onSyncScheduleFromPortal = { syncPortalSchedule(openPortalOnMissing = false) },
                        onUnbind = {
                            scope.launch {
                                resolvedRuntime.portalSession.clear()
                                resolvedRuntime.portalCredentialRepository.clear()
                                portalVerifyBadge = SharedVerifyBadgeState.IDLE
                                portalVerifyDetail = null
                                ToastManager.show("已解除统一门户绑定")
                            }
                        },
                        portalSessionProvider = { resolvedRuntime.portalSession },
                        onQrLoginConfirmed = {
                            ToastManager.show("已确认电脑端统一身份认证登录")
                        },
                        onBack = { popRoute() },
                    )

                    is SharedRoute.CampusMap -> LiveCampusMap(
                        runtime = resolvedRuntime,
                        initialQuery = entry.initialQuery,
                        onOpenBus = { push(SharedRoute.Bus) },
                        onOpenClassroom = { push(SharedRoute.Classroom) },
                        onOpenSevenMa = { push(SharedRoute.SevenMa()) },
                        onBack = { popRoute() },
                    )
                    SharedRoute.Bus -> LiveBusMap(
                        runtime = resolvedRuntime,
                        onBack = { popRoute() },
                    )
                    SharedRoute.Exam -> LiveExams(services, bindPortal, { popRoute() })
                    SharedRoute.Classroom -> LiveClassrooms(services, bindPortal, { popRoute() })
                    SharedRoute.Library -> LiveLibrary(services, bindPortal, { popRoute() })
                    SharedRoute.Electricity -> LiveDorm(services, bindPortal, { popRoute() })
                    SharedRoute.Grade -> LiveGrades(services, bindPortal, { popRoute() })
                    SharedRoute.CampusCard -> LiveCard(services, bindPortal, { popRoute() })
                    SharedRoute.PocketUni -> LivePocketUni(resolvedRuntime, { popRoute() })
                    SharedRoute.Booking -> LiveBooking(resolvedRuntime, services.bound, bindPortal, { popRoute() })
                    SharedRoute.Express -> ExpressContent(
                        expressState = expressState,
                        uiState = expressUiState,
                        actions = ExpressActions(
                            onBack = { popRoute() },
                            onSelectTab = { tab ->
                                expressUiState = expressUiState.copy(selectedTab = tab, selectedStation = null)
                            },
                            onSelectStation = { station ->
                                expressUiState = expressUiState.copy(selectedStation = station)
                            },
                            onImportSmsText = { raw, onDone ->
                                scope.launch {
                                    val result = resolvedRuntime.expressRepository.importFromSmsText(raw)
                                    if (result.matchedCount == 0) {
                                        ToastManager.show("未识别到取件码")
                                        onDone(false)
                                    } else {
                                        ToastManager.show("已导入 ${result.addedCount} 件（重复 ${result.duplicateCount} 件）")
                                        onDone(true)
                                    }
                                }
                            },
                            onAddManualParcel = { code, station, carrier, onDone ->
                                scope.launch {
                                    val added = resolvedRuntime.expressRepository.addManualParcel(code, station, carrier)
                                    onDone(added != null)
                                }
                            },
                            onUpdateParcel = { id, code, station, carrier ->
                                scope.launch {
                                    resolvedRuntime.expressRepository.updateParcel(id, code, station, carrier)
                                }
                            },
                            onTogglePickedUp = { target ->
                                scope.launch { resolvedRuntime.expressRepository.togglePickedUp(target.id) }
                            },
                            onMarkStationPickedUp = { station ->
                                scope.launch { resolvedRuntime.expressRepository.markStationPickedUp(station) }
                            },
                            onDeleteParcel = { id ->
                                scope.launch { resolvedRuntime.expressRepository.deleteParcel(id) }
                            },
                            onClearPickedUp = {
                                scope.launch { resolvedRuntime.expressRepository.clearPickedUp() }
                            },
                            onOpenCampusMap = { push(SharedRoute.CampusMap(it)) },
                        ),
                    )

                    SharedRoute.Bulletin -> LiveBulletin(
                        services = services,
                        back = { popRoute() },
                        onOpenArticle = { item -> push(SharedRoute.BulletinDetail(item)) },
                    )
                    is SharedRoute.BulletinDetail -> LiveBulletinDetail(
                        services = services,
                        item = entry.item,
                        onBack = { popRoute() },
                    )
                    is SharedRoute.SevenMa -> LiveSevenMa(
                        runtime = resolvedRuntime,
                        onBack = { popRoute() },
                        autoOpenScan = entry.autoOpenScan,
                    )
                    SharedRoute.ThemeSettings -> ThemeSettingsContent(
                        uiState = ThemeSettingsUiState(
                            themeMode = themeMode,
                            materialLevel = materialLevel,
                            trueProgressiveBlur = prefs.trueProgressiveBlur,
                            showInteractionSection = false,
                        ),
                        actions = ThemeSettingsActions(
                            onThemeModeChanged = { mode ->
                                scope.launch {
                                    resolvedRuntime.prefsRepository.update { it.copy(themeModeName = mode.name) }
                                }
                            },
                            onMaterialLevelChanged = { level ->
                                scope.launch {
                                    resolvedRuntime.prefsRepository.update { it.copy(materialLevelName = level.name) }
                                }
                            },
                            onTrueProgressiveBlurChanged = { enabled ->
                                scope.launch {
                                    resolvedRuntime.prefsRepository.update { it.copy(trueProgressiveBlur = enabled) }
                                }
                            },
                        ),
                        onBack = { popRoute() },
                    )

                    SharedRoute.StyleSettings -> StyleSettingsContent(
                        style = scheduleStyle,
                        savedWallpaperDim = prefs.wallpaperDimAlpha,
                        savedWallpaperBlur = prefs.wallpaperBlurDp,
                        wallpaperBitmap = wallpaperBitmap,
                        showWallpaperSection = true,
                        actions = StyleSettingsContentActions(
                            onPickWallpaper = {
                                val started = platformHost.pickFileBytes { bytes ->
                                    if (bytes == null) return@pickFileBytes
                                    scope.launch {
                                        val decoded = withContext(resolvedRuntime.dispatchers.io) {
                                            decodeImageBitmap(bytes)
                                        }
                                        if (decoded == null) {
                                            ToastManager.show("无法解析图片文件，请选择 PNG/JPG/WebP 图片")
                                            return@launch
                                        }
                                        val fileName = "wallpaper_${currentTimeMillis()}.img"
                                        val savedOk = withContext(resolvedRuntime.dispatchers.io) {
                                            runCatching {
                                                val dir = resolvedRuntime.filesDir / "wallpaper"
                                                FileSystem.SYSTEM.createDirectories(dir)
                                                val old = prefs.wallpaperFileName
                                                FileSystem.SYSTEM.write(dir / fileName) { write(bytes) }
                                                if (old.isNotBlank() && old != fileName) {
                                                    runCatching { FileSystem.SYSTEM.delete(dir / old) }
                                                }
                                                true
                                            }.getOrDefault(false)
                                        }
                                        if (savedOk) {
                                            wallpaperBitmap = decoded
                                            resolvedRuntime.prefsRepository.update { it.copy(wallpaperFileName = fileName) }
                                            ToastManager.show("已更新课表壁纸")
                                        } else {
                                            ToastManager.show("壁纸保存失败")
                                        }
                                    }
                                }
                                if (!started) ToastManager.show("当前平台暂不支持选择图片")
                            },
                            onRemoveWallpaper = {
                                scope.launch {
                                    val old = prefs.wallpaperFileName
                                    if (old.isNotBlank()) {
                                        withContext(resolvedRuntime.dispatchers.io) {
                                            runCatching { FileSystem.SYSTEM.delete(resolvedRuntime.filesDir / "wallpaper" / old) }
                                        }
                                    }
                                    wallpaperBitmap = null
                                    resolvedRuntime.prefsRepository.update { it.copy(wallpaperFileName = "") }
                                }
                            },
                            onUpdateWallpaperDimAlpha = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(wallpaperDimAlpha = v) } }
                            },
                            onUpdateWallpaperBlurDp = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(wallpaperBlurDp = v) } }
                            },
                            onUpdateSectionHeight = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(sectionHeightDp = v) } }
                            },
                            onUpdateCornerRadius = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(courseCornerRadiusDp = v) } }
                            },
                            onUpdateAlpha = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(courseBlockAlpha = v) } }
                            },
                            onUpdateFontScale = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(fontScale = v) } }
                            },
                            onUpdateHideGridLines = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(hideGridLines = v) } }
                            },
                            onUpdateHideSectionTime = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(hideSectionTime = v) } }
                            },
                            onUpdateHideDateUnderDay = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(hideDateUnderDay = v) } }
                            },
                            onUpdateHideLocation = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(hideLocation = v) } }
                            },
                            onUpdateHideTeacher = { v ->
                                scope.launch { resolvedRuntime.prefsRepository.update { it.copy(hideTeacher = v) } }
                            },
                            onUpdateTextAlignCenterHorizontal = { v ->
                                scope.launch {
                                    resolvedRuntime.prefsRepository.update { it.copy(textAlignCenterHorizontal = v) }
                                }
                            },
                            onResetStyleSettings = {
                                scope.launch { resolvedRuntime.prefsRepository.resetStyle() }
                            },
                        ),
                        onBack = { popRoute() },
                    )

                    SharedRoute.Backup -> {
                        val webDavConfig by resolvedRuntime.webDavBackupService.config.collectAsState()
                        var isTesting by remember { mutableStateOf(false) }
                        var isBusy by remember { mutableStateOf(false) }
                        var testStatus by remember { mutableStateOf<BackupTestStatus>(BackupTestStatus.Idle) }
                        LaunchedEffect(resolvedRuntime) {
                            resolvedRuntime.webDavBackupService.ensureLoaded()
                        }
                        BackupContent(
                            uiState = BackupContentUiState(
                                baseUrl = webDavConfig?.baseUrl.orEmpty(),
                                username = webDavConfig?.username.orEmpty(),
                                rootPath = webDavConfig?.rootPath ?: "ShiguangSchedule",
                                hasSavedPassword = !webDavConfig?.password.isNullOrBlank(),
                                isTesting = isTesting,
                                isBusy = isBusy,
                                testStatus = testStatus,
                            ),
                            actions = BackupContentActions(
                                onTestConnection = { baseUrl, username, password, rootPath ->
                                    if (!isTesting && !isBusy) {
                                        scope.launch {
                                            isTesting = true
                                            testStatus = BackupTestStatus.Idle
                                            val result = resolvedRuntime.webDavBackupService.testAndSave(
                                                baseUrl = baseUrl,
                                                username = username,
                                                password = password,
                                                rootPath = rootPath,
                                            )
                                            isTesting = false
                                            testStatus = result.fold(
                                                onSuccess = {
                                                    ToastManager.show("WebDAV 连接成功并已保存")
                                                    BackupTestStatus.Success
                                                },
                                                onFailure = { e ->
                                                    BackupTestStatus.Error(e.message ?: "连接失败")
                                                },
                                            )
                                        }
                                    }
                                },
                                onDisconnect = {
                                    if (!isTesting && !isBusy) {
                                        scope.launch {
                                            resolvedRuntime.webDavBackupService.disconnect()
                                            testStatus = BackupTestStatus.Idle
                                            ToastManager.show("已断开 WebDAV 配置")
                                        }
                                    }
                                },
                                onBackupToWebDav = {
                                    if (!isTesting && !isBusy) {
                                        scope.launch {
                                            isBusy = true
                                            testStatus = BackupTestStatus.Idle
                                            val result = resolvedRuntime.webDavBackupService.backupToWebDav(
                                                appVersionCode = hostInfo.versionCode,
                                                appVersionName = hostInfo.versionName,
                                            )
                                            isBusy = false
                                            testStatus = result.fold(
                                                onSuccess = { count ->
                                                    ToastManager.show("已备份 $count 张课表到 WebDAV")
                                                    BackupTestStatus.Success
                                                },
                                                onFailure = { e ->
                                                    BackupTestStatus.Error(e.message ?: "上传备份失败")
                                                },
                                            )
                                        }
                                    }
                                },
                                onRestoreFromWebDav = {
                                    if (!isTesting && !isBusy) {
                                        scope.launch {
                                            isBusy = true
                                            testStatus = BackupTestStatus.Idle
                                            val result = resolvedRuntime.webDavBackupService.restoreFromWebDav()
                                            isBusy = false
                                            testStatus = result.fold(
                                                onSuccess = { count ->
                                                    ToastManager.show("已从 WebDAV 恢复 $count 张课表")
                                                    BackupTestStatus.Success
                                                },
                                                onFailure = { e ->
                                                    BackupTestStatus.Error(e.message ?: "恢复备份失败")
                                                },
                                            )
                                        }
                                    }
                                },
                            ),
                            onBack = { popRoute() },
                        )
                    }

                    SharedRoute.NotificationSettings -> SharedNotificationSettingsContent(
                        state = SharedNotificationSettingsState(
                            platformLabel = hostInfo.platformLabel,
                            reminderEnabled = prefs.reminderEnabled,
                            remindBeforeMinutes = prefs.remindBeforeMinutes,
                            scheduledCount = scheduledReminderCount,
                            skippedDatesCount = prefs.skippedDates.size,
                            bulletinNotifyEnabled = bulletinSubscription.notifyEnabled && bulletinSubscription.hasRules,
                            bulletinRuleCount = bulletinSubscription.categoryIds.size + bulletinSubscription.keywords.size,
                        ),
                        actions = SharedNotificationSettingsActions(
                            onReminderEnabledChanged = { enabled ->
                                scope.launch {
                                    resolvedRuntime.prefsRepository.update { it.copy(reminderEnabled = enabled) }
                                }
                            },
                            onRemindBeforeMinutesChanged = { mins ->
                                scope.launch {
                                    resolvedRuntime.prefsRepository.update {
                                        it.copy(remindBeforeMinutes = mins.coerceIn(1, 120))
                                    }
                                }
                            },
                            onClearSkippedDates = {
                                scope.launch {
                                    resolvedRuntime.prefsRepository.update { it.copy(skippedDates = emptySet()) }
                                }
                            },
                            onOpenBulletinSubscription = { push(SharedRoute.Bulletin) },
                            onOpenSystemDiagnostics = { push(SharedRoute.SystemDiagnostics) },
                            onBack = { popRoute() },
                        ),
                    )

                    SharedRoute.MoreOptions -> MoreOptionsContent(
                        state = MoreOptionsContentState(
                            versionName = hostInfo.versionName,
                            versionCode = hostInfo.versionCode,
                            platformFooterLabel = hostInfo.platformLabel,
                            diagnosticsText = "南信拾光 · ${hostInfo.platformLabel} v${hostInfo.versionName} (${hostInfo.versionCode})\n数据目录：${resolvedRuntime.filesDir}",
                            showUpdateSection = false,
                            showReplayOnboarding = true,
                            showSystemDiagnostics = true,
                            showOpenSourceLicenses = true,
                        ),
                        actions = MoreOptionsContentActions(
                            onReplayOnboarding = { onboardingReplay = true },
                            onOpenSystemDiagnostics = { push(SharedRoute.SystemDiagnostics) },
                            onOpenSourceLicenses = { push(SharedRoute.OpenSourceLicenses) },
                        ),
                        onBack = { popRoute() },
                    )

                    SharedRoute.SystemDiagnostics -> SystemDiagnosticsContent(
                        state = SharedSystemDiagnostics.createState(
                            versionName = hostInfo.versionName,
                            versionCode = hostInfo.versionCode,
                            platformLabel = hostInfo.platformLabel,
                            dataDirectory = resolvedRuntime.filesDir.toString(),
                            capabilities = platformHost.capabilities,
                            diagnosticsText = "南信拾光 · ${hostInfo.platformLabel} v${hostInfo.versionName} (${hostInfo.versionCode})\n数据目录：${resolvedRuntime.filesDir}",
                        ),
                        onBack = { popRoute() },
                    )

                    SharedRoute.OpenSourceLicenses -> OpenSourceLicensesContent(
                        onBack = { popRoute() },
                    )

                    SharedRoute.ManageCourseTables -> {
                        val tables = remember(scheduleState.tables) {
                            scheduleState.tables.map { CourseTableSummaryItem(it.id, it.name) }
                        }
                        ManageCourseTablesContent(
                            courseTables = tables,
                            currentActiveTableId = scheduleState.activeTableId,
                            onSwitchCourseTable = { id ->
                                scope.launch { resolvedRuntime.scheduleRepository.switchTable(id) }
                            },
                            onCreateNewCourseTable = { name ->
                                scope.launch { resolvedRuntime.scheduleRepository.createTable(name) }
                            },
                            onRenameCourseTable = { id, name ->
                                scope.launch { resolvedRuntime.scheduleRepository.renameTable(id, name) }
                            },
                            onDeleteCourseTable = { id ->
                                scope.launch { resolvedRuntime.scheduleRepository.deleteTable(id) }
                            },
                            onBack = { popRoute() },
                        )
                    }

                    SharedRoute.CourseTableConversion -> {
                        val activeTable = scheduleState.activeTable
                        CourseTableConversionContent(
                            tableName = activeTable?.name ?: "当前学期课表",
                            courseCount = scheduleState.activeCourses.size,
                            portalBound = portalBound,
                            syncing = portalSyncingSchedule,
                            supportsFileTransfer = platformHost.capabilities.supportsKeyFileTransfer,
                            dailyAutoSyncSchedule = prefs.dailyAutoSyncSchedule,
                            lastScheduleAutoSyncDate = prefs.lastScheduleAutoSyncDate,
                            onDailyAutoSyncChanged = { enabled ->
                                scope.launch {
                                    resolvedRuntime.prefsRepository.update {
                                        it.copy(dailyAutoSyncSchedule = enabled)
                                    }
                                }
                            },
                            onSyncFromPortal = { syncPortalSchedule(openPortalOnMissing = true) },
                            onOpenPortalAccount = { push(SharedRoute.PortalAccount) },
                            onExportJson = {
                                scope.launch {
                                    val json = resolvedRuntime.scheduleRepository.exportCurrentTableJson()
                                    val fileName = "nanxinshiguang-schedule-${currentTimeMillis()}.json"
                                    val started = platformHost.saveFileBytes(
                                        suggestedFileName = fileName,
                                        bytes = json.encodeToByteArray(),
                                    ) { ok ->
                                        ToastManager.show(if (ok) "课表已导出" else "导出已取消或失败")
                                    }
                                    if (!started) ToastManager.show("当前平台暂不支持文件导出")
                                }
                            },
                            onImportJson = {
                                val started = platformHost.pickFileBytes { bytes ->
                                    if (bytes != null) {
                                        val raw = bytes.decodeToString()
                                        scope.launch {
                                            resolvedRuntime.scheduleRepository
                                                .importTableJson(raw, preferredName = "导入的课表")
                                                .onSuccess { table -> ToastManager.show("已导入「${table.name}」") }
                                                .onFailure { err -> ToastManager.show(friendlyErrorMessage(err, "导入课表失败")) }
                                        }
                                    }
                                }
                                if (!started) ToastManager.show("当前平台暂不支持文件导入")
                            },
                            onBack = { popRoute() },
                        )
                    }

                    SharedRoute.QuickActions,
                    SharedRoute.Tweak,
                    SharedRoute.QuickDelete,
                    SharedRoute.TimeSlots,
                    is SharedRoute.EditSingleTimeSchedule,
                    is SharedRoute.EditComboTimeSchedule ->
                        ScheduleTools(entry, scheduleState, resolvedRuntime.scheduleRepository, { push(it) }, { popRoute() })
                    SharedRoute.CourseManagement -> {
                        val courses = remember(scheduleState.activeCourses) {
                            scheduleState.activeCourses
                                .groupBy { it.name }
                                .map { (name, list) -> CourseNameSummaryItem(name, list.size) }
                                .sortedBy { it.name }
                        }
                        CourseNameListContent(
                            courses = courses,
                            onAddCourse = { openCourseEditor(null) },
                            onOpenCourseDetail = { name -> push(SharedRoute.CourseDetail(name)) },
                            onBack = { popRoute() },
                        )
                    }

                    is SharedRoute.CourseDetail -> {
                        val courseName = entry.courseName
                        val instances = remember(courseName, scheduleState.activeCourses) {
                            scheduleState.activeCourses
                                .filter { it.name == courseName }
                                .map { c ->
                                    CourseInstanceSummaryItem(
                                        id = c.id,
                                        day = c.day,
                                        startSection = c.startSection,
                                        endSection = c.endSection,
                                        isCustomTime = c.isCustomTime,
                                        customStartTime = c.customStartTime,
                                        customEndTime = c.customEndTime,
                                        teacher = c.teacher,
                                        position = c.position,
                                        weeks = c.weeks,
                                    )
                                }
                        }
                        var selectionMode by remember(courseName) { mutableStateOf(false) }
                        var selectedIds by remember(courseName) { mutableStateOf(emptySet<String>()) }
                        CourseInstanceListContent(
                            courseName = courseName,
                            instances = instances,
                            isSelectionMode = selectionMode,
                            selectedCourseIds = selectedIds,
                            onToggleSelectionMode = {
                                selectionMode = !selectionMode
                                selectedIds = emptySet()
                            },
                            onToggleCourseSelection = { id ->
                                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                            },
                            onDeleteSelected = {
                                val ids = selectedIds
                                scope.launch {
                                    ids.forEach { resolvedRuntime.scheduleRepository.deleteCourseById(it) }
                                    selectedIds = emptySet()
                                    selectionMode = false
                                    ToastManager.show("已删除选中时段")
                                }
                            },
                            onEditCourse = { courseId -> openCourseEditor(courseId) },
                            onBack = { popRoute() },
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        rootWidthPx = size.width.toFloat()
                        rootHeightPx = size.height.toFloat()
                    },
            ) {
                // 1. 常驻底座：4 主 Tab Shell，由 LiveMirroredMorphBackdrop 承载 Bento 卡片形变背景
                LiveMirroredMorphBackdrop(
                    morph = morph,
                    modifier = Modifier
                        .fillMaxSize()
                        .skipDrawWhen { subRoutes.isNotEmpty() && mainTransition.value >= 1f },
                ) {
                    if (activeTab >= 0) SharedMainTabShell(
                        selectedTab = activeTab,
                        onSelectTab = { activeTab = it },
                        isForeground = subRoutes.isEmpty() && morphEntry == null,
                        darkTheme = darkTheme,
                        themeMode = themeMode,
                        scheduleStyle = scheduleStyle,
                        wallpaperBitmap = wallpaperBitmap,
                        wallpaperBlurDp = prefs.wallpaperBlurDp,
                        wallpaperDimAlpha = prefs.wallpaperDimAlpha,
                        showWeekends = prefs.showWeekends,
                        showNonCurrentWeek = prefs.showNonCurrentWeek,
                        showExamsInSchedule = prefs.showExamsInSchedule,
                        exams = services.exams.snapshot?.exams.orEmpty(),
                        startScreen = startScreen,
                        scheduleState = scheduleState,
                        layoutItems = layoutItems,
                        weatherState = weatherState,
                        expressState = expressState,
                        portalState = portalState,
                        portalProfile = portalProfile,
                        dailyQuote = dailyQuote,
                        services = services,
                        runtime = resolvedRuntime,
                        onOpenPortalAccount = { push(SharedRoute.PortalAccount) },
                        onOpenQrScan = { showQrScanSheet = true },
                        qrScanSheetOpen = showQrScanSheet,
                        onRefreshDailyQuote = {
                            scope.launch {
                                resolvedRuntime.dailyQuoteRepository.refresh()?.let { dailyQuote = it }
                            }
                        },
                        onToggleDark = { isDark ->
                            val next = if (isDark) SharedThemeMode.DARK else SharedThemeMode.LIGHT
                            scope.launch {
                                resolvedRuntime.prefsRepository.update { it.copy(themeModeName = next.name) }
                            }
                        },
                        onShowWeekendsChanged = { v ->
                            scope.launch { resolvedRuntime.prefsRepository.update { it.copy(showWeekends = v) } }
                        },
                        onShowNonCurrentWeekChanged = { v ->
                            scope.launch { resolvedRuntime.prefsRepository.update { it.copy(showNonCurrentWeek = v) } }
                        },
                        onShowExamsInScheduleChanged = { v ->
                            scope.launch { resolvedRuntime.prefsRepository.update { it.copy(showExamsInSchedule = v) } }
                        },
                        onStartScreenChanged = { s ->
                            scope.launch { resolvedRuntime.prefsRepository.update { it.copy(startScreenName = s.name) } }
                        },
                        onOpenAddCourse = { courseId -> openCourseEditor(courseId) },
                        onOpenCampusMap = { query -> push(SharedRoute.CampusMap(query)) },
                        onNavigateSubRoute = { push(it) },
                        onOpenServiceMorph = { route, sourceId, rect, snapshot ->
                            if (morphEntry != null) return@SharedMainTabShell
                            if (rootWidthPx > 0f && rootHeightPx > 0f && rect.width > 0f && rect.height > 0f) {
                                morphEntry = MorphRouteEntry(route, sourceId, rect, snapshot)
                            } else {
                                push(route)
                            }
                        },
                        onOpenBulletinDetail = { item -> push(SharedRoute.BulletinDetail(item)) },
                    ) else Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(NexioTheme.colorScheme.surface),
                    )
                }

                // 2. 服务页 Bento 卡片形变展开页（独立容器隔离内部 zIndex，永不遮挡上方 NexioNavStack）
                Box(modifier = Modifier.fillMaxSize()) {
                    if (activeMorph != null) {
                        val morphCardShape = remember { com.haooz.softglass.shape.ContinuousRoundedRectangle(22.dp) }
                        MorphOverlayPage(
                            morph = morph,
                            snapshot = activeMorph.snapshot,
                            sourceShape = morphCardShape,
                            backgroundColor = NexioTheme.colorScheme.surface,
                        ) {
                            renderSubRoute(activeMorph.route)
                        }
                    }
                }

                // 3. NexioNavStack 统一二级页面返回栈（zIndex 50f 确保从形变页跳转的子页始终位于最顶层）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(50f),
                ) {
                    NexioNavStack(
                        routes = subRoutes,
                        current = subRoutes.lastOrNull(),
                        direction = navDirection,
                        lastPopped = lastPoppedRoute,
                        routeKey = { it.routeKey() },
                        mainTransition = mainTransition,
                        onBack = { popRoute() },
                    ) { _, entry ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(NexioTheme.colorScheme.surface),
                        ) {
                            renderSubRoute(entry)
                        }
                    }
                }

                Box(modifier = Modifier.zIndex(20f)) {
                    SharedPortalBindSheet(
                        show = showPortalBindSheet,
                        createBinder = { resolvedRuntime.createPortalNativeBinder() },
                        onBound = { bundle ->
                            scope.launch {
                                resolvedRuntime.portalCredentialRepository.save(bundle)
                                portalVerifyBadge = SharedVerifyBadgeState.VERIFIED
                                portalVerifyDetail = null
                                resolvedRuntime.portalSession.fetchUserProfile(force = false)
                                val onboardingContinuation = onboardingLoginContinuation
                                onboardingLoginContinuation = null
                                if (onboardingContinuation != null) {
                                    onboardingContinuation()
                                    syncPortalSchedule(openPortalOnMissing = false)
                                }
                            }
                        },
                        onDismiss = {
                            showPortalBindSheet = false
                            onboardingLoginContinuation = null
                        },
                    )
                }

                AddEditCourseSheetContent(
                    show = showCourseSheet,
                    requestToken = courseSheetToken,
                    state = AddEditCourseContentState(
                        isEditing = !editingOriginalCourseName.isNullOrBlank(),
                        name = draftCourseName,
                        schemes = draftSchemes,
                        courseColorMaps = DEFAULT_SCHEDULE_COLOR_MAPS,
                        maxSlot = scheduleState.timeSlots.size.coerceAtLeast(12),
                        semesterTotalWeeks = (scheduleState.activeTable?.totalWeeks ?: 20).coerceAtLeast(1),
                    ),
                    actions = AddEditCourseContentActions(
                        onNameChange = { draftCourseName = it },
                        onUpdateAllSchemesColor = { idx ->
                            draftSchemes = draftSchemes.map { it.copy(colorIndex = idx) }
                        },
                        onUpdateScheme = { id, transform ->
                            draftSchemes = draftSchemes.map { if (it.id == id) transform(it) else it }
                        },
                        onRemoveScheme = { id -> draftSchemes = draftSchemes.filterNot { it.id == id } },
                        onAddScheme = {
                            val totalWeeks = (scheduleState.activeTable?.totalWeeks ?: 20).coerceAtLeast(1)
                            draftSchemes = draftSchemes + SharedCourseScheme(
                                id = "scheme_${randomUuidV4().take(8)}",
                                day = 1,
                                startSection = 1,
                                endSection = 2,
                                weeks = (1..totalWeeks).toSet(),
                                colorIndex = draftSchemes.firstOrNull()?.colorIndex ?: 0,
                            )
                        },
                        onSave = {
                            val cleanName = draftCourseName.trim()
                            if (cleanName.isNotEmpty() && draftSchemes.isNotEmpty()) {
                                val instances = draftSchemes.map { sc ->
                                    ScheduleCourseItem(
                                        id = sc.id.ifBlank { "course_${randomUuidV4().take(8)}" },
                                        name = cleanName,
                                        teacher = sc.teacher,
                                        position = sc.position,
                                        day = sc.day.coerceIn(1, 7),
                                        startSection = sc.startSection,
                                        endSection = sc.endSection,
                                        colorInt = sc.colorIndex.coerceAtLeast(0),
                                        weeks = sc.weeks.sorted(),
                                    )
                                }
                                val originalName = editingOriginalCourseName
                                scope.launch {
                                    resolvedRuntime.scheduleRepository.saveCourseInstances(
                                        originalCourseName = originalName,
                                        newCourseName = cleanName,
                                        instances = instances,
                                    )
                                }
                                ToastManager.show("已保存课程「$cleanName」")
                                showCourseSheet = false
                            }
                        },
                        onDelete = {
                            val target = editingOriginalCourseName ?: draftCourseName.trim()
                            if (target.isNotEmpty()) {
                                scope.launch { resolvedRuntime.scheduleRepository.deleteCoursesByName(target) }
                                ToastManager.show("已删除课程「$target」")
                            }
                            showCourseSheet = false
                        },
                    ),
                    onDismiss = { showCourseSheet = false },
                )

                SharedPortalQrScanSheet(
                    show = showQrScanSheet,
                    portalState = portalState,
                    profile = portalProfile,
                    createSession = { resolvedRuntime.portalSession },
                    onDismiss = { showQrScanSheet = false },
                    onConfirmed = { ToastManager.show("已确认电脑端统一身份认证登录") },
                )

                NexioInputDialog(
                    show = showImportKeyPwdDialog,
                    title = "输入密钥导入口令",
                    label = "请输入导出时设置的加密口令",
                    onConfirm = { pwd ->
                        val bytes = pendingImportKeyBytes
                        pendingImportKeyBytes = null
                        showImportKeyPwdDialog = false
                        if (bytes != null && pwd.isNotBlank()) {
                            when (val result = resolvedRuntime.portalCredentialTransfer.import(bytes, pwd)) {
                                is PortalCredentialImportResult.Success -> {
                                    scope.launch {
                                        resolvedRuntime.portalCredentialRepository.save(result.bundle)
                                        result.profile?.let {
                                            resolvedRuntime.portalCredentialRepository.saveProfile(it)
                                        }
                                        portalVerifyBadge = SharedVerifyBadgeState.IDLE
                                        portalVerifyDetail = null
                                        ToastManager.show("通行密钥导入成功")
                                    }
                                }
                                is PortalCredentialImportResult.WrongPassword ->
                                    ToastManager.show("口令错误或密钥文件已损坏")
                                is PortalCredentialImportResult.Invalid ->
                                    ToastManager.show(result.message)
                            }
                        }
                    },
                    onDismiss = {
                        pendingImportKeyBytes = null
                        showImportKeyPwdDialog = false
                    },
                )

                SharedOnboardingHost(
                    show = showOnboarding,
                    mode = onboardingMode,
                    startScreen = startScreen,
                    onStartScreenChanged = { screen ->
                        scope.launch {
                            resolvedRuntime.prefsRepository.update { it.copy(startScreenName = screen.name) }
                        }
                    },
                    themeMode = themeMode,
                    onThemeModeChanged = { nextTheme ->
                        scope.launch {
                            resolvedRuntime.prefsRepository.update { it.copy(themeModeName = nextTheme.name) }
                        }
                    },
                    materialLevel = materialLevel,
                    onMaterialLevelChanged = { nextLevel ->
                        scope.launch {
                            resolvedRuntime.prefsRepository.update { it.copy(materialLevelName = nextLevel.name) }
                        }
                    },
                    onComplete = {
                        onboardingReplay = false
                        scope.launch {
                            resolvedRuntime.prefsRepository.update {
                                it.copy(
                                    hasCompletedOnboarding = true,
                                    completedOnboardingVersion = OnboardingReleaseConfig.CURRENT_ONBOARDING_VERSION,
                                )
                            }
                        }
                    },
                    onDismiss = {
                        onboardingReplay = false
                        scope.launch {
                            resolvedRuntime.prefsRepository.update {
                                it.copy(
                                    hasCompletedOnboarding = true,
                                    completedOnboardingVersion = OnboardingReleaseConfig.CURRENT_ONBOARDING_VERSION,
                                )
                            }
                        }
                    },
                    isAlreadyBound = portalBound,
                    onRequestPortalLogin = { onSuccess ->
                        onboardingLoginContinuation = onSuccess
                        showPortalBindSheet = true
                    },
                    userName = portalProfile?.name,
                    courseCount = scheduleState.activeCourses.size,
                )
            }
        }
    }
}
