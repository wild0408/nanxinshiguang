package com.wild0408.nanxinshiguang.app

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import com.wild0408.nanxinshiguang.core.platform.randomUuidV4
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingReleaseConfig
import com.wild0408.nanxinshiguang.feature.onboarding.ui.SharedOnboardingHost
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialImportResult
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalBindSheet
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalQrScanSheet
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedVerifyBadgeState
import com.wild0408.nanxinshiguang.feature.schedule.data.DEFAULT_SCHEDULE_COLOR_MAPS
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.AddEditCourseSheetContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedCourseScheme
import kotlinx.coroutines.launch

/**
 * 跨平台根级弹窗与浮层宿主（通过 [LocalMultiplatformApp] 消费应用图，零参数透传）。
 */
@Composable
internal fun SharedRootOverlays() {
    val app = LocalMultiplatformApp.current
    val runtime = app.runtime
    val scope = app.scope

    Box(modifier = Modifier.zIndex(20f)) {
        SharedPortalBindSheet(
            show = app.showPortalBindSheet,
            createBinder = { runtime.createPortalNativeBinder() },
            onBound = { bundle ->
                scope.launch {
                    runtime.portalCredentialRepository.save(bundle)
                    app.portalVerifyBadge = SharedVerifyBadgeState.VERIFIED
                    app.portalVerifyDetail = null
                    runtime.portalSession.fetchUserProfile(force = false)
                    val continuation = app.onboardingLoginContinuation
                    app.onboardingLoginContinuation = null
                    if (continuation != null) {
                        continuation()
                        app.syncPortalSchedule(openPortalOnMissing = false)
                    }
                }
            },
            onDismiss = {
                app.showPortalBindSheet = false
                app.onboardingLoginContinuation = null
            },
        )
    }

    AddEditCourseSheetContent(
        show = app.showCourseSheet,
        requestToken = app.courseSheetToken,
        state = AddEditCourseContentState(
            isEditing = !app.editingOriginalCourseName.isNullOrBlank(),
            name = app.draftCourseName,
            schemes = app.draftSchemes,
            courseColorMaps = DEFAULT_SCHEDULE_COLOR_MAPS,
            maxSlot = app.scheduleState.timeSlots.size.coerceAtLeast(12),
            semesterTotalWeeks = (app.scheduleState.activeTable?.totalWeeks ?: 20).coerceAtLeast(1),
        ),
        actions = AddEditCourseContentActions(
            onNameChange = { app.draftCourseName = it },
            onUpdateAllSchemesColor = { idx ->
                app.draftSchemes = app.draftSchemes.map { it.copy(colorIndex = idx) }
            },
            onUpdateScheme = { id, transform ->
                app.draftSchemes = app.draftSchemes.map { if (it.id == id) transform(it) else it }
            },
            onRemoveScheme = { id -> app.draftSchemes = app.draftSchemes.filterNot { it.id == id } },
            onAddScheme = {
                val totalWeeks = (app.scheduleState.activeTable?.totalWeeks ?: 20).coerceAtLeast(1)
                app.draftSchemes = app.draftSchemes + SharedCourseScheme(
                    id = "scheme_${randomUuidV4().take(8)}",
                    day = 1,
                    startSection = 1,
                    endSection = 2,
                    weeks = (1..totalWeeks).toSet(),
                    colorIndex = app.draftSchemes.firstOrNull()?.colorIndex ?: 0,
                )
            },
            onSave = {
                val cleanName = app.draftCourseName.trim()
                if (cleanName.isNotEmpty() && app.draftSchemes.isNotEmpty()) {
                    val instances = app.draftSchemes.map { sc ->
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
                            originalCourseName = app.editingOriginalCourseName,
                            newCourseName = cleanName,
                            instances = instances,
                        )
                    }
                    ToastManager.show("已保存课程「$cleanName」")
                    app.showCourseSheet = false
                }
            },
            onDelete = {
                val target = app.editingOriginalCourseName ?: app.draftCourseName.trim()
                if (target.isNotEmpty()) {
                    scope.launch { runtime.scheduleRepository.deleteCoursesByName(target) }
                    ToastManager.show("已删除课程「$target」")
                }
                app.showCourseSheet = false
            },
        ),
        onDismiss = { app.showCourseSheet = false },
    )

    SharedPortalQrScanSheet(
        show = app.showQrScanSheet,
        portalState = app.portalState,
        profile = app.portalProfile,
        createSession = { runtime.portalSession },
        onDismiss = { app.showQrScanSheet = false },
        onConfirmed = { ToastManager.show("已确认电脑端统一身份认证登录") },
    )

    NexioInputDialog(
        show = app.showImportKeyPwdDialog,
        title = "输入密钥导入口令",
        label = "请输入导出时设置的加密口令",
        onConfirm = { pwd ->
            val bytes = app.pendingImportKeyBytes
            app.pendingImportKeyBytes = null
            app.showImportKeyPwdDialog = false
            if (bytes != null && pwd.isNotBlank()) {
                when (val result = runtime.portalCredentialTransfer.import(bytes, pwd)) {
                    is PortalCredentialImportResult.Success -> {
                        scope.launch {
                            runtime.portalCredentialRepository.save(result.bundle)
                            result.profile?.let {
                                runtime.portalCredentialRepository.saveProfile(it)
                            }
                            app.portalVerifyBadge = SharedVerifyBadgeState.IDLE
                            app.portalVerifyDetail = null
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
            app.pendingImportKeyBytes = null
            app.showImportKeyPwdDialog = false
        },
    )

    SharedOnboardingHost(
        show = app.showOnboarding,
        mode = app.onboardingMode,
        startScreen = app.startScreen,
        onStartScreenChanged = { screen ->
            scope.launch {
                runtime.prefsRepository.update { it.copy(startScreenName = screen.name) }
            }
        },
        themeMode = app.themeMode,
        onThemeModeChanged = { nextTheme ->
            scope.launch {
                runtime.prefsRepository.update { it.copy(themeModeName = nextTheme.name) }
            }
        },
        materialLevel = app.materialLevel,
        onMaterialLevelChanged = { nextLevel ->
            scope.launch {
                runtime.prefsRepository.update { it.copy(materialLevelName = nextLevel.name) }
            }
        },
        onComplete = {
            app.onboardingReplay = false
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
            app.onboardingReplay = false
            scope.launch {
                runtime.prefsRepository.update {
                    it.copy(
                        hasCompletedOnboarding = true,
                        completedOnboardingVersion = OnboardingReleaseConfig.CURRENT_ONBOARDING_VERSION,
                    )
                }
            }
        },
        isAlreadyBound = app.portalBound,
        onRequestPortalLogin = { onSuccess ->
            app.onboardingLoginContinuation = onSuccess
            app.showPortalBindSheet = true
        },
        userName = app.portalProfile?.name,
        courseCount = app.scheduleState.activeCourses.size,
    )
}
