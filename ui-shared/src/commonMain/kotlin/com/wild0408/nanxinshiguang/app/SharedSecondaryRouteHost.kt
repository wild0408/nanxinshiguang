package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import com.haooz.nexioui.material.NexioMaterialLevel
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformUiHost
import com.wild0408.nanxinshiguang.feature.booking.ui.LiveBooking
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSubscriptionConfig
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressActions
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContent
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContentUiState
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.LivePocketUni
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalLoginOutcome
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalAccountContent
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedVerifyBadgeState
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleState
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed
import com.wild0408.nanxinshiguang.feature.settings.data.MultiplatformAppPrefs
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import com.wild0408.nanxinshiguang.feature.sevenma.ui.LiveSevenMa
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 跨平台二级页面统一路由分发宿主（对标安卓 SecondaryScreenHost.kt）。
 */
@Composable
internal fun SharedSecondaryRouteHost(
    entry: SharedRoute,
    runtime: MultiplatformRuntime,
    platformHost: PlatformUiHost,
    hostInfo: MultiplatformHostInfo,
    scope: CoroutineScope,
    services: CampusServices,
    prefs: MultiplatformAppPrefs,
    themeMode: SharedThemeMode,
    materialLevel: NexioMaterialLevel,
    scheduleStyle: ScheduleGridStyleComposed,
    scheduleState: MultiplatformScheduleState,
    wallpaperBitmap: ImageBitmap?,
    onWallpaperBitmapChanged: (ImageBitmap?) -> Unit,
    bulletinSubscription: BulletinSubscriptionConfig,
    scheduledReminderCount: Int,
    portalState: PortalBindingState,
    portalProfile: PortalUserProfile?,
    portalVerifying: Boolean,
    portalSyncingSchedule: Boolean,
    portalVerifyBadge: SharedVerifyBadgeState,
    portalVerifyDetail: String?,
    onPortalVerifyStateChanged: (verifying: Boolean, badge: SharedVerifyBadgeState, detail: String?) -> Unit,
    onOpenPortalBindSheet: () -> Unit,
    onPickImportKeyBytes: (ByteArray) -> Unit,
    onSyncPortalSchedule: (openPortalOnMissing: Boolean) -> Unit,
    expressState: ExpressState,
    expressUiState: ExpressContentUiState,
    onExpressUiStateChanged: (ExpressContentUiState) -> Unit,
    onOpenCourseEditor: (courseId: String?) -> Unit,
    onReplayOnboarding: () -> Unit,
    onPush: (SharedRoute) -> Unit,
    onBack: () -> Unit,
) {
    val bindPortal: () -> Unit = { onPush(SharedRoute.PortalAccount) }
    val portalBound = portalState is PortalBindingState.Bound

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
                    onPortalVerifyStateChanged(true, portalVerifyBadge, null)
                    val (badge, detail) = when (val res = runtime.portalSession.verifyCredential()) {
                        is KtorPortalLoginOutcome.Success -> {
                            val prof = runtime.portalSession.fetchUserProfile(force = false)
                            SharedVerifyBadgeState.VERIFIED to if (prof.isSuccess) {
                                "免密登录状态正常，已同步最新校园身份资料"
                            } else {
                                "通行密钥验证通过"
                            }
                        }
                        is KtorPortalLoginOutcome.CredentialInvalid -> SharedVerifyBadgeState.INVALID to res.message
                        is KtorPortalLoginOutcome.NetworkError -> SharedVerifyBadgeState.NETWORK_ERROR to res.message
                        is KtorPortalLoginOutcome.MultiFactorRequired -> SharedVerifyBadgeState.INVALID to res.message
                        is KtorPortalLoginOutcome.Error -> SharedVerifyBadgeState.INVALID to res.message
                    }
                    onPortalVerifyStateChanged(false, badge, detail)
                }
            },
            onOpenBind = onOpenPortalBindSheet,
            onExportKeyWithPassword = { pwd ->
                val bound = portalState as? PortalBindingState.Bound
                if (bound == null) {
                    ToastManager.show("尚未绑定统一门户")
                } else {
                    val bytes = runtime.portalCredentialTransfer.export(bound.bundle, portalProfile, pwd)
                    if (bytes == null) {
                        ToastManager.show("导出密钥失败")
                    } else {
                        val started = platformHost.saveFileBytes(
                            suggestedFileName = runtime.portalCredentialTransfer.defaultFileName(),
                            bytes = bytes,
                        ) { ok ->
                            ToastManager.show(if (ok) "加密密钥已导出" else "导出已取消或失败")
                        }
                        if (!started) ToastManager.show("当前平台暂不支持文件导出")
                    }
                }
            },
            onImportKeyFile = {
                val started = platformHost.pickFileBytes { bytes ->
                    if (bytes != null) onPickImportKeyBytes(bytes)
                }
                if (!started) ToastManager.show("当前平台暂不支持文件导入")
            },
            onSyncScheduleFromPortal = { onSyncPortalSchedule(false) },
            onUnbind = {
                scope.launch {
                    runtime.portalSession.clear()
                    runtime.portalCredentialRepository.clear()
                    onPortalVerifyStateChanged(false, SharedVerifyBadgeState.IDLE, null)
                    ToastManager.show("已解除统一门户绑定")
                }
            },
            portalSessionProvider = { runtime.portalSession },
            onQrLoginConfirmed = { ToastManager.show("已确认电脑端统一身份认证登录") },
            onBack = onBack,
        )

        is SharedRoute.CampusMap -> LiveCampusMap(
            runtime = runtime,
            initialQuery = entry.initialQuery,
            onOpenBus = { onPush(SharedRoute.Bus) },
            onOpenClassroom = { onPush(SharedRoute.Classroom) },
            onOpenSevenMa = { onPush(SharedRoute.SevenMa()) },
            onBack = onBack,
        )
        SharedRoute.Bus -> LiveBusMap(runtime = runtime, onBack = onBack)
        SharedRoute.Exam -> LiveExams(services, bindPortal, onBack)
        SharedRoute.Classroom -> LiveClassrooms(services, bindPortal, onBack)
        SharedRoute.Library -> LiveLibrary(services, bindPortal, onBack)
        SharedRoute.Electricity -> LiveDorm(services, bindPortal, onBack)
        SharedRoute.Grade -> LiveGrades(services, bindPortal, onBack)
        SharedRoute.CampusCard -> LiveCard(services, bindPortal, onBack)
        SharedRoute.PocketUni -> LivePocketUni(runtime, onBack)
        SharedRoute.Booking -> LiveBooking(runtime, services.bound, bindPortal, onBack)
        SharedRoute.Express -> ExpressContent(
            expressState = expressState,
            uiState = expressUiState,
            actions = ExpressActions(
                onBack = onBack,
                onSelectTab = { tab ->
                    onExpressUiStateChanged(expressUiState.copy(selectedTab = tab, selectedStation = null))
                },
                onSelectStation = { station ->
                    onExpressUiStateChanged(expressUiState.copy(selectedStation = station))
                },
                onImportSmsText = { raw, onDone ->
                    scope.launch {
                        val result = runtime.expressRepository.importFromSmsText(raw)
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
                        val added = runtime.expressRepository.addManualParcel(code, station, carrier)
                        onDone(added != null)
                    }
                },
                onUpdateParcel = { id, code, station, carrier ->
                    scope.launch { runtime.expressRepository.updateParcel(id, code, station, carrier) }
                },
                onTogglePickedUp = { target ->
                    scope.launch { runtime.expressRepository.togglePickedUp(target.id) }
                },
                onMarkStationPickedUp = { station ->
                    scope.launch { runtime.expressRepository.markStationPickedUp(station) }
                },
                onDeleteParcel = { id ->
                    scope.launch { runtime.expressRepository.deleteParcel(id) }
                },
                onClearPickedUp = {
                    scope.launch { runtime.expressRepository.clearPickedUp() }
                },
                onOpenCampusMap = { onPush(SharedRoute.CampusMap(it)) },
            ),
        )

        SharedRoute.Bulletin -> LiveBulletin(
            services = services,
            back = onBack,
            onOpenArticle = { item -> onPush(SharedRoute.BulletinDetail(item)) },
        )
        is SharedRoute.BulletinDetail -> LiveBulletinDetail(
            services = services,
            item = entry.item,
            onBack = onBack,
        )
        is SharedRoute.SevenMa -> LiveSevenMa(
            runtime = runtime,
            onBack = onBack,
            autoOpenScan = entry.autoOpenScan,
        )

        else -> SharedSettingsRouteHost(
            entry = entry,
            runtime = runtime,
            platformHost = platformHost,
            hostInfo = hostInfo,
            scope = scope,
            prefs = prefs,
            themeMode = themeMode,
            materialLevel = materialLevel,
            scheduleStyle = scheduleStyle,
            scheduleState = scheduleState,
            wallpaperBitmap = wallpaperBitmap,
            onWallpaperBitmapChanged = onWallpaperBitmapChanged,
            bulletinSubscription = bulletinSubscription,
            scheduledReminderCount = scheduledReminderCount,
            portalBound = portalBound,
            portalSyncingSchedule = portalSyncingSchedule,
            onSyncPortalSchedule = onSyncPortalSchedule,
            onOpenCourseEditor = onOpenCourseEditor,
            onReplayOnboarding = onReplayOnboarding,
            onPush = onPush,
            onBack = onBack,
        )
    }
}
