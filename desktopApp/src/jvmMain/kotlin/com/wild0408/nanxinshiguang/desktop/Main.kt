package com.wild0408.nanxinshiguang.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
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
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.AppBottomBar
import com.wild0408.nanxinshiguang.core.ui.components.HorizontalPageSwitch
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.rememberPageSwitchState
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.core.ui.theme.NanxinBaseTheme
import com.wild0408.nanxinshiguang.feature.booking.data.BookingVenueAvailabilityPreview
import com.wild0408.nanxinshiguang.feature.booking.ui.CampusBookingActions
import com.wild0408.nanxinshiguang.feature.booking.ui.CampusBookingContent
import com.wild0408.nanxinshiguang.feature.booking.ui.CampusBookingUiState
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BULLETIN_TAB_SUBSCRIBED
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinActions
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinContent
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinListUiState
import com.wild0408.nanxinshiguang.feature.bus.data.BusRepository
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapContent
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapUiState
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardAccount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardBillItem
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardCategoryStat
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTrendPoint
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverCount
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardActions
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardContent
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardUiState
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapClient
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapActions
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapContent
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapUiState
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.classroom.data.ClassroomOccupancy
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomContent
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomUiState
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityLocation
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityCenterContent
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityUiState
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleSnapshot
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleState
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleStatus
import com.wild0408.nanxinshiguang.feature.exam.ui.ExamScheduleContent
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressActions
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContent
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContentUiState
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRecord
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditItem
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditSnapshot
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditState
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditStatus
import com.wild0408.nanxinshiguang.feature.grade.data.LaborOfficialResult
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScore
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreState
import com.wild0408.nanxinshiguang.feature.grade.data.LaborScoreStatus
import com.wild0408.nanxinshiguang.feature.grade.data.summarizeGradeRecords
import com.wild0408.nanxinshiguang.feature.grade.ui.AcademicSummaryUiState
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeCenterContent
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeCenterUiState
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeSyncUiState
import com.wild0408.nanxinshiguang.feature.library.data.LibraryBookSummary
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryContent
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryUiState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniActivityItem
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniConstants
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditSummary
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniUserProfile
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.PocketUniActions
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.PocketUniContent
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.PocketUniUiState
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalLoginOutcome
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialImportResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalAccountContent
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalBindSheet
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalPassportCard
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedVerifyBadgeState
import com.wild0408.nanxinshiguang.feature.schedule.data.DEFAULT_SCHEDULE_COLOR_MAPS
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuote
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleState
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleTimeSlotModel
import com.wild0408.nanxinshiguang.feature.schedule.data.mergeScheduleCourseItems
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleActions
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleContent
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayScheduleUiState
import com.wild0408.nanxinshiguang.feature.schedule.ui.TodayStatus
import com.wild0408.nanxinshiguang.feature.schedule.ui.UpcomingExamBanner
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleActions
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleContent
import com.wild0408.nanxinshiguang.feature.schedule.ui.WeeklyScheduleContentState
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherState
import com.wild0408.nanxinshiguang.feature.servicehub.data.NowBriefInput
import com.wild0408.nanxinshiguang.feature.servicehub.data.NowCourseSlot
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceNowBriefEngine
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceBentoRenderData
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceContent
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceHubActions
import com.wild0408.nanxinshiguang.feature.servicehub.ui.ServiceHubTarget
import com.wild0408.nanxinshiguang.feature.servicehub.ui.UpcomingExamBrief
import com.wild0408.nanxinshiguang.feature.settings.data.MultiplatformAppPrefs
import com.wild0408.nanxinshiguang.feature.settings.data.WebDavClient
import com.wild0408.nanxinshiguang.feature.settings.data.WebDavConfig
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseSheetContent
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupContent
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupContentUiState
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupTestStatus
import com.wild0408.nanxinshiguang.feature.settings.ui.ComboBaseTableOption
import com.wild0408.nanxinshiguang.feature.settings.ui.ComboRuleEntry
import com.wild0408.nanxinshiguang.feature.settings.ui.ComboScheduleEditContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseInstanceListContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseInstanceSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseNameListContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseNameSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseTableSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.ManageCourseTablesContent
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickActionsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickDeleteContent
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickDeleteContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickDeleteContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickDeletePreviewItem
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.SettingsContentUiState
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedCourseScheme
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedScheduleType
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedTweakMode
import com.wild0408.nanxinshiguang.feature.settings.ui.SingleScheduleEditContent
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsActions
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsUiState
import com.wild0408.nanxinshiguang.feature.settings.ui.TimeScheduleManagementContent
import com.wild0408.nanxinshiguang.feature.settings.ui.TimeScheduleOptionItem
import com.wild0408.nanxinshiguang.feature.settings.ui.TweakScheduleContent
import com.wild0408.nanxinshiguang.feature.settings.ui.TweakScheduleContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.TweakScheduleContentState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOrderRecord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOverviewState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaRidingCard
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSurroundingCar
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaUserProfile
import com.wild0408.nanxinshiguang.feature.sevenma.ui.NUIST_CENTER_GCJ_LAT
import com.wild0408.nanxinshiguang.feature.sevenma.ui.NUIST_CENTER_GCJ_LNG
import com.wild0408.nanxinshiguang.feature.sevenma.ui.SevenMaActions
import com.wild0408.nanxinshiguang.feature.sevenma.ui.SevenMaContent
import com.wild0408.nanxinshiguang.feature.sevenma.ui.SevenMaUiState
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.nav_course_schedule
import com.wild0408.nanxinshiguang.uishared.resources.nav_service
import com.wild0408.nanxinshiguang.uishared.resources.nav_settings
import com.wild0408.nanxinshiguang.uishared.resources.nav_today_schedule
import com.wild0408.nanxinshiguang.uishared.resources.wb_sunny_24px
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock

private var desktopBlurSheetPrewarmed = false

private fun MultiplatformAppPrefs.toThemeMode(): SharedThemeMode =
    SharedThemeMode.entries.firstOrNull { it.name == themeModeName } ?: SharedThemeMode.LIGHT

private fun MultiplatformAppPrefs.toMaterialLevel(): NexioMaterialLevel =
    NexioMaterialLevel.entries.firstOrNull { it.name == materialLevelName } ?: NexioMaterialLevel.Soft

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

private fun parseDesktopMinutesOfDay(hhmm: String?, fallbackMinutes: Int): Int {
    val parts = hhmm?.trim()?.split(":") ?: return fallbackMinutes
    if (parts.size != 2) return fallbackMinutes
    val h = parts[0].toIntOrNull() ?: return fallbackMinutes
    val m = parts[1].toIntOrNull() ?: return fallbackMinutes
    return h * 60 + m
}

private enum class DesktopRoute {
    SHELL,
    PORTAL_ACCOUNT,
    CAMPUSMAP,
    BUS,
    EXAM,
    CLASSROOM,
    LIBRARY,
    ELECTRICITY,
    GRADE,
    POCKETUNI,
    BOOKING,
    CAMPUSCARD,
    EXPRESS,
    BULLETIN,
    SEVENMA,
    THEME_SETTINGS,
    STYLE_SETTINGS,
    MANAGE_TABLES,
    COURSE_MANAGEMENT,
    COURSE_DETAIL,
    QUICK_ACTIONS,
    TIME_SCHEDULE,
    SINGLE_SCHEDULE_EDIT,
    COMBO_SCHEDULE_EDIT,
    TWEAK_SCHEDULE,
    QUICK_DELETE,
    BACKUP,
    MORE_OPTIONS,
}

fun main() = application {
    AppLog.install(debugEnabled = true) { level, tag, message, throwable ->
        println("[$level][$tag] $message")
        throwable?.printStackTrace()
    }

    var toastBanner by remember { mutableStateOf<String?>(null) }
    val desktopHost = remember { DesktopPlatformUiHost(onToast = { toastBanner = it }) }
    LaunchedEffect(desktopHost) {
        ToastManager.install { toastBanner = it }
    }

    Window(
        onCloseRequest = ::exitApplication,
        title = "南信拾光 · Compose Multiplatform 桌面端（4 主 Tab · 30 共享页面）",
        state = rememberWindowState(width = 440.dp, height = 880.dp),
    ) {
        val runtime = remember { MultiplatformRuntime() }
        val scope = rememberCoroutineScope()
        LaunchedEffect(runtime) {
            runtime.warmLoad()
        }

        val prefs by runtime.prefsRepository.state.collectAsState()
        val scheduleState by runtime.scheduleRepository.state.collectAsState()
        val layoutItems by runtime.serviceLayoutRepository.items.collectAsState()
        val weatherState by runtime.weatherRepository.state.collectAsState()
        val expressState by runtime.expressRepository.state.collectAsState()
        val portalState by runtime.portalCredentialRepository.state.collectAsState()
        val portalProfile by runtime.portalCredentialRepository.profile.collectAsState()

        var route by remember { mutableStateOf(DesktopRoute.SHELL) }
        var showPortalBindSheet by remember { mutableStateOf(false) }
        var portalVerifying by remember { mutableStateOf(false) }
        var portalSyncingSchedule by remember { mutableStateOf(false) }
        var portalVerifyBadge by remember { mutableStateOf(SharedVerifyBadgeState.IDLE) }
        var portalVerifyDetail by remember { mutableStateOf<String?>(null) }
        var pendingImportKeyBytes by remember { mutableStateOf<ByteArray?>(null) }
        var showImportKeyPwdDialog by remember { mutableStateOf(false) }

        fun syncPortalSchedule() {
            if (portalState !is PortalBindingState.Bound) {
                ToastManager.show("请先绑定统一门户或导入通行密钥")
                route = DesktopRoute.PORTAL_ACCOUNT
                return
            }
            scope.launch {
                portalSyncingSchedule = true
                runtime.portalSession.fetchCurrentCourseSchedule()
                    .onSuccess { synced ->
                        runtime.scheduleRepository.importPortalSchedule(
                            semesterName = synced.semesterName,
                            semesterStartDateIso = synced.semesterStartDateIso,
                            totalWeeks = synced.totalWeeks,
                            timeSlots = synced.timeSlots,
                            courses = synced.courses,
                        )
                        ToastManager.show("已从教务同步「${synced.semesterName}」共 ${synced.courses.size} 节课程")
                    }
                    .onFailure { err ->
                        ToastManager.show(err.message ?: "同步教务课表失败")
                    }
                portalSyncingSchedule = false
            }
        }

        val themeMode = prefs.toThemeMode()
        val materialLevel = prefs.toMaterialLevel()
        val startScreen = prefs.toStartScreen()
        val scheduleStyle = prefs.toScheduleStyle()
        val systemDark = isSystemInDarkTheme()
        val darkTheme = when (themeMode) {
            SharedThemeMode.FOLLOW_SYSTEM -> systemDark
            SharedThemeMode.LIGHT -> false
            SharedThemeMode.DARK -> true
        }

        val fallbackQuote = remember { DailyQuote("明德格物，立己达人。", "——《南信大校训》") }
        var dailyQuote by remember { mutableStateOf(fallbackQuote) }
        LaunchedEffect(runtime) {
            runtime.dailyQuoteRepository.current()?.let { dailyQuote = it }
        }

        var activeTab by remember { mutableIntStateOf(2) }
        var selectedCourseName by remember { mutableStateOf("大气物理学") }
        var showAddCourseSheet by remember { mutableStateOf(false) }
        var addCourseToken by remember { mutableIntStateOf(0) }
        var editingOriginalCourseName by remember { mutableStateOf<String?>(null) }
        var draftCourseName by remember { mutableStateOf("") }
        var draftSchemes by remember {
            mutableStateOf(
                listOf(
                    SharedCourseScheme(
                        id = "s1",
                        teacher = "张教授",
                        position = "气象楼 302",
                        day = 1,
                        startSection = 1,
                        endSection = 2,
                        weeks = (1..16).toSet(),
                    ),
                ),
            )
        }

        fun openCourseEditor(existingName: String?) {
            editingOriginalCourseName = existingName
            if (existingName.isNullOrBlank()) {
                draftCourseName = ""
                draftSchemes = listOf(
                    SharedCourseScheme(
                        id = "s_${currentTimeMillis()}",
                        day = 1,
                        startSection = 1,
                        endSection = 2,
                        weeks = (1..16).toSet(),
                    ),
                )
            } else {
                draftCourseName = existingName
                val matched = scheduleState.activeCourses.filter { it.name == existingName }
                draftSchemes = if (matched.isNotEmpty()) {
                    matched.map { c ->
                        SharedCourseScheme(
                            id = c.id,
                            teacher = c.teacher,
                            position = c.position,
                            day = c.day,
                            startSection = c.startSection ?: 1,
                            endSection = c.endSection ?: 2,
                            weeks = c.weeks.toSet().ifEmpty { (1..16).toSet() },
                            colorIndex = c.colorInt,
                        )
                    }
                } else {
                    listOf(
                        SharedCourseScheme(
                            id = "s_${currentTimeMillis()}",
                            day = 1,
                            startSection = 1,
                            endSection = 2,
                            weeks = (1..16).toSet(),
                        ),
                    )
                }
            }
            addCourseToken += 1
            showAddCourseSheet = true
        }

        CompositionLocalProvider(LocalPlatformUiHost provides desktopHost) {
            NanxinBaseTheme(
                darkTheme = darkTheme,
                materialLevel = materialLevel,
                trueProgressiveBlur = prefs.trueProgressiveBlur,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (route) {
                        DesktopRoute.SHELL -> DesktopMainTabShell(
                            selectedTab = activeTab,
                            onSelectTab = { activeTab = it },
                            darkTheme = darkTheme,
                            themeMode = themeMode,
                            scheduleStyle = scheduleStyle,
                            showWeekends = prefs.showWeekends,
                            showNonCurrentWeek = prefs.showNonCurrentWeek,
                            showExamsInSchedule = prefs.showExamsInSchedule,
                            startScreen = startScreen,
                            scheduleState = scheduleState,
                            layoutItems = layoutItems,
                            weatherState = weatherState,
                            expressState = expressState,
                            portalState = portalState,
                            portalProfile = portalProfile,
                            dailyQuote = dailyQuote,
                            runtime = runtime,
                            onOpenPortalAccount = { route = DesktopRoute.PORTAL_ACCOUNT },
                            onSyncPortalSchedule = ::syncPortalSchedule,
                            onRefreshDailyQuote = {
                                scope.launch {
                                    runtime.dailyQuoteRepository.refresh()?.let { dailyQuote = it }
                                }
                            },
                            onShowWeekendsChanged = { v ->
                                scope.launch { runtime.prefsRepository.update { it.copy(showWeekends = v) } }
                            },
                            onShowNonCurrentWeekChanged = { v ->
                                scope.launch { runtime.prefsRepository.update { it.copy(showNonCurrentWeek = v) } }
                            },
                            onShowExamsInScheduleChanged = { v ->
                                scope.launch { runtime.prefsRepository.update { it.copy(showExamsInSchedule = v) } }
                            },
                            onStartScreenChanged = { s ->
                                scope.launch { runtime.prefsRepository.update { it.copy(startScreenName = s.name) } }
                            },
                            onToggleDark = { dark ->
                                val next = if (dark) SharedThemeMode.DARK else SharedThemeMode.LIGHT
                                scope.launch { runtime.prefsRepository.update { it.copy(themeModeName = next.name) } }
                            },
                            onOpenAddCourse = { openCourseEditor(null) },
                            onNavigateSubRoute = { route = it },
                        )
                        DesktopRoute.PORTAL_ACCOUNT -> SharedPortalAccountContent(
                            portalState = portalState,
                            profile = portalProfile,
                            verifying = portalVerifying,
                            syncingSchedule = portalSyncingSchedule,
                            verifyBadge = portalVerifyBadge,
                            verifyDetail = portalVerifyDetail,
                            supportsKeyFileTransfer = true,
                            onVerifyPasskey = {
                                scope.launch {
                                    portalVerifying = true
                                    portalVerifyDetail = null
                                    when (val res = runtime.portalSession.verifyCredential()) {
                                        is KtorPortalLoginOutcome.Success -> {
                                            portalVerifyBadge = SharedVerifyBadgeState.VERIFIED
                                            val prof = runtime.portalSession.fetchUserProfile(force = false)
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
                            onSyncScheduleFromPortal = ::syncPortalSchedule,
                            onExportKeyWithPassword = { pwd ->
                                val bound = portalState as? PortalBindingState.Bound
                                if (bound == null) {
                                    ToastManager.show("尚未绑定统一门户")
                                } else {
                                    val bytes = runtime.portalCredentialTransfer.export(bound.bundle, portalProfile, pwd)
                                    if (bytes == null) {
                                        ToastManager.show("导出密钥失败")
                                    } else {
                                        val dialog = FileDialog(null as Frame?, "导出加密通行密钥文件", FileDialog.SAVE).apply {
                                            file = runtime.portalCredentialTransfer.defaultFileName()
                                            isVisible = true
                                        }
                                        val dir = dialog.directory
                                        val name = dialog.file
                                        if (dir != null && name != null) {
                                            runCatching { File(dir, name).writeBytes(bytes) }
                                                .onSuccess { ToastManager.show("加密密钥已导出至 $name") }
                                                .onFailure { ToastManager.show("写入文件失败：${it.message}") }
                                        }
                                    }
                                }
                            },
                            onImportKeyFile = {
                                val dialog = FileDialog(null as Frame?, "选择南信拾光门户密钥文件 (.json)", FileDialog.LOAD).apply {
                                    isVisible = true
                                }
                                val dir = dialog.directory
                                val name = dialog.file
                                if (dir != null && name != null) {
                                    runCatching { File(dir, name).readBytes() }
                                        .onSuccess { bytes ->
                                            pendingImportKeyBytes = bytes
                                            showImportKeyPwdDialog = true
                                        }
                                        .onFailure { ToastManager.show("读取文件失败：${it.message}") }
                                }
                            },
                            onUnbind = {
                                scope.launch {
                                    runtime.portalSession.clear()
                                    runtime.portalCredentialRepository.clear()
                                    portalVerifyBadge = SharedVerifyBadgeState.IDLE
                                    portalVerifyDetail = null
                                    ToastManager.show("已解除统一门户绑定")
                                }
                            },
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.CAMPUSMAP -> DesktopLiveCampusMap(
                            mapClient = runtime.campusMapClient,
                            onOpenBus = { route = DesktopRoute.BUS },
                            onOpenClassroom = { route = DesktopRoute.CLASSROOM },
                            onOpenSevenMa = { route = DesktopRoute.SEVENMA },
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.BUS -> DesktopLiveBusMap(
                            busRepo = runtime.busRepository,
                            mapClient = runtime.campusMapClient,
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.EXAM -> DesktopExamDemo(
                            portalBound = portalState is PortalBindingState.Bound,
                            portalSession = runtime.portalSession,
                            onOpenPortalAccount = { route = DesktopRoute.PORTAL_ACCOUNT },
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.CLASSROOM -> DesktopClassroomDemo(onBack = { route = DesktopRoute.SHELL })
                        DesktopRoute.LIBRARY -> DesktopLibraryDemo(
                            client = runtime.libraryClient,
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.ELECTRICITY -> DesktopElectricityDemo(onBack = { route = DesktopRoute.SHELL })
                        DesktopRoute.GRADE -> DesktopGradeDemo(
                            portalBound = portalState is PortalBindingState.Bound,
                            portalSession = runtime.portalSession,
                            onOpenPortalAccount = { route = DesktopRoute.PORTAL_ACCOUNT },
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.POCKETUNI -> DesktopPocketUniDemo(onBack = { route = DesktopRoute.SHELL })
                        DesktopRoute.BOOKING -> DesktopBookingDemo(onBack = { route = DesktopRoute.SHELL })
                        DesktopRoute.CAMPUSCARD -> DesktopCampusCardDemo(onBack = { route = DesktopRoute.SHELL })
                        DesktopRoute.EXPRESS -> DesktopExpressScreen(
                            expressState = expressState,
                            expressRepository = runtime.expressRepository,
                            onOpenMap = { route = DesktopRoute.CAMPUSMAP },
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.BULLETIN -> DesktopBulletinDemo(
                            client = runtime.bulletinClient,
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.SEVENMA -> DesktopSevenMaDemo(
                            mapClient = runtime.campusMapClient,
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.THEME_SETTINGS -> ThemeSettingsContent(
                            uiState = ThemeSettingsUiState(
                                themeMode = themeMode,
                                materialLevel = materialLevel,
                                trueProgressiveBlur = prefs.trueProgressiveBlur,
                                showInteractionSection = false,
                            ),
                            actions = ThemeSettingsActions(
                                onThemeModeChanged = { mode ->
                                    scope.launch { runtime.prefsRepository.update { it.copy(themeModeName = mode.name) } }
                                },
                                onMaterialLevelChanged = { level ->
                                    scope.launch { runtime.prefsRepository.update { it.copy(materialLevelName = level.name) } }
                                },
                                onTrueProgressiveBlurChanged = { enabled ->
                                    scope.launch { runtime.prefsRepository.update { it.copy(trueProgressiveBlur = enabled) } }
                                },
                            ),
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.STYLE_SETTINGS -> StyleSettingsContent(
                            style = scheduleStyle,
                            savedWallpaperDim = 0f,
                            savedWallpaperBlur = 0f,
                            wallpaperBitmap = null,
                            showWallpaperSection = false,
                            actions = StyleSettingsContentActions(
                                onUpdateSectionHeight = { v ->
                                    scope.launch { runtime.prefsRepository.update { it.copy(sectionHeightDp = v) } }
                                },
                                onUpdateCornerRadius = { v ->
                                    scope.launch { runtime.prefsRepository.update { it.copy(courseCornerRadiusDp = v) } }
                                },
                                onUpdateAlpha = { v ->
                                    scope.launch { runtime.prefsRepository.update { it.copy(courseBlockAlpha = v) } }
                                },
                                onUpdateFontScale = { v ->
                                    scope.launch { runtime.prefsRepository.update { it.copy(fontScale = v) } }
                                },
                                onUpdateHideGridLines = { v ->
                                    scope.launch { runtime.prefsRepository.update { it.copy(hideGridLines = v) } }
                                },
                                onUpdateHideSectionTime = { v ->
                                    scope.launch { runtime.prefsRepository.update { it.copy(hideSectionTime = v) } }
                                },
                                onUpdateHideDateUnderDay = { v ->
                                    scope.launch { runtime.prefsRepository.update { it.copy(hideDateUnderDay = v) } }
                                },
                                onUpdateHideLocation = { v ->
                                    scope.launch { runtime.prefsRepository.update { it.copy(hideLocation = v) } }
                                },
                                onUpdateHideTeacher = { v ->
                                    scope.launch { runtime.prefsRepository.update { it.copy(hideTeacher = v) } }
                                },
                                onUpdateTextAlignCenterHorizontal = { v ->
                                    scope.launch {
                                        runtime.prefsRepository.update { it.copy(textAlignCenterHorizontal = v) }
                                    }
                                },
                                onResetStyleSettings = {
                                    scope.launch { runtime.prefsRepository.resetStyle() }
                                },
                            ),
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.MANAGE_TABLES -> DesktopManageTablesScreen(
                            scheduleState = scheduleState,
                            onSwitchTable = { id -> scope.launch { runtime.scheduleRepository.switchTable(id) } },
                            onCreateTable = { name -> scope.launch { runtime.scheduleRepository.createTable(name) } },
                            onRenameTable = { id, newName ->
                                scope.launch { runtime.scheduleRepository.renameTable(id, newName) }
                            },
                            onDeleteTable = { id -> scope.launch { runtime.scheduleRepository.deleteTable(id) } },
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.COURSE_MANAGEMENT -> DesktopCourseManagementScreen(
                            scheduleState = scheduleState,
                            onAddCourse = { openCourseEditor(null) },
                            onOpenDetail = { name ->
                                selectedCourseName = name
                                route = DesktopRoute.COURSE_DETAIL
                            },
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.COURSE_DETAIL -> DesktopCourseDetailScreen(
                            courseName = selectedCourseName,
                            scheduleState = scheduleState,
                            onDeleteInstanceIds = { ids ->
                                scope.launch {
                                    ids.forEach { id -> runtime.scheduleRepository.deleteCourseById(id) }
                                }
                            },
                            onEditCourse = { name -> openCourseEditor(name) },
                            onBack = { route = DesktopRoute.COURSE_MANAGEMENT },
                        )
                        DesktopRoute.QUICK_ACTIONS -> QuickActionsContent(
                            onOpenTweakSchedule = { route = DesktopRoute.TWEAK_SCHEDULE },
                            onOpenQuickDelete = { route = DesktopRoute.QUICK_DELETE },
                            onOpenTimeScheduleManagement = { route = DesktopRoute.TIME_SCHEDULE },
                            onBack = { route = DesktopRoute.SHELL },
                        )
                        DesktopRoute.TIME_SCHEDULE -> DesktopTimeScheduleDemo(
                            onEditSingle = { route = DesktopRoute.SINGLE_SCHEDULE_EDIT },
                            onEditCombo = { route = DesktopRoute.COMBO_SCHEDULE_EDIT },
                            onBack = { route = DesktopRoute.QUICK_ACTIONS },
                        )
                        DesktopRoute.SINGLE_SCHEDULE_EDIT -> DesktopSingleScheduleEditDemo(
                            onBack = { route = DesktopRoute.TIME_SCHEDULE },
                        )
                        DesktopRoute.COMBO_SCHEDULE_EDIT -> DesktopComboScheduleEditDemo(
                            onBack = { route = DesktopRoute.TIME_SCHEDULE },
                        )
                        DesktopRoute.TWEAK_SCHEDULE -> DesktopTweakScheduleDemo(
                            onBack = { route = DesktopRoute.QUICK_ACTIONS },
                        )
                        DesktopRoute.QUICK_DELETE -> DesktopQuickDeleteDemo(
                            onBack = { route = DesktopRoute.QUICK_ACTIONS },
                        )
                        DesktopRoute.BACKUP -> DesktopBackupDemo(onBack = { route = DesktopRoute.SHELL })
                        DesktopRoute.MORE_OPTIONS -> MoreOptionsContent(
                            state = MoreOptionsContentState(
                                versionName = "2.17.0",
                                versionCode = 35,
                                platformFooterLabel = "Desktop JVM · Compose Multiplatform",
                                diagnosticsText = "应用：南信拾光 Desktop JVM\n共享模块：:shared + :ui-shared（30 共享页面）\n持久化目录：${runtime.filesDir}",
                                showUpdateSection = false,
                                showReplayOnboarding = false,
                                showSystemDiagnostics = false,
                                showOpenSourceLicenses = false,
                            ),
                            actions = MoreOptionsContentActions(),
                            onBack = { route = DesktopRoute.SHELL },
                        )
                    }

                    AddEditCourseSheetContent(
                        show = showAddCourseSheet,
                        requestToken = addCourseToken,
                        state = AddEditCourseContentState(
                            isEditing = !editingOriginalCourseName.isNullOrBlank(),
                            name = draftCourseName,
                            schemes = draftSchemes,
                            courseColorMaps = DEFAULT_SCHEDULE_COLOR_MAPS,
                            maxSlot = scheduleState.timeSlots.size.coerceAtLeast(12),
                            semesterTotalWeeks = scheduleState.activeTable?.totalWeeks ?: 20,
                        ),
                        actions = AddEditCourseContentActions(
                            onNameChange = { draftCourseName = it },
                            onUpdateAllSchemesColor = { idx ->
                                draftSchemes = draftSchemes.map { it.copy(colorIndex = idx) }
                            },
                            onUpdateScheme = { id, tf ->
                                draftSchemes = draftSchemes.map { if (it.id == id) tf(it) else it }
                            },
                            onRemoveScheme = { id ->
                                draftSchemes = draftSchemes.filterNot { it.id == id }
                            },
                            onAddScheme = {
                                draftSchemes = draftSchemes + SharedCourseScheme(
                                    id = "s_${currentTimeMillis()}",
                                    day = 3,
                                    startSection = 3,
                                    endSection = 4,
                                    weeks = (1..16).toSet(),
                                )
                            },
                            onSave = {
                                val cleanName = draftCourseName.trim()
                                if (cleanName.isNotEmpty()) {
                                    val instances = draftSchemes.map { sc ->
                                        ScheduleCourseItem(
                                            id = sc.id,
                                            name = cleanName,
                                            teacher = sc.teacher,
                                            position = sc.position,
                                            day = sc.day,
                                            startSection = sc.startSection,
                                            endSection = sc.endSection,
                                            colorInt = sc.colorIndex,
                                            weeks = sc.weeks.sorted(),
                                        )
                                    }
                                    val originalName = editingOriginalCourseName
                                    scope.launch {
                                        runtime.scheduleRepository.saveCourseInstances(
                                            originalCourseName = originalName,
                                            newCourseName = cleanName,
                                            instances = instances,
                                        )
                                    }
                                    if (originalName != null && selectedCourseName == originalName) {
                                        selectedCourseName = cleanName
                                    }
                                    ToastManager.show("已保存课程「$cleanName」")
                                    showAddCourseSheet = false
                                }
                            },
                            onDelete = {
                                val target = editingOriginalCourseName ?: draftCourseName.trim()
                                if (target.isNotEmpty()) {
                                    scope.launch {
                                        runtime.scheduleRepository.deleteCoursesByName(target)
                                    }
                                    ToastManager.show("已删除课程「$target」")
                                }
                                showAddCourseSheet = false
                            },
                        ),
                        onDismiss = { showAddCourseSheet = false },
                    )

                    SharedPortalBindSheet(
                        show = showPortalBindSheet,
                        createBinder = { runtime.createPortalNativeBinder() },
                        onBound = { bundle ->
                            scope.launch {
                                runtime.portalCredentialRepository.save(bundle)
                                portalVerifyBadge = SharedVerifyBadgeState.VERIFIED
                                portalVerifyDetail = "通行密钥已加密保存至本机凭证库"
                                runtime.portalSession.fetchUserProfile(force = false)
                            }
                        },
                        onDismiss = { showPortalBindSheet = false },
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
                                when (val result = runtime.portalCredentialTransfer.import(bytes, pwd)) {
                                    is PortalCredentialImportResult.Success -> {
                                        scope.launch {
                                            runtime.portalCredentialRepository.save(result.bundle)
                                            result.profile?.let { runtime.portalCredentialRepository.saveProfile(it) }
                                            portalVerifyBadge = SharedVerifyBadgeState.IDLE
                                            portalVerifyDetail = "已从加密文件恢复通行密钥"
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
                }
            }
        }
    }
}

@Composable
private fun DesktopMainTabShell(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    darkTheme: Boolean,
    themeMode: SharedThemeMode,
    scheduleStyle: ScheduleGridStyleComposed,
    showWeekends: Boolean,
    showNonCurrentWeek: Boolean,
    showExamsInSchedule: Boolean,
    startScreen: SharedStartScreen,
    scheduleState: MultiplatformScheduleState,
    layoutItems: List<ServiceLayoutItem>,
    weatherState: CampusWeatherState,
    expressState: ExpressState,
    portalState: PortalBindingState,
    portalProfile: PortalUserProfile?,
    dailyQuote: DailyQuote,
    runtime: MultiplatformRuntime,
    onOpenPortalAccount: () -> Unit,
    onSyncPortalSchedule: () -> Unit,
    onRefreshDailyQuote: () -> Unit,
    onShowWeekendsChanged: (Boolean) -> Unit,
    onShowNonCurrentWeekChanged: (Boolean) -> Unit,
    onShowExamsInScheduleChanged: (Boolean) -> Unit,
    onStartScreenChanged: (SharedStartScreen) -> Unit,
    onToggleDark: (Boolean) -> Unit,
    onOpenAddCourse: () -> Unit,
    onNavigateSubRoute: (DesktopRoute) -> Unit,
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

    // ── 真实磁盘持久化课表 + 实时 Open-Meteo 天气与 RainViewer 雷达 ──
    val todayDate = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date }
    val mondayDate = remember(todayDate) {
        todayDate.minus(todayDate.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
    }
    var pagerMonday by remember { mutableStateOf(mondayDate) }

    val activeTable = scheduleState.activeTable
    val totalWeeks = (activeTable?.totalWeeks ?: 20).coerceAtLeast(1)
    val semesterStart = remember(activeTable?.semesterStartDateIso, mondayDate) {
        runCatching { LocalDate.parse(activeTable?.semesterStartDateIso.orEmpty()) }.getOrNull()
            ?: mondayDate.minus(49, DateTimeUnit.DAY)
    }
    val currentWeekNumber = remember(todayDate, semesterStart, totalWeeks) {
        ((((todayDate.toEpochDays() - semesterStart.toEpochDays()) / 7L).toInt()) + 1).coerceIn(1, totalWeeks)
    }
    val pagerWeekNumber = remember(pagerMonday, semesterStart, totalWeeks) {
        ((((pagerMonday.toEpochDays() - semesterStart.toEpochDays()) / 7L).toInt()) + 1).coerceIn(1, totalWeeks)
    }

    val timeSlots = scheduleState.timeSlots
    val activeCourses = scheduleState.activeCourses
    val mergedWeek = remember(activeCourses, timeSlots, pagerWeekNumber, showNonCurrentWeek) {
        val visible = if (showNonCurrentWeek) activeCourses else activeCourses.filter { pagerWeekNumber in it.weeks }
        mergeScheduleCourseItems(
            courses = visible,
            timeSlots = timeSlots,
            currentWeek = pagerWeekNumber,
        )
    }
    val todayCourses = remember(activeCourses, todayDate, currentWeekNumber, timeSlots) {
        val day = todayDate.dayOfWeek.isoDayNumber
        activeCourses
            .filter { it.day == day && (it.weeks.isEmpty() || currentWeekNumber in it.weeks) }
            .sortedBy { it.startSection ?: 0 }
            .map { c ->
                TodayCourseItem(
                    course = c,
                    startTime = timeSlots.firstOrNull { it.number == c.startSection }?.startTime,
                    endTime = timeSlots.firstOrNull { it.number == c.endSection }?.endTime,
                )
            }
    }

    var lastAddedCardEvent by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val pendingParcels = remember(expressState.parcels) { expressState.parcels.filter { !it.isPickedUp } }

    val upcomingExams = remember(todayDate) {
        val d1 = todayDate.plus(2, DateTimeUnit.DAY).toString()
        val d2 = todayDate.plus(6, DateTimeUnit.DAY).toString()
        listOf(
            UpcomingExamBrief(
                record = ExamRecord("大气物理学", d1, "09:00", "11:00", "气象楼 302", "18号", "期中"),
                daysUntil = 2,
            ),
            UpcomingExamBrief(
                record = ExamRecord("数值天气预报", d2, "14:00", "16:00", "明德楼 N204", "07号", "期末"),
                daysUntil = 6,
            ),
        )
    }

    val nowBrief = remember(todayCourses, weatherState.snapshot, pendingParcels) {
        val nowLocal = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        ServiceNowBriefEngine.compute(
            NowBriefInput(
                nowMinuteOfDay = nowLocal.hour * 60 + nowLocal.minute,
                todayCourses = todayCourses.map { tc ->
                    val sText = tc.startTime ?: "08:00"
                    val eText = tc.endTime ?: "09:40"
                    NowCourseSlot(
                        name = tc.course.name,
                        location = tc.course.position,
                        startMinuteOfDay = parseDesktopMinutesOfDay(sText, 8 * 60),
                        endMinuteOfDay = parseDesktopMinutesOfDay(eText, 9 * 60 + 40),
                        startTimeText = sText,
                        endTimeText = eText,
                    )
                },
                tomorrowCourses = emptyList(),
                weather = weatherState.snapshot,
                pendingParcels = pendingParcels,
                sevenMaRiding = false,
                sevenMaRidingCar = null,
                sevenMaUnpaidAmount = null,
                electricityBalance = 26.8,
            ),
        )
    }

    val renderData = ServiceBentoRenderData(
        portalBound = portalState is PortalBindingState.Bound,
        cardSummary = CampusCardSummaryCache(
            studentId = "20231234567",
            account = "10086",
            cardName = "校园卡",
            totalCardBalanceYuan = 128.50,
            elecBalanceYuan = 128.50,
            isLost = false,
            isFrozen = false,
            maskedBankAcc = "6222 **** 8899",
            updatedAt = currentTimeMillis(),
        ),
        electricityConfigured = true,
        electricityBalance = 26.8,
        electricityRoomLabel = "东苑 5 栋 408",
        academicSummary = AcademicSummary(
            studentId = "202483290001",
            requiredCredits = "160",
            earnedCredits = "98.5",
            averageGradePoint = "3.86",
            gpa = "3.86",
            averageScore = "90.4",
            weightedAverageScore = "91.0",
            classRank = "3/36",
            majorRank = "12/210",
            passRate = "1.0",
            creditProgress = "61.6%",
            fetchedAt = currentTimeMillis(),
        ),
        upcomingExams = upcomingExams,
        puAuthState = PocketUniAuthState.LoggedIn(
            username = "202483290001",
            sid = PocketUniConstants.NUIST_SID,
            hasPassword = true,
        ),
        puCreditSummary = PocketUniCreditSummary(totalCredit = 12.5, activityCredit = 9.5, applyCredit = 3.0),
        sevenMaAuthState = SevenMaAuthState.LoggedIn(
            userId = 1001L,
            phoneMasked = "138****0408",
            nickname = "林拾光",
            schoolName = "南京信息工程大学",
        ),
        sevenMaOverviewState = SevenMaOverviewState(
            profile = SevenMaUserProfile(nickname = "南信同学", balance = "12.50"),
        ),
        pendingExpressParcels = pendingParcels,
        weatherState = weatherState,
        nowBrief = nowBrief,
        bulletinItems = listOf(
            BulletinItem(
                id = "b1",
                title = "关于 2026-2027 学年秋季学期期末考试安排的通知",
                url = "https://jwc.nuist.edu.cn/",
                publisher = "教务处",
                publishDate = todayDate.toString(),
                categoryLabel = BulletinCategory.TEACHING_EXAM.label,
            ),
            BulletinItem(
                id = "b2",
                title = "气象谷智慧校园总线寒假班次调整公告",
                url = "https://www.nuist.edu.cn/",
                publisher = "后勤保障处",
                publishDate = todayDate.toString(),
                categoryLabel = BulletinCategory.OFFICIAL_DOCUMENT.label,
            ),
        ),
        bulletinReadIds = emptySet(),
        bulletinLoading = false,
        bulletinError = null,
        bulletinHasSubscription = true,
    )

    fun handleServiceTarget(target: ServiceHubTarget) {
        when (target) {
            ServiceHubTarget.CampusCard -> onNavigateSubRoute(DesktopRoute.CAMPUSCARD)
            ServiceHubTarget.ElectricityCenter -> onNavigateSubRoute(DesktopRoute.ELECTRICITY)
            ServiceHubTarget.GradeCenter -> onNavigateSubRoute(DesktopRoute.GRADE)
            ServiceHubTarget.ExamSchedule -> onNavigateSubRoute(DesktopRoute.EXAM)
            ServiceHubTarget.FreeClassroom -> onNavigateSubRoute(DesktopRoute.CLASSROOM)
            ServiceHubTarget.PocketUni -> onNavigateSubRoute(DesktopRoute.POCKETUNI)
            is ServiceHubTarget.SevenMa -> onNavigateSubRoute(DesktopRoute.SEVENMA)
            ServiceHubTarget.ExpressDelivery -> onNavigateSubRoute(DesktopRoute.EXPRESS)
            is ServiceHubTarget.CampusMap -> onNavigateSubRoute(DesktopRoute.CAMPUSMAP)
            ServiceHubTarget.BusMap -> onNavigateSubRoute(DesktopRoute.BUS)
            ServiceHubTarget.CampusBooking -> onNavigateSubRoute(DesktopRoute.BOOKING)
            ServiceHubTarget.Library -> onNavigateSubRoute(DesktopRoute.LIBRARY)
            ServiceHubTarget.TodaySchedule -> onSelectTab(0)
            ServiceHubTarget.ServiceHome -> onSelectTab(2)
            is ServiceHubTarget.Bulletin -> onNavigateSubRoute(DesktopRoute.BULLETIN)
        }
    }

    // 桌面端启动后静默预热 2 帧 BlurBottomSheet / SoftGlass 着色器与类加载，
    // 避免首次点开天气等底部弹窗时首帧着色器编译吞掉整个弹出动画。
    var sheetWarmupActive by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!desktopBlurSheetPrewarmed) {
            desktopBlurSheetPrewarmed = true
            delay(150L)
            sheetWarmupActive = true
            withFrameNanos { }
            withFrameNanos { }
            sheetWarmupActive = false
        }
    }

    CompositionLocalProvider(
        LocalOverlayDialogBackdrop provides if (NexioMaterial.isNone()) null else overlayGlassBackdrop,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = surfaceColor,
            popupHost = {
                Box(
                    modifier = Modifier.graphicsLayer {
                        alpha = if (sheetWarmupActive) 0f else 1f
                    },
                ) {
                    NexioPopupHost()
                }
            },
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

                if (sheetWarmupActive) {
                    BlurBottomSheet(
                        show = true,
                        title = "",
                        dimBackground = false,
                        sheetBackgroundColor = Color.Transparent,
                        onDismissRequest = { sheetWarmupActive = false },
                        startAction = {
                            val backdrop = LocalSheetContentBackdrop.current
                            if (backdrop != null) {
                                IconButton(
                                    onClick = {},
                                    backdrop = backdrop,
                                    icon = NexioIcons.Close,
                                    contentDescription = null,
                                )
                            }
                        },
                    ) {
                        LazyColumn(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                            item {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Spacer(modifier = Modifier.fillMaxWidth().height(64.dp))
                                }
                            }
                        }
                    }
                }

                HorizontalPageSwitch(
                    pageCount = 4,
                    state = pageSwitchState,
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    when (page) {
                        0 -> TodayScheduleContent(
                            uiState = TodayScheduleUiState.Success(
                                courses = todayCourses,
                                weekIndex = currentWeekNumber,
                                today = todayDate,
                                status = TodayStatus.Normal,
                                startDate = semesterStart,
                                totalWeeks = totalWeeks,
                                firstDayOfWeek = activeTable?.firstDayOfWeek ?: DayOfWeek.MONDAY.isoDayNumber,
                            ),
                            courseColorMaps = DEFAULT_SCHEDULE_COLOR_MAPS,
                            dailyQuote = dailyQuote,
                            nextSoonExam = UpcomingExamBanner(
                                courseName = "大气物理学",
                                date = upcomingExams.first().record.date,
                                startTime = "09:00",
                                endTime = "11:00",
                                location = "气象楼 302",
                                daysLeft = 2,
                            ),
                            contentBackdrop = todayBackdrop,
                            tabReselectTrigger = todayReselect,
                            actions = TodayScheduleActions(
                                onOpenAddCourse = onOpenAddCourse,
                                onOpenConversion = onSyncPortalSchedule,
                                onOpenStyleSettings = { onNavigateSubRoute(DesktopRoute.STYLE_SETTINGS) },
                                onOpenManageTables = { onNavigateSubRoute(DesktopRoute.MANAGE_TABLES) },
                                onOpenExamSchedule = { onNavigateSubRoute(DesktopRoute.EXAM) },
                                onOpenCampusMap = { onNavigateSubRoute(DesktopRoute.CAMPUSMAP) },
                                onRefreshDailyQuote = onRefreshDailyQuote,
                            ),
                        )

                        1 -> WeeklyScheduleContent(
                            uiState = WeeklyScheduleContentState(
                                style = scheduleStyle,
                                showWeekends = showWeekends,
                                totalWeeks = totalWeeks,
                                timeSlots = timeSlots,
                                courseCache = mapOf(pagerMonday.toString() to mergedWeek),
                                currentMergedCourses = mergedWeek,
                                isSemesterSet = true,
                                semesterStartDate = semesterStart,
                                firstDayOfWeek = activeTable?.firstDayOfWeek ?: DayOfWeek.MONDAY.isoDayNumber,
                                currentWeekNumber = currentWeekNumber,
                                pagerMondayDate = pagerMonday,
                                currentSectionIndex = 2,
                            ),
                            contentBackdrop = scheduleBackdrop,
                            actions = WeeklyScheduleActions(
                                onUpdatePagerDate = { pagerMonday = it },
                                onOpenAddCourse = { onOpenAddCourse() },
                                onOpenConversion = onSyncPortalSchedule,
                                onOpenStyleSettings = { onNavigateSubRoute(DesktopRoute.STYLE_SETTINGS) },
                                onOpenManageTables = { onNavigateSubRoute(DesktopRoute.MANAGE_TABLES) },
                                onOpenCampusMap = { onNavigateSubRoute(DesktopRoute.CAMPUSMAP) },
                                onOpenExamSchedule = { onNavigateSubRoute(DesktopRoute.EXAM) },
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
                                    onClick = {
                                        onToggleDark(!darkTheme)
                                        ToastManager.show(if (!darkTheme) "已切换深色模式" else "已切换浅色模式")
                                    },
                                    backdrop = backdrop,
                                    icon = vectorResource(Res.drawable.wb_sunny_24px),
                                    contentDescription = "切换深浅色模式",
                                    backdropAlpha = backdropAlpha,
                                    shadowAlpha = shadowAlpha,
                                )
                            },
                            actions = ServiceHubActions(
                                onNavigate = ::handleServiceTarget,
                                onBulletinItemClick = { onNavigateSubRoute(DesktopRoute.BULLETIN) },
                                onBulletinRetry = { ToastManager.show("已刷新公告") },
                                onMarkExpressPickedUp = { id ->
                                    scope.launch { runtime.expressRepository.markParcelPickedUp(id) }
                                },
                                onRefreshWeather = {
                                    scope.launch { runtime.weatherRepository.refresh(force = true) }
                                },
                                onEnsureWeatherRadarLoaded = {
                                    scope.launch { runtime.weatherRepository.ensureRadarLoaded() }
                                },
                                onFetchRadarTileBytes = { url ->
                                    runtime.weatherRepository.fetchCachedTileBytes(url)
                                },
                                onConsumeLastAddedCardEvent = { lastAddedCardEvent = null },
                                onSaveLayoutOrder = { items ->
                                    scope.launch { runtime.serviceLayoutRepository.saveOrder(items) }
                                },
                                onResizeLayoutItem = { id, span ->
                                    scope.launch { runtime.serviceLayoutRepository.resizeItem(id, span) }
                                },
                                onRemoveLayoutItem = { id ->
                                    scope.launch { runtime.serviceLayoutRepository.removeItem(id) }
                                },
                                onAddFunctionalCard = { type, span ->
                                    scope.launch {
                                        val created = runtime.serviceLayoutRepository.addFunctionalCard(type, span)
                                        if (created != null) {
                                            lastAddedCardEvent = created.id to currentTimeMillis()
                                        }
                                    }
                                },
                                onAddSectionHeader = { presetKey, customTitle ->
                                    scope.launch {
                                        val created = runtime.serviceLayoutRepository.addSectionHeader(presetKey, customTitle)
                                        lastAddedCardEvent = created.id to currentTimeMillis()
                                    }
                                },
                                onRenameSectionHeader = { id, newTitle ->
                                    scope.launch { runtime.serviceLayoutRepository.renameSectionHeader(id, newTitle) }
                                },
                                onApplyLayoutPreset = { preset ->
                                    scope.launch { runtime.serviceLayoutRepository.applyPreset(preset) }
                                },
                                onExportLayoutShareCode = { runtime.serviceLayoutRepository.exportShareCode() },
                                onImportLayoutShareCode = { raw, cb ->
                                    scope.launch {
                                        val ok = runtime.serviceLayoutRepository.importShareCode(raw)
                                        cb(ok)
                                    }
                                },
                                onResetLayoutToDefault = {
                                    scope.launch { runtime.serviceLayoutRepository.resetToDefault() }
                                },
                            ),
                        )

                        3 -> SettingsContent(
                            uiState = SettingsContentUiState(
                                dailyAutoSyncSchedule = true,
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
                            headerCard = {
                                SharedPortalPassportCard(
                                    portalState = portalState,
                                    profile = portalProfile,
                                    statusPillText = if (portalState is PortalBindingState.Bound) "KMP 免密" else null,
                                    onClick = onOpenPortalAccount,
                                )
                            },
                            actions = SettingsContentActions(
                                onOpenManageCourseTables = { onNavigateSubRoute(DesktopRoute.MANAGE_TABLES) },
                                onOpenCourseManagement = { onNavigateSubRoute(DesktopRoute.COURSE_MANAGEMENT) },
                                onOpenQuickActions = { onNavigateSubRoute(DesktopRoute.QUICK_ACTIONS) },
                                onShowWeekendsChanged = onShowWeekendsChanged,
                                onShowNonCurrentWeekChanged = onShowNonCurrentWeekChanged,
                                onShowExamsInScheduleChanged = onShowExamsInScheduleChanged,
                                onOpenThemeSettings = { onNavigateSubRoute(DesktopRoute.THEME_SETTINGS) },
                                onOpenStyleSettings = { onNavigateSubRoute(DesktopRoute.STYLE_SETTINGS) },
                                onStartScreenChanged = onStartScreenChanged,
                                onOpenBackupAndRestore = { onNavigateSubRoute(DesktopRoute.BACKUP) },
                                onOpenMoreOptions = { onNavigateSubRoute(DesktopRoute.MORE_OPTIONS) },
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopManageTablesScreen(
    scheduleState: MultiplatformScheduleState,
    onSwitchTable: (String) -> Unit,
    onCreateTable: (String) -> Unit,
    onRenameTable: (String, String) -> Unit,
    onDeleteTable: (String) -> Unit,
    onBack: () -> Unit,
) {
    val tables = remember(scheduleState.tables) {
        scheduleState.tables.map { CourseTableSummaryItem(it.id, it.name) }
    }
    ManageCourseTablesContent(
        courseTables = tables,
        currentActiveTableId = scheduleState.activeTableId,
        onSwitchCourseTable = onSwitchTable,
        onCreateNewCourseTable = onCreateTable,
        onRenameCourseTable = onRenameTable,
        onDeleteCourseTable = onDeleteTable,
        onBack = onBack,
    )
}

@Composable
private fun DesktopCourseManagementScreen(
    scheduleState: MultiplatformScheduleState,
    onAddCourse: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onBack: () -> Unit,
) {
    val courses = remember(scheduleState.activeCourses) {
        scheduleState.activeCourses
            .groupBy { it.name }
            .map { (name, list) -> CourseNameSummaryItem(name, list.size) }
            .sortedBy { it.name }
    }
    CourseNameListContent(
        courses = courses,
        onAddCourse = onAddCourse,
        onOpenCourseDetail = onOpenDetail,
        onBack = onBack,
    )
}

@Composable
private fun DesktopCourseDetailScreen(
    courseName: String,
    scheduleState: MultiplatformScheduleState,
    onDeleteInstanceIds: (Set<String>) -> Unit,
    onEditCourse: (String) -> Unit,
    onBack: () -> Unit,
) {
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
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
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
            if (selectedIds.isNotEmpty()) {
                onDeleteInstanceIds(selectedIds)
            }
            selectedIds = emptySet()
            selectionMode = false
        },
        onEditCourse = onEditCourse,
        onBack = onBack,
    )
}

@Composable
private fun DesktopTimeScheduleDemo(
    onEditSingle: () -> Unit,
    onEditCombo: () -> Unit,
    onBack: () -> Unit,
) {
    var selectedId by remember { mutableStateOf("ts1") }
    val items = listOf(
        TimeScheduleOptionItem("ts1", "南信大标准作息（夏季）", SharedScheduleType.PUBLIC, selectedId == "ts1", true, "2026-09-01"),
        TimeScheduleOptionItem("ts2", "南信大冬季作息", SharedScheduleType.PUBLIC, selectedId == "ts2", true, "2026-11-01"),
        TimeScheduleOptionItem("ts3", "冬夏自动切换组合", SharedScheduleType.COMBO, selectedId == "ts3", true, null),
    )
    TimeScheduleManagementContent(
        items = items,
        onBindTimeSchedule = { selectedId = it.id },
        onEditSingleSchedule = { _, _, _ -> onEditSingle() },
        onEditComboSchedule = { _, _ -> onEditCombo() },
        onBack = onBack,
    )
}

@Composable
private fun DesktopSingleScheduleEditDemo(onBack: () -> Unit) {
    var name by remember { mutableStateOf("南信大标准作息") }
    val slots = remember {
        listOf(
            ScheduleTimeSlotModel(1, "08:00", "08:45"),
            ScheduleTimeSlotModel(2, "08:55", "09:40"),
            ScheduleTimeSlotModel(3, "10:10", "10:55"),
            ScheduleTimeSlotModel(4, "11:05", "11:50"),
        )
    }
    SingleScheduleEditContent(
        isNew = false,
        name = name,
        initialSlots = slots,
        isDataLoaded = true,
        defaultClassDuration = 45,
        defaultBreakDuration = 10,
        onNameChange = { name = it },
        onSave = { n, _ ->
            ToastManager.show("已保存作息「$n」")
            onBack()
        },
        onBack = onBack,
    )
}

@Composable
private fun DesktopComboScheduleEditDemo(onBack: () -> Unit) {
    var name by remember { mutableStateOf("冬夏自动切换组合") }
    var baseId by remember { mutableStateOf("ts1") }
    var rules by remember { mutableStateOf(listOf(ComboRuleEntry("r1", "南信大冬季作息"))) }
    ComboScheduleEditContent(
        isNew = false,
        name = name,
        baseTimeTableId = baseId,
        availablePublicTables = listOf(
            ComboBaseTableOption("ts1", "南信大标准作息"),
            ComboBaseTableOption("ts2", "南信大冬季作息"),
        ),
        rules = rules,
        onNameChange = { name = it },
        onBaseTableChange = { baseId = it },
        onAddRule = { rules = rules + ComboRuleEntry("r_${currentTimeMillis()}", "南信大冬季作息") },
        onRemoveRule = { idx -> rules = rules.filterIndexed { i, _ -> i != idx } },
        onSave = {
            ToastManager.show("已保存组合作息「$name」")
            onBack()
        },
        onBack = onBack,
    )
}

@Composable
private fun DesktopTweakScheduleDemo(onBack: () -> Unit) {
    val today = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date }
    var mode by remember { mutableStateOf(SharedTweakMode.EXCHANGE) }
    var fromDate by remember { mutableStateOf(today) }
    var toDate by remember { mutableStateOf(today.plus(1, DateTimeUnit.DAY)) }
    TweakScheduleContent(
        state = TweakScheduleContentState(
            courseTables = listOf(CourseTableSummaryItem("t1", "2026-2027 第一学期")),
            selectedCourseTableId = "t1",
            tweakMode = mode,
            fromDate = fromDate,
            toDate = toDate,
            fromCourseCount = 3,
            toCourseCount = 2,
        ),
        actions = TweakScheduleContentActions(
            onTweakModeChanged = { mode = it },
            onFromDateSelected = { fromDate = it },
            onToDateSelected = { toDate = it },
            onMoveCourses = { ToastManager.show("调课演示执行成功") },
        ),
        onBack = onBack,
    )
}

@Composable
private fun DesktopQuickDeleteDemo(onBack: () -> Unit) {
    var days by remember { mutableStateOf(setOf(1)) }
    var weeks by remember { mutableStateOf(setOf(1, 2)) }
    val previews = remember(days, weeks) {
        if (days.isEmpty() || weeks.isEmpty()) emptyList()
        else weeks.sorted().flatMap { w ->
            days.sorted().map { d ->
                QuickDeletePreviewItem("k_${w}_$d", "大气物理学", w, d, 1, 2)
            }
        }
    }
    QuickDeleteContent(
        state = QuickDeleteContentState(
            selectedDays = days,
            selectedWeeks = weeks,
            affectedCourses = previews,
        ),
        actions = QuickDeleteContentActions(
            onToggleDay = { d -> days = if (d in days) days - d else days + d },
            onSelectAllDays = { days = (1..7).toSet() },
            onClearFilters = { days = emptySet(); weeks = emptySet() },
            onToggleWeek = { w -> weeks = if (w in weeks) weeks - w else weeks + w },
            onExecuteDelete = { ToastManager.show("批量删除演示完成（${previews.size} 条）") },
        ),
        onBack = onBack,
    )
}

@Composable
private fun DesktopBackupDemo(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var uiState by remember {
        mutableStateOf(
            BackupContentUiState(
                baseUrl = "https://dav.jianguoyun.com/dav/",
                username = "demo@nuist.edu.cn",
                hasSavedPassword = true,
            ),
        )
    }
    BackupContent(
        uiState = uiState,
        actions = BackupContentActions(
            onTestConnection = { url, user, password, path ->
                uiState = uiState.copy(isTesting = true, testStatus = BackupTestStatus.Idle)
                scope.launch {
                    val config = WebDavConfig(url, user, password, path)
                    val dav = WebDavClient(config)
                    val ok = try { dav.ensureRootDirectoryExists() } finally { dav.close() }
                    uiState = uiState.copy(
                        baseUrl = url, username = user, rootPath = path,
                        hasSavedPassword = ok, isTesting = false,
                        testStatus = if (ok) BackupTestStatus.Success else BackupTestStatus.Error("无法创建 WebDAV 备份目录"),
                    )
                    ToastManager.show(if (ok) "WebDAV 连接成功" else "WebDAV 连接失败")
                }
            },
            onDisconnect = { uiState = uiState.copy(hasSavedPassword = false, testStatus = BackupTestStatus.Idle) },
            onBackupToWebDav = { ToastManager.show("WebDAV 云端备份演示完成") },
            onRestoreFromWebDav = { ToastManager.show("WebDAV 云端恢复演示完成") },
        ),
        onBack = onBack,
    )
}

@Composable
private fun DesktopLiveBusMap(
    busRepo: BusRepository,
    mapClient: CampusMapClient,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val tileCache = remember { ConcurrentHashMap<String, ImageBitmap>() }
    val missingTiles = remember { ConcurrentHashMap.newKeySet<String>() }
    var tileRevision by remember { mutableIntStateOf(0) }
    var mapState by remember { mutableStateOf(BusMapUiState(loading = true)) }

    fun requestTiles(coords: List<TileCoord>) {
        coords.forEach { coord ->
            val key = coord.cacheKey
            if (tileCache.containsKey(key) || key in missingTiles) return@forEach
            scope.launch {
                val bytes = runCatching { mapClient.fetchTileBytes(coord) }.getOrNull()
                if (bytes == null) {
                    missingTiles.add(key)
                } else {
                    decodeImageBitmap(bytes)?.let { img ->
                        tileCache[key] = img
                        tileRevision++
                    }
                }
            }
        }
    }

    suspend fun refreshBus() {
        mapState = mapState.copy(loading = true)
        runCatching { busRepo.fetchSnapshot() }
            .onSuccess { snap -> mapState = BusMapUiState(snapshot = snap, loading = false) }
            .onFailure { err -> mapState = mapState.copy(loading = false, error = err.message ?: "刷新失败") }
    }

    LaunchedEffect(Unit) {
        val overview = buildList {
            for (tx in 2..9) for (ty in 7..11) add(TileCoord(CampusMapProjection.MIN_ZOOM, tx, ty))
        }
        requestTiles(overview)
        while (isActive) {
            refreshBus()
            delay(5_000L)
        }
    }

    BusMapContent(
        mapState = mapState,
        tileRevision = tileRevision,
        peekTileImage = { coord -> tileCache[coord.cacheKey] },
        onRequestTiles = ::requestTiles,
        onRefresh = { scope.launch { refreshBus() } },
        onBack = onBack,
    )
}

@Composable
private fun DesktopExamDemo(
    portalBound: Boolean,
    portalSession: KtorPortalSession,
    onOpenPortalAccount: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var state by remember {
        mutableStateOf(
            ExamScheduleState(
                snapshot = ExamScheduleSnapshot(
                    semesterName = "2026-2027 第一学期",
                    exams = listOf(
                        ExamRecord("1", "MATH101", "高等数学（上）", "2027-01-08", "09:00", "11:00", "明德楼 N201", "座位号 18"),
                        ExamRecord("2", "CS204", "数据结构与算法", "2027-01-11", "14:00", "16:00", "学科1号楼 S305", "闭卷"),
                    ),
                ),
                status = ExamScheduleStatus.Success,
            ),
        )
    }
    fun refreshReal() {
        if (!portalBound) {
            ToastManager.show("未绑定统一门户，当前显示预览数据")
            return
        }
        scope.launch {
            state = state.copy(loading = true, error = null, status = ExamScheduleStatus.Loading)
            portalSession.fetchExamSchedule()
                .onSuccess { snap ->
                    state = ExamScheduleState(
                        snapshot = snap,
                        loading = false,
                        status = if (snap.exams.isEmpty()) ExamScheduleStatus.Empty else ExamScheduleStatus.Success,
                    )
                    ToastManager.show("已同步 ${snap.exams.size} 场考试安排")
                }
                .onFailure { err ->
                    state = state.copy(loading = false, error = err.message ?: "刷新失败", status = ExamScheduleStatus.Error)
                    ToastManager.show(err.message ?: "考试安排同步失败")
                }
        }
    }
    LaunchedEffect(portalBound) {
        if (portalBound) refreshReal()
    }
    ExamScheduleContent(
        state = state,
        onRefresh = ::refreshReal,
        onOpenPortalAccount = onOpenPortalAccount,
        onBack = onBack,
    )
}

@Composable
private fun DesktopClassroomDemo(onBack: () -> Unit) {
    val buildings = remember {
        listOf(CampusBuilding("MD", "明德楼"), CampusBuilding("WD", "文德楼"), CampusBuilding("SX", "尚贤楼"))
    }
    var uiState by remember {
        mutableStateOf(
            FreeClassroomUiState(
                buildings = buildings,
                selectedBuilding = buildings.first(),
                classrooms = listOf(
                    ClassroomOccupancy(name = "明德N101", floor = 1, seats = 120, roomType = "多媒体", occupiedPeriods = setOf(3, 4, 7, 8)),
                    ClassroomOccupancy(name = "明德N204", floor = 2, seats = 80, roomType = "普通教室", occupiedPeriods = setOf(1, 2, 5, 6)),
                    ClassroomOccupancy(name = "明德S302", floor = 3, seats = 60, roomType = "智慧教室", occupiedPeriods = emptySet()),
                ),
                week = 16,
            ),
        )
    }
    FreeClassroomContent(
        state = uiState,
        onSelectDate = { uiState = uiState.copy(date = it) },
        onSelectBuilding = { uiState = uiState.copy(selectedBuilding = it) },
        onTogglePeriodGroup = { idx ->
            val next = if (idx in uiState.selectedPeriodGroupIndices) {
                uiState.selectedPeriodGroupIndices - idx
            } else {
                uiState.selectedPeriodGroupIndices + idx
            }
            uiState = uiState.copy(selectedPeriodGroupIndices = next)
        },
        onSelectFloor = { uiState = uiState.copy(selectedFloor = it) },
        onRefresh = { ToastManager.show("空教室预览已刷新") },
        onOpenPortalAccount = {},
        onBack = onBack,
    )
}

@Composable
private fun DesktopLibraryDemo(
    client: com.wild0408.nanxinshiguang.feature.library.data.LibraryPublicClient,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var uiState by remember {
        mutableStateOf(
            LibraryUiState(
                query = "Kotlin",
                hasSearched = true,
                searchTotal = 2,
                searchResults = listOf(
                    LibraryBookSummary(
                        bibId = "b1",
                        title = "Kotlin 实战（第 2 版）",
                        author = "Dmitry Jemerov",
                        publisher = "人民邮电出版社",
                        pubYear = "2024",
                        callNumber = "TP312.8/K87",
                        totalCopies = 4,
                        availableCopies = 2,
                    ),
                    LibraryBookSummary(
                        bibId = "b2",
                        title = "现代操作系统",
                        author = "Andrew S. Tanenbaum",
                        publisher = "机械工业出版社",
                        pubYear = "2023",
                        callNumber = "TP316/T16",
                        totalCopies = 6,
                        availableCopies = 3,
                    ),
                ),
            ),
        )
    }
    LibraryContent(
        uiState = uiState,
        isTunnelConnecting = false,
        onSelectTab = { uiState = uiState.copy(activeTab = it) },
        onUpdateQuery = { uiState = uiState.copy(query = it) },
        onSelectField = { uiState = uiState.copy(field = it) },
        onSubmitSearch = {
            scope.launch {
                client.search(uiState.query, uiState.field).onSuccess { page ->
                    uiState = uiState.copy(
                        hasSearched = true,
                        searchResults = page.items,
                        searchTotal = page.total,
                    )
                    ToastManager.show("找到 ${page.total} 条馆藏记录")
                }.onFailure { ToastManager.show(it.message ?: "图书馆检索失败") }
            }
        },
        onLoadMoreSearch = {},
        onRefreshLoans = {},
        onLoadMoreLoans = {},
        onOpenBookDetail = { _, title -> ToastManager.show("预览详情：$title") },
        onDismissBookDetail = { uiState = uiState.copy(detailSheet = null) },
        onOpenPortalBind = {},
        onBack = onBack,
    )
}

@Composable
private fun DesktopElectricityDemo(onBack: () -> Unit) {
    val now = remember { currentTimeMillis() }
    val dayMs = 24L * 3600_000L
    val state = remember {
        ElectricityUiState(
            isInitializing = false,
            isConfigured = true,
            isLoggedIn = true,
            selectedCampus = ElectricityLocation("校本部", "1"),
            selectedBuilding = ElectricityLocation("沁园 12 栋", "12"),
            selectedRoom = ElectricityLocation("408 室", "408"),
            balance = 42.65,
            lastUpdated = now,
            history = listOf(
                now - 6 * dayMs to 68.4,
                now - 5 * dayMs to 63.1,
                now - 4 * dayMs to 58.6,
                now - 3 * dayMs to 54.0,
                now - 2 * dayMs to 49.8,
                now - 1 * dayMs to 45.9,
                now to 42.65,
            ),
        )
    }
    ElectricityCenterContent(
        state = state,
        onBack = onBack,
        onEditConfiguration = { ToastManager.show("编辑宿舍配置") },
        onRefresh = { ToastManager.show("电费预览已刷新") },
        onLoginAndLoadCampuses = {},
        onSelectCampus = {},
        onSelectBuilding = {},
        onSelectRoom = {},
        onSaveAndQuery = {},
    )
}

@Composable
private fun DesktopGradeDemo(
    portalBound: Boolean,
    portalSession: KtorPortalSession,
    onOpenPortalAccount: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val now = remember { currentTimeMillis() }
    var detailsMode by remember { mutableStateOf(false) }
    var records by remember {
        mutableStateOf(
            listOf(
                GradeRecord("1", "数据结构与算法", "专业必修", "4.0", "94", "4.4", "2026-2027-1", teacher = "张教授"),
                GradeRecord("2", "高等数学（上）", "公共必修", "5.5", "91", "4.1", "2026-2027-1", teacher = "李教授"),
                GradeRecord("3", "大学英语（三）", "公共必修", "3.0", "88", "3.8", "2026-2027-1", teacher = "王老师"),
            ),
        )
    }
    val gradeState = remember(records) {
        val semesters = records.map { it.semester }.distinct().sortedDescending().ifEmpty { listOf("2026-2027-1") }
        val sem = semesters.first()
        val summaries = semesters.associateWith { s -> summarizeGradeRecords(records.filter { it.semester == s }, s) }
        GradeCenterUiState(
            semesters = semesters,
            selectedSemester = sem,
            summary = summaries[sem] ?: summarizeGradeRecords(records, sem),
            records = records,
            semesterSummaries = summaries,
        )
    }
    var academicState by remember(now) {
        mutableStateOf(
            AcademicSummaryUiState(
                portalBound = true,
                loading = false,
                summary = AcademicSummary(
                    studentId = "202483290001",
                    requiredCredits = "160",
                    earnedCredits = "98.5",
                    averageGradePoint = "4.12",
                    gpa = "4.18",
                    averageScore = "91.2",
                    weightedAverageScore = "91.6",
                    classRank = "3/36",
                    majorRank = "12/210",
                    passRate = "1.0",
                    creditProgress = "61.6%",
                    fetchedAt = now,
                ),
            ),
        )
    }
    var syncState by remember { mutableStateOf(GradeSyncUiState()) }
    fun refreshRealGrades() {
        if (!portalBound) {
            ToastManager.show("未绑定统一门户，当前显示预览数据")
            return
        }
        scope.launch {
            syncState = syncState.copy(loading = true, errorMessage = null)
            portalSession.fetchAcademicSummary().onSuccess { sum ->
                academicState = AcademicSummaryUiState(portalBound = true, loading = false, summary = sum)
            }
            portalSession.fetchGrades()
                .onSuccess { list ->
                    if (list.isNotEmpty()) records = list
                    ToastManager.show("已同步 ${list.size} 条真实成绩记录")
                }
                .onFailure { err -> ToastManager.show(err.message ?: "成绩同步失败") }
            syncState = syncState.copy(loading = false)
        }
    }
    LaunchedEffect(portalBound) {
        if (portalBound) refreshRealGrades()
    }
    val laborState = remember(now) {
        LaborScoreState(
            status = LaborScoreStatus.Success,
            score = LaborScore(
                official = LaborOfficialResult("18", "20", "15", "22", "12", "10", "85.0", "是", "2026-12-10", "是", "2026-12-12"),
                liveLife = "20",
                liveService = "15",
                liveMajor = null,
                fetchedAt = now,
            ),
        )
    }
    val innovationState = remember(now) {
        InnovationCreditState(
            status = InnovationCreditStatus.Success,
            snapshot = InnovationCreditSnapshot(
                totalScore = "4.5",
                gradeText = "合格",
                items = listOf(
                    InnovationCreditItem("全国大学生计算机设计大赛省一等奖", "2026-08", "学科竞赛", "省级", "一等奖", "2.5", "2.5", "2026秋", "已通过"),
                    InnovationCreditItem("校级大学生创新创业训练项目结题", "2026-06", "科研创新", "校级", "优秀", "2.0", "2.0", "2026春", "已通过"),
                ),
                fetchedAtMillis = now,
            ),
        )
    }
    GradeCenterContent(
        details = detailsMode,
        effectiveUiState = gradeState,
        syncState = syncState,
        academicState = academicState,
        laborState = laborState,
        innovationState = innovationState,
        onRefreshAll = ::refreshRealGrades,
        onRefreshGrades = ::refreshRealGrades,
        onRefreshLabor = { ToastManager.show("劳动积分直连将于后续阶段开放") },
        onOpenPortalAccount = onOpenPortalAccount,
        onOpenGradeDetails = { detailsMode = true },
        onOpenLaborDetails = { ToastManager.show("可在移动端查看劳动积分详情") },
        onOpenInnovationDetails = { ToastManager.show("可在移动端查看双创学分详情") },
        onBack = { if (detailsMode) detailsMode = false else onBack() },
    )
}

@Composable
private fun DesktopPocketUniDemo(onBack: () -> Unit) {
    var uiState by remember {
        mutableStateOf(
            PocketUniUiState(
                activitiesTotal = 2,
                activities = listOf(
                    PocketUniActivityItem(101L, "南信大人工智能前沿学术讲座", "", 0.5, 0.5, 200, "2026-12-26 14:00", "2026-12-26 16:00", "进行中", "2 天后开始"),
                    PocketUniActivityItem(102L, "气象谷冬季校园志愿服务", "", 1.0, 1.0, 80, "2026-12-28 09:00", "2026-12-28 11:30", "未开始", "4 天后开始"),
                ),
            ),
        )
    }
    val profile = remember {
        PocketUniUserProfile(username = "202483290001", realname = "林拾光", degreeName = "本科生", roleAliasName = "学生")
    }
    val summary = remember {
        PocketUniCreditSummary(totalCredit = 12.5, activityCredit = 9.5, applyCredit = 3.0, rank = 128, overPercent = 91.4, level = "A")
    }
    PocketUniContent(
        authState = PocketUniAuthState.LoggedIn(
            username = "202483290001",
            sid = PocketUniConstants.NUIST_SID,
            hasPassword = true,
        ),
        profile = profile,
        creditSummary = summary,
        uiState = uiState,
        actions = PocketUniActions(
            onSelectTab = { uiState = uiState.copy(activeTab = it) },
            onSelectCreditSubTab = { uiState = uiState.copy(creditSubTab = it) },
            onUpdateActivityQuery = { uiState = uiState.copy(activityQuery = it) },
            onSelectActivitySort = { uiState = uiState.copy(activitySort = it) },
            onSelectMyActivityType = { uiState = uiState.copy(myActivityType = it) },
            onRefreshCurrentTab = { ToastManager.show("PU 第二课堂预览已刷新") },
            onOpenActivityDetail = { _, title -> ToastManager.show("活动：$title") },
        ),
        onBack = onBack,
    )
}

@Composable
private fun DesktopBookingDemo(onBack: () -> Unit) {
    var uiState by remember {
        mutableStateOf(
            CampusBookingUiState(
                portalBound = true,
                venuePreviews = mapOf(
                    "badminton" to BookingVenueAvailabilityPreview(
                        eventId = "badminton",
                        primaryDate = "2026-12-23",
                        primaryAvailable = 6,
                    ),
                ),
            ),
        )
    }
    CampusBookingContent(
        uiState = uiState,
        actions = CampusBookingActions(
            onSelectTab = { uiState = uiState.copy(activeTab = it) },
            onToggleSecondaryCampus = { uiState = uiState.copy(secondaryCampusExpanded = !uiState.secondaryCampusExpanded) },
            onSelectMyBookingFilter = { uiState = uiState.copy(myBookingFilter = it) },
            onOpenVenue = { ToastManager.show("场馆：${it.name}（需绑定统一门户拉取实时槽位）") },
            onRefreshCurrentView = { ToastManager.show("场馆预约预览已刷新") },
        ),
        onOpenPortalBind = {},
        onBack = onBack,
    )
}

@Composable
private fun DesktopCampusCardDemo(onBack: () -> Unit) {
    val now = remember { currentTimeMillis() }
    var state by remember {
        mutableStateOf(
            CampusCardUiState(
                initialized = true,
                card = CampusCardAccount(
                    account = "202483290001",
                    cardName = "南信大校园一卡通",
                    elecAccAmtFen = 12860L,
                    bankAcc = "6222021001123456",
                ),
                billLastSyncedAt = now,
                billSummary = CampusCardTurnoverCount(expensesFen = 34250L, incomeFen = 40000L),
                bills = listOf(
                    CampusCardBillItem("ord1", "中苑第一食堂二楼风味窗", 1450L, false, "校园卡消费", "2026-12-22 12:18", "2026-12-22", "午餐", "", "", "POS01", 12860L),
                    CampusCardBillItem("ord2", "西苑超市便利店", 680L, false, "校园卡消费", "2026-12-21 19:42", "2026-12-21", "饮品", "", "", "POS09", 14310L),
                    CampusCardBillItem("ord3", "电子账户银行卡直充", 10000L, true, "银行卡充值", "2026-12-20 08:30", "2026-12-20", "充值", "", "", "", 14990L),
                ),
                billsTotal = 3,
                billsNextPage = 0,
                statsSummary = CampusCardTurnoverCount(expensesFen = 34250L, incomeFen = 40000L),
                trendPoints = listOf(
                    CampusCardTrendPoint("12-17", "17日", 24.5, 0.0),
                    CampusCardTrendPoint("12-18", "18日", 31.2, 0.0),
                    CampusCardTrendPoint("12-19", "19日", 19.8, 0.0),
                    CampusCardTrendPoint("12-20", "20日", 28.0, 100.0),
                    CampusCardTrendPoint("12-21", "21日", 22.6, 0.0),
                    CampusCardTrendPoint("12-22", "22日", 14.5, 0.0),
                ),
                expenseCategories = listOf(
                    CampusCardCategoryStat("1", "食堂餐饮", 248.5),
                    CampusCardCategoryStat("2", "校园商超", 56.0),
                    CampusCardCategoryStat("3", "洗浴水电", 38.0),
                ),
            ),
        )
    }
    CampusCardContent(
        state = state,
        actions = CampusCardActions(
            onConsumeToast = { state = state.copy(toastMessage = null) },
            onRefreshAll = { ToastManager.show("一卡通演示数据已刷新") },
            onSwitchTab = { state = state.copy(activeTab = it) },
            onUpdateSearchQuery = { state = state.copy(searchQuery = it) },
            onClearSearch = { state = state.copy(searchQuery = "") },
            onToggleFilterByMonth = { state = state.copy(filterByMonth = it) },
            onSetStatsYearly = { state = state.copy(statsYearly = it) },
        ),
        onOpenPortalBind = {},
        onBack = onBack,
    )
}

@Composable
private fun DesktopLiveCampusMap(
    mapClient: CampusMapClient,
    onOpenBus: () -> Unit,
    onOpenClassroom: () -> Unit,
    onOpenSevenMa: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val tileCache = remember { ConcurrentHashMap<String, ImageBitmap>() }
    val missingTiles = remember { ConcurrentHashMap.newKeySet<String>() }
    var tileRevision by remember { mutableIntStateOf(0) }
    var uiState by remember { mutableStateOf(CampusMapUiState(isLoadingPois = true)) }

    fun requestTiles(coords: List<TileCoord>) {
        coords.forEach { coord ->
            val key = coord.cacheKey
            if (tileCache.containsKey(key) || key in missingTiles) return@forEach
            scope.launch {
                val bytes = runCatching { mapClient.fetchTileBytes(coord) }.getOrNull()
                if (bytes == null) {
                    missingTiles.add(key)
                } else {
                    decodeImageBitmap(bytes)?.let { img ->
                        tileCache[key] = img
                        tileRevision++
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val overview = buildList {
            for (tx in 2..9) for (ty in 7..11) add(TileCoord(CampusMapProjection.MIN_ZOOM, tx, ty))
        }
        requestTiles(overview)
        val pois = runCatching { mapClient.fetchMainCampusPois() }.getOrDefault(emptyList())
        uiState = uiState.copy(allPois = pois, isLoadingPois = false)
    }

    CampusMapContent(
        uiState = uiState,
        tileRevision = tileRevision,
        peekTileImage = { coord -> tileCache[coord.cacheKey] },
        actions = CampusMapActions(
            onRequestTiles = ::requestTiles,
            onSelectPoi = { poi -> uiState = uiState.copy(selectedPoi = poi, selectedPoiPhotoBytes = null) },
            onUpdateSearchQuery = { q -> uiState = uiState.copy(searchQuery = q) },
            onClearSearch = { uiState = uiState.copy(searchQuery = "") },
            onSelectGroup = { g -> uiState = uiState.copy(selectedGroup = g) },
            onSetFollowingLocation = { f -> uiState = uiState.copy(isFollowingLocation = f) },
            onSetShowPoiMarkers = { s -> uiState = uiState.copy(showPoiMarkers = s) },
            onToggleBusLayer = { uiState = uiState.copy(showBusLayer = !uiState.showBusLayer) },
            onToggleSevenMaLayer = { uiState = uiState.copy(showSevenMaLayer = !uiState.showSevenMaLayer) },
            onToggleExpressLayer = { uiState = uiState.copy(showExpressLayer = !uiState.showExpressLayer) },
            onLocateMe = { ToastManager.show("桌面端暂不支持 GPS 硬件定位") },
            onConsumeToast = { uiState = uiState.copy(toastMessage = null) },
            onOpenBusMap = onOpenBus,
            onOpenFreeClassroom = onOpenClassroom,
            onOpenSevenMa = onOpenSevenMa,
            onOpenExternalNav = { poi -> ToastManager.show("外部导航：${poi.title}") },
        ),
        onBack = onBack,
    )
}

@Composable
private fun DesktopExpressScreen(
    expressState: ExpressState,
    expressRepository: ExpressRepository,
    onOpenMap: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var uiState by remember { mutableStateOf(ExpressContentUiState()) }

    ExpressContent(
        expressState = expressState,
        uiState = uiState,
        actions = ExpressActions(
            onBack = onBack,
            onSelectTab = { tab -> uiState = uiState.copy(selectedTab = tab, selectedStation = null) },
            onSelectStation = { st -> uiState = uiState.copy(selectedStation = st) },
            onImportSmsText = { raw, onDone ->
                scope.launch {
                    val result = expressRepository.importFromSmsText(raw)
                    if (result.matchedCount == 0) {
                        ToastManager.show("未识别到取件码")
                        onDone(false)
                    } else {
                        ToastManager.show("已解析导入 ${result.addedCount} 件（重复 ${result.duplicateCount} 件）")
                        onDone(true)
                    }
                }
            },
            onAddManualParcel = { code, station, carrier, onDone ->
                scope.launch {
                    val added = expressRepository.addManualParcel(code, station, carrier)
                    if (added != null) {
                        ToastManager.show("已添加取件码 ${added.pickupCode}")
                        onDone(true)
                    } else {
                        onDone(false)
                    }
                }
            },
            onUpdateParcel = { id, code, station, carrier ->
                scope.launch { expressRepository.updateParcel(id, code, station, carrier) }
            },
            onTogglePickedUp = { target ->
                scope.launch { expressRepository.togglePickedUp(target.id) }
            },
            onMarkStationPickedUp = { station ->
                scope.launch {
                    val count = expressRepository.markStationPickedUp(station)
                    if (count > 0) {
                        ToastManager.show("已核销「$station」共 $count 件包裹")
                    }
                }
            },
            onDeleteParcel = { id ->
                scope.launch { expressRepository.deleteParcel(id) }
            },
            onClearPickedUp = {
                scope.launch { expressRepository.clearPickedUp() }
            },
            onOpenCampusMap = { onOpenMap() },
        ),
    )
}

@Composable
private fun DesktopBulletinDemo(
    client: com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinPublicClient,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val allItems = remember {
        listOf(
            BulletinItem("b1", "关于开展 2026-2027 学年第一学期期末考试安排与考风考纪教育工作的通知", "https://bulletin.nuist.edu.cn/1", "教务处", "2026-12-22", BulletinCategory.TEACHING_EXAM.label),
            BulletinItem("b2", "2027 年寒假放假及学生离校安全温馨提示", "https://bulletin.nuist.edu.cn/2", "党委校长办公室", "2026-12-20", BulletinCategory.OFFICIAL_DOCUMENT.label),
            BulletinItem("b3", "关于 2026 年秋季学期本科生奖学金评审结果公示", "https://bulletin.nuist.edu.cn/3", "学生工作处", "2026-12-18", BulletinCategory.CAMPUS_ACTIVITY.label),
            BulletinItem("b4", "图书馆期末复习周延长开放时间及自习座位预约说明", "https://bulletin.nuist.edu.cn/4", "图书馆", "2026-12-16", BulletinCategory.ACADEMIC_REPORT.label),
        )
    }
    var uiState by remember {
        mutableStateOf(
            BulletinListUiState(
                items = allItems,
                totalCount = allItems.size,
            ),
        )
    }
    fun refresh(category: BulletinCategory = BulletinCategory.ALL) {
        scope.launch {
            runCatching { client.fetch(category) }
                .onSuccess { page ->
                    if (page.items.isNotEmpty()) {
                        uiState = uiState.copy(items = page.items, totalCount = page.totalCount ?: page.items.size)
                        ToastManager.show("已刷新校园公告")
                    } else ToastManager.show("公告列表为空")
                }
                .onFailure { ToastManager.show("公告刷新失败，请检查网络") }
        }
    }
    LaunchedEffect(client) { refresh() }
    BulletinContent(
        uiState = uiState,
        isVpnConnecting = false,
        supportsBackgroundNotify = false,
        actions = BulletinActions(
            onBack = onBack,
            onRefreshCurrentTab = { refresh(BulletinCategory.fromId(uiState.selectedTabId)) },
            onUpdateSearchQuery = { q -> uiState = uiState.copy(searchQuery = q) },
            onSetSearchScope = { s -> uiState = uiState.copy(searchScope = s) },
            onSubmitSearch = {
                val q = uiState.searchQuery.trim()
                val source = uiState.items
                val filtered = if (q.isEmpty()) source else source.filter {
                    it.title.contains(q, ignoreCase = true) || it.publisher.contains(q, ignoreCase = true)
                }
                uiState = uiState.copy(activeSearchQuery = q, items = filtered, totalCount = filtered.size)
            },
            onClearSearch = {
                uiState = uiState.copy(searchQuery = "", activeSearchQuery = "", totalCount = uiState.items.size)
            },
            onSelectTab = { tab ->
                val filtered = when (tab) {
                    BulletinCategory.ALL.id -> uiState.items
                    BULLETIN_TAB_SUBSCRIBED -> uiState.items.filter { item ->
                        uiState.subscription.keywords.any { kw -> item.title.contains(kw, true) }
                    }
                    else -> {
                        val cat = BulletinCategory.fromId(tab)
                        uiState.items.filter { it.categoryLabel == cat.label }
                    }
                }
                uiState = uiState.copy(selectedTabId = tab, items = filtered, totalCount = filtered.size)
                if (tab != BULLETIN_TAB_SUBSCRIBED) refresh(BulletinCategory.fromId(tab))
            },
            onOpenArticle = { item ->
                uiState = uiState.copy(readIds = uiState.readIds + item.id)
                ToastManager.show("已读：${item.title}")
            },
            onSetSubscriptionSheetVisible = { v -> uiState = uiState.copy(subscriptionSheetVisible = v) },
            onToggleCategory = { catId ->
                val sub = uiState.subscription
                val next = if (catId in sub.categoryIds) sub.categoryIds - catId else sub.categoryIds + catId
                uiState = uiState.copy(subscription = sub.copy(categoryIds = next))
            },
            onAddKeyword = { kw ->
                val clean = kw.trim()
                if (clean.isNotEmpty()) {
                    val sub = uiState.subscription
                    uiState = uiState.copy(subscription = sub.copy(keywords = (sub.keywords + clean).distinct()))
                }
            },
            onRemoveKeyword = { kw ->
                val sub = uiState.subscription
                uiState = uiState.copy(subscription = sub.copy(keywords = sub.keywords - kw))
            },
        ),
    )
}

@Composable
private fun DesktopSevenMaDemo(
    mapClient: CampusMapClient,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val tileCache = remember { ConcurrentHashMap<String, ImageBitmap>() }
    val missingTiles = remember { ConcurrentHashMap.newKeySet<String>() }
    var tileRevision by remember { mutableIntStateOf(0) }

    fun requestTiles(coords: List<TileCoord>) {
        coords.forEach { coord ->
            val key = coord.cacheKey
            if (tileCache.containsKey(key) || key in missingTiles) return@forEach
            scope.launch {
                val bytes = runCatching { mapClient.fetchTileBytes(coord) }.getOrNull()
                if (bytes == null) {
                    missingTiles.add(key)
                } else {
                    decodeImageBitmap(bytes)?.let { img ->
                        tileCache[key] = img
                        tileRevision++
                    }
                }
            }
        }
    }

    var overview by remember {
        mutableStateOf(
            SevenMaOverviewState(
                profile = SevenMaUserProfile(
                    userId = 1001L,
                    nickname = "林拾光",
                    phone = "138****0408",
                    schoolName = "南京信息工程大学",
                    balance = "28.50",
                    creditScore = 100,
                    points = 420,
                ),
                cards = listOf(
                    SevenMaRidingCard(
                        id = 1L,
                        title = "南信大校园助力车月卡（30次）",
                        carmodelId = 2,
                        remainTimes = "剩余 18 次",
                        expireTime = "2027-01-15",
                        statusText = "有效",
                    ),
                    SevenMaRidingCard(
                        id = 2L,
                        title = "11月校园骑行次卡",
                        carmodelId = 2,
                        remainTimes = "剩余 0 次",
                        expireTime = "2026-11-30",
                        statusText = "已过期",
                    ),
                ),
                orders = listOf(
                    SevenMaOrderRecord(
                        orderId = 1L,
                        orderSn = "7M2026122201",
                        orderType = 1,
                        carNumber = "882104",
                        orderAmount = "1.50",
                        orderState = 20,
                        paymentName = "次卡抵扣",
                        createdAt = "2026-12-22 08:12",
                        carStartTime = "2026-12-22 08:05",
                    ),
                    SevenMaOrderRecord(
                        orderId = 2L,
                        orderSn = "7M2026122109",
                        orderType = 1,
                        carNumber = "883422",
                        orderAmount = "2.00",
                        orderState = 20,
                        paymentName = "余额支付",
                        createdAt = "2026-12-21 17:45",
                        carStartTime = "2026-12-21 17:36",
                    ),
                ),
            ),
        )
    }
    val sampleCars = remember {
        listOf(
            SevenMaSurroundingCar(
                id = 1L,
                number = "882104",
                longitude = NUIST_CENTER_GCJ_LNG + 0.0006,
                latitude = NUIST_CENTER_GCJ_LAT + 0.0004,
                carmodelId = 2,
                electricity = "86%",
                mileage = "28km",
            ),
            SevenMaSurroundingCar(
                id = 2L,
                number = "883422",
                longitude = NUIST_CENTER_GCJ_LNG - 0.0009,
                latitude = NUIST_CENTER_GCJ_LAT + 0.0003,
                carmodelId = 2,
                electricity = "18%",
                mileage = "5km",
            ),
            SevenMaSurroundingCar(
                id = 3L,
                number = "661098",
                longitude = NUIST_CENTER_GCJ_LNG + 0.0002,
                latitude = NUIST_CENTER_GCJ_LAT - 0.0007,
                carmodelId = 1,
            ),
        )
    }
    var uiState by remember {
        mutableStateOf(
            SevenMaUiState(surroundingCars = sampleCars),
        )
    }

    SevenMaContent(
        authState = SevenMaAuthState.LoggedIn(
            userId = 1001L,
            phoneMasked = "138****0408",
            nickname = "林拾光",
            schoolName = "南京信息工程大学",
        ),
        overviewState = overview,
        uiState = uiState,
        mapTileRevision = tileRevision,
        peekTileImage = { coord -> tileCache[coord.cacheKey] },
        actions = SevenMaActions(
            onBack = onBack,
            onRefreshOverview = { ToastManager.show("7MA 演示数据已刷新") },
            onScanQr = { ToastManager.show("桌面端无摄像头，可使用「输车号」或「附近车辆」") },
            onOpenNearby = { uiState = uiState.copy(showSurroundingSheet = true) },
            onDismissSurroundingCars = { uiState = uiState.copy(showSurroundingSheet = false) },
            onRequestMapTiles = ::requestTiles,
            onSelectOrderType = { type -> overview = overview.copy(selectedOrderType = type) },
            onLookupCar = { num, _ -> ToastManager.show("查询车辆：$num") },
        ),
    )
}
