package com.wild0408.nanxinshiguang.app

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import com.haooz.nexioui.material.NexioMaterialLevel
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingExperienceMode
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingReleaseConfig
import com.wild0408.nanxinshiguang.feature.onboarding.ui.SharedOnboardingHost
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialImportResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalBindSheet
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalQrScanSheet
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedVerifyBadgeState
import com.wild0408.nanxinshiguang.feature.schedule.data.DEFAULT_SCHEDULE_COLOR_MAPS
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleState
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseSheetContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedCourseScheme
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 跨平台根级弹窗与浮层宿主：统一门户绑定、课程编辑、扫码登录、密钥导入口令与引导页。
 */
@Composable
internal fun SharedRootOverlays(
    runtime: MultiplatformRuntime,
    scope: CoroutineScope,
    portalState: PortalBindingState,
    portalProfile: PortalUserProfile?,
    scheduleState: MultiplatformScheduleState,
    showPortalBindSheet: Boolean,
    onDismissPortalBindSheet: () -> Unit,
    onPortalBoundSuccess: () -> Unit,
    showCourseSheet: Boolean,
    courseSheetToken: Int,
    editingOriginalCourseName: String?,
    draftCourseName: String,
    draftSchemes: List<SharedCourseScheme>,
    onDraftCourseNameChange: (String) -> Unit,
    onDraftSchemesChange: (List<SharedCourseScheme>) -> Unit,
    onDismissCourseSheet: () -> Unit,
    showQrScanSheet: Boolean,
    onDismissQrScanSheet: () -> Unit,
    showImportKeyPwdDialog: Boolean,
    pendingImportKeyBytes: ByteArray?,
    onClearPendingImportKey: () -> Unit,
    onResetPortalVerifyBadge: (SharedVerifyBadgeState) -> Unit,
    showOnboarding: Boolean,
    onboardingMode: OnboardingExperienceMode,
    startScreen: SharedStartScreen,
    themeMode: SharedThemeMode,
    materialLevel: NexioMaterialLevel,
    onFinishOnboarding: () -> Unit,
    onRequestOnboardingPortalLogin: (onSuccess: () -> Unit) -> Unit,
) {
    val portalBound = portalState is PortalBindingState.Bound

    Box(modifier = Modifier.zIndex(20f)) {
        SharedPortalBindSheet(
            show = showPortalBindSheet,
            createBinder = { runtime.createPortalNativeBinder() },
            onBound = { bundle ->
                scope.launch {
                    runtime.portalCredentialRepository.save(bundle)
                    onResetPortalVerifyBadge(SharedVerifyBadgeState.VERIFIED)
                    runtime.portalSession.fetchUserProfile(force = false)
                    onPortalBoundSuccess()
                }
            },
            onDismiss = onDismissPortalBindSheet,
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
            onNameChange = onDraftCourseNameChange,
            onUpdateAllSchemesColor = { idx ->
                onDraftSchemesChange(draftSchemes.map { it.copy(colorIndex = idx) })
            },
            onUpdateScheme = { id, transform ->
                onDraftSchemesChange(draftSchemes.map { if (it.id == id) transform(it) else it })
            },
            onRemoveScheme = { id -> onDraftSchemesChange(draftSchemes.filterNot { it.id == id }) },
            onAddScheme = {
                val totalWeeks = (scheduleState.activeTable?.totalWeeks ?: 20).coerceAtLeast(1)
                onDraftSchemesChange(
                    draftSchemes + SharedCourseScheme(
                        id = "scheme_${randomUuidV4().take(8)}",
                        day = 1,
                        startSection = 1,
                        endSection = 2,
                        weeks = (1..totalWeeks).toSet(),
                        colorIndex = draftSchemes.firstOrNull()?.colorIndex ?: 0,
                    ),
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
                    scope.launch {
                        runtime.scheduleRepository.saveCourseInstances(
                            originalCourseName = editingOriginalCourseName,
                            newCourseName = cleanName,
                            instances = instances,
                        )
                    }
                    ToastManager.show("已保存课程「$cleanName」")
                    onDismissCourseSheet()
                }
            },
            onDelete = {
                val target = editingOriginalCourseName ?: draftCourseName.trim()
                if (target.isNotEmpty()) {
                    scope.launch { runtime.scheduleRepository.deleteCoursesByName(target) }
                    ToastManager.show("已删除课程「$target」")
                }
                onDismissCourseSheet()
            },
        ),
        onDismiss = onDismissCourseSheet,
    )

    SharedPortalQrScanSheet(
        show = showQrScanSheet,
        portalState = portalState,
        profile = portalProfile,
        createSession = { runtime.portalSession },
        onDismiss = onDismissQrScanSheet,
        onConfirmed = { ToastManager.show("已确认电脑端统一身份认证登录") },
    )

    NexioInputDialog(
        show = showImportKeyPwdDialog,
        title = "输入密钥导入口令",
        label = "请输入导出时设置的加密口令",
        onConfirm = { pwd ->
            val bytes = pendingImportKeyBytes
            onClearPendingImportKey()
            if (bytes != null && pwd.isNotBlank()) {
                when (val result = runtime.portalCredentialTransfer.import(bytes, pwd)) {
                    is PortalCredentialImportResult.Success -> {
                        scope.launch {
                            runtime.portalCredentialRepository.save(result.bundle)
                            result.profile?.let {
                                runtime.portalCredentialRepository.saveProfile(it)
                            }
                            onResetPortalVerifyBadge(SharedVerifyBadgeState.IDLE)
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
        onDismiss = onClearPendingImportKey,
    )

    SharedOnboardingHost(
        show = showOnboarding,
        mode = onboardingMode,
        startScreen = startScreen,
        onStartScreenChanged = { screen ->
            scope.launch {
                runtime.prefsRepository.update { it.copy(startScreenName = screen.name) }
            }
        },
        themeMode = themeMode,
        onThemeModeChanged = { nextTheme ->
            scope.launch {
                runtime.prefsRepository.update { it.copy(themeModeName = nextTheme.name) }
            }
        },
        materialLevel = materialLevel,
        onMaterialLevelChanged = { nextLevel ->
            scope.launch {
                runtime.prefsRepository.update { it.copy(materialLevelName = nextLevel.name) }
            }
        },
        onComplete = {
            onFinishOnboarding()
            scope.launch {
                runtime.prefsRepository.update {
                    it.copy(
                        hasCompletedOnboarding = true,
                        completedOnboardingVersion = OnboardingReleaseConfig.CURRENT_ONBOARDING_VERSION,
                    )
                }
            }
        },
        onDismiss = {
            onFinishOnboarding()
            scope.launch {
                runtime.prefsRepository.update {
                    it.copy(
                        hasCompletedOnboarding = true,
                        completedOnboardingVersion = OnboardingReleaseConfig.CURRENT_ONBOARDING_VERSION,
                    )
                }
            }
        },
        isAlreadyBound = portalBound,
        onRequestPortalLogin = onRequestOnboardingPortalLogin,
        userName = portalProfile?.name,
        courseCount = scheduleState.activeCourses.size,
    )
}
