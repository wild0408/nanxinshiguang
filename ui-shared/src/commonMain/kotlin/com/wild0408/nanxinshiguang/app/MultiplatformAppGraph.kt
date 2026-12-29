package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.navstack.NavStackDirection
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.core.ui.components.ConcurrentMorphController
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformUiHost
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSubscriptionConfig
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContentUiState
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingExperienceMode
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingReleaseConfig
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedVerifyBadgeState
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleState
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed
import com.wild0408.nanxinshiguang.feature.settings.data.MultiplatformAppPrefs
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedCourseScheme
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 跨平台统一应用依赖图与状态容器（对标 KotlinConf / FeedFlow 的 KMP AppGraph）：
 * 消除 `NanxinMultiplatformRoot` 向二级路由宿主与根级弹窗的 25+ 参数透传，
 * 同时保持 100% 纯 Kotlin / Compose Multiplatform，兼容 Android / iOS / Desktop / HarmonyOS NEXT。
 */
@Stable
internal class MultiplatformAppGraph(
    val runtime: MultiplatformRuntime,
    val platformHost: PlatformUiHost,
    val hostInfo: MultiplatformHostInfo,
    val scope: CoroutineScope,
    val morphController: ConcurrentMorphController<SharedRoute>,
) {
    // 响应式领域快照（由根 Composable 每帧同步最新 StateFlow 值）
    var prefs by mutableStateOf(MultiplatformAppPrefs())
    var prefsLoaded by mutableStateOf(false)
    var scheduleState by mutableStateOf(MultiplatformScheduleState())
    var expressState by mutableStateOf(ExpressState())
    var portalState by mutableStateOf<PortalBindingState>(PortalBindingState.Loading)
    var portalProfile by mutableStateOf<PortalUserProfile?>(null)
    var bulletinSubscription by mutableStateOf(BulletinSubscriptionConfig())
    var scheduledReminderCount by mutableIntStateOf(0)
    var wallpaperBitmap by mutableStateOf<ImageBitmap?>(null)
    lateinit var services: CampusServices

    // 导航栈状态
    var subRoutes by mutableStateOf(emptyList<SharedRoute>())
    var navDirection by mutableStateOf(NavStackDirection.Push)
    var lastPoppedRoute by mutableStateOf<SharedRoute?>(null)

    val topRoute: SharedRoute
        get() = subRoutes.lastOrNull() ?: morphController.topRoute ?: SharedRoute.Shell

    // 门户验证 / 同步 / 弹窗状态
    var showPortalBindSheet by mutableStateOf(false)
    var portalVerifying by mutableStateOf(false)
    var portalSyncingSchedule by mutableStateOf(false)
    var portalVerifyBadge by mutableStateOf(SharedVerifyBadgeState.IDLE)
    var portalVerifyDetail by mutableStateOf<String?>(null)
    var pendingImportKeyBytes by mutableStateOf<ByteArray?>(null)
    var showImportKeyPwdDialog by mutableStateOf(false)
    var onboardingReplay by mutableStateOf(false)
    var onboardingLoginContinuation by mutableStateOf<(() -> Unit)?>(null)
    var showQrScanSheet by mutableStateOf(false)
    var expressUiState by mutableStateOf(ExpressContentUiState())

    // 课程编辑 Sheet 草稿状态
    var showCourseSheet by mutableStateOf(false)
    var courseSheetToken by mutableIntStateOf(0)
    var editingOriginalCourseName by mutableStateOf<String?>(null)
    var draftCourseName by mutableStateOf("")
    var draftSchemes by mutableStateOf(emptyList<SharedCourseScheme>())

    val portalBound: Boolean
        get() = portalState is PortalBindingState.Bound

    val themeMode: SharedThemeMode
        get() = SharedThemeMode.entries.firstOrNull { it.name == prefs.themeModeName } ?: SharedThemeMode.LIGHT

    val materialLevel: NexioMaterialLevel
        get() = NexioMaterialLevel.entries.firstOrNull { it.name == prefs.materialLevelName } ?: NexioMaterialLevel.Liquid

    val startScreen: SharedStartScreen
        get() = SharedStartScreen.entries.firstOrNull { it.name == prefs.startScreenName } ?: SharedStartScreen.COURSE_SCHEDULE

    val showOnboarding: Boolean
        get() = prefsLoaded && OnboardingReleaseConfig.shouldShowOnboarding(
            hasCompletedLegacy = prefs.hasCompletedOnboarding,
            completedOnboardingVersion = prefs.completedOnboardingVersion,
            forceReplay = onboardingReplay,
        )

    val onboardingMode: OnboardingExperienceMode
        get() = OnboardingReleaseConfig.resolveMode(
            hasCompletedLegacy = prefs.hasCompletedOnboarding,
            completedOnboardingVersion = prefs.completedOnboardingVersion,
            forceReplay = onboardingReplay,
        )

    val scheduleStyle: ScheduleGridStyleComposed
        get() = ScheduleGridStyleComposed.DEFAULT.copy(
            sectionHeight = prefs.sectionHeightDp.dp,
            courseBlockCornerRadius = prefs.courseCornerRadiusDp.dp,
            courseBlockAlpha = prefs.courseBlockAlpha,
            fontScale = prefs.fontScale,
            hideGridLines = prefs.hideGridLines,
            hideSectionTime = prefs.hideSectionTime,
            hideDateUnderDay = prefs.hideDateUnderDay,
            hideLocation = prefs.hideLocation,
            hideTeacher = prefs.hideTeacher,
            textAlignCenterHorizontal = prefs.textAlignCenterHorizontal,
        )

    fun push(route: SharedRoute) {
        navDirection = NavStackDirection.Push
        lastPoppedRoute = null
        subRoutes = subRoutes + route
    }

    fun pop() {
        if (subRoutes.isNotEmpty()) {
            navDirection = NavStackDirection.Pop
            lastPoppedRoute = subRoutes.last()
            subRoutes = subRoutes.dropLast(1)
        } else if (morphController.hasOpenEntry) {
            morphController.closeTop()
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

    fun syncPortalSchedule(openPortalOnMissing: Boolean = true) {
        if (runtime.portalCredentialRepository.state.value !is PortalBindingState.Bound) {
            ToastManager.show("请先绑定统一门户")
            if (openPortalOnMissing) push(SharedRoute.PortalAccount)
            return
        }
        if (portalSyncingSchedule) return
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
                    ToastManager.show("已同步「${synced.semesterName}」共 ${synced.courses.size} 节课程")
                }
                .onFailure { err ->
                    ToastManager.show(friendlyErrorMessage(err, "同步教务课表失败"))
                }
            portalSyncingSchedule = false
        }
    }
}

internal val LocalMultiplatformApp = compositionLocalOf<MultiplatformAppGraph> {
    error("LocalMultiplatformApp is only available inside NanxinMultiplatformRoot")
}
