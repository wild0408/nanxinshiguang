package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.Composable
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.booking.ui.LiveBooking
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressActions
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContent
import com.wild0408.nanxinshiguang.feature.pocketuni.ui.LivePocketUni
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalLoginOutcome
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedPortalAccountContent
import com.wild0408.nanxinshiguang.feature.portal.ui.SharedVerifyBadgeState
import com.wild0408.nanxinshiguang.feature.sevenma.ui.LiveSevenMa
import kotlinx.coroutines.launch

/**
 * 跨平台二级页面统一路由分发宿主（通过 [LocalMultiplatformApp] 消费应用图，零参数透传）。
 */
@Composable
internal fun SharedSecondaryRouteHost(entry: SharedRoute) {
    val app = LocalMultiplatformApp.current
    val bindPortal: () -> Unit = { app.push(SharedRoute.PortalAccount) }

    when (entry) {
        SharedRoute.Shell -> Unit

        SharedRoute.PortalAccount -> SharedPortalAccountContent(
            portalState = app.portalState,
            profile = app.portalProfile,
            verifying = app.portalVerifying,
            syncingSchedule = app.portalSyncingSchedule,
            verifyBadge = app.portalVerifyBadge,
            verifyDetail = app.portalVerifyDetail,
            supportsKeyFileTransfer = app.platformHost.capabilities.supportsKeyFileTransfer,
            onVerifyPasskey = {
                app.scope.launch {
                    app.portalVerifying = true
                    app.portalVerifyDetail = null
                    val (badge, detail) = when (val res = app.runtime.portalSession.verifyCredential()) {
                        is KtorPortalLoginOutcome.Success -> {
                            val prof = app.runtime.portalSession.fetchUserProfile(force = false)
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
                    app.portalVerifyBadge = badge
                    app.portalVerifyDetail = detail
                    app.portalVerifying = false
                }
            },
            onOpenBind = { app.showPortalBindSheet = true },
            onExportKeyWithPassword = { pwd ->
                val bound = app.portalState as? PortalBindingState.Bound
                if (bound == null) {
                    ToastManager.show("尚未绑定统一门户")
                } else {
                    val bytes = app.runtime.portalCredentialTransfer.export(bound.bundle, app.portalProfile, pwd)
                    if (bytes == null) {
                        ToastManager.show("导出密钥失败")
                    } else {
                        val started = app.platformHost.saveFileBytes(
                            suggestedFileName = app.runtime.portalCredentialTransfer.defaultFileName(),
                            bytes = bytes,
                        ) { ok ->
                            ToastManager.show(if (ok) "加密密钥已导出" else "导出已取消或失败")
                        }
                        if (!started) ToastManager.show("当前平台暂不支持文件导出")
                    }
                }
            },
            onImportKeyFile = {
                val started = app.platformHost.pickFileBytes { bytes ->
                    if (bytes != null) {
                        app.pendingImportKeyBytes = bytes
                        app.showImportKeyPwdDialog = true
                    }
                }
                if (!started) ToastManager.show("当前平台暂不支持文件导入")
            },
            onSyncScheduleFromPortal = { app.syncPortalSchedule(openPortalOnMissing = false) },
            onUnbind = {
                app.scope.launch {
                    app.runtime.portalSession.clear()
                    app.runtime.portalCredentialRepository.clear()
                    app.portalVerifyBadge = SharedVerifyBadgeState.IDLE
                    app.portalVerifyDetail = null
                    ToastManager.show("已解除统一门户绑定")
                }
            },
            portalSessionProvider = { app.runtime.portalSession },
            onQrLoginConfirmed = { ToastManager.show("已确认电脑端统一身份认证登录") },
            onBack = app::pop,
        )

        is SharedRoute.CampusMap -> LiveCampusMap(
            runtime = app.runtime,
            initialQuery = entry.initialQuery,
            onOpenBus = { app.push(SharedRoute.Bus) },
            onOpenClassroom = { app.push(SharedRoute.Classroom) },
            onOpenSevenMa = { app.push(SharedRoute.SevenMa()) },
            onBack = app::pop,
        )
        SharedRoute.Bus -> LiveBusMap(runtime = app.runtime, onBack = app::pop)
        SharedRoute.Exam -> LiveExams(app.services, bindPortal, app::pop)
        SharedRoute.Classroom -> LiveClassrooms(app.services, bindPortal, app::pop)
        SharedRoute.Library -> LiveLibrary(app.services, bindPortal, app::pop)
        SharedRoute.Electricity -> LiveDorm(app.services, bindPortal, app::pop)
        SharedRoute.Grade -> LiveGrades(app.services, bindPortal, app::pop)
        SharedRoute.CampusCard -> LiveCard(app.services, bindPortal, app::pop)
        SharedRoute.PocketUni -> LivePocketUni(app.runtime, app::pop)
        SharedRoute.Booking -> LiveBooking(app.runtime, app.services.bound, bindPortal, app::pop)
        SharedRoute.Express -> ExpressContent(
            expressState = app.expressState,
            uiState = app.expressUiState,
            actions = ExpressActions(
                onBack = app::pop,
                onSelectTab = { tab ->
                    app.expressUiState = app.expressUiState.copy(selectedTab = tab, selectedStation = null)
                },
                onSelectStation = { station ->
                    app.expressUiState = app.expressUiState.copy(selectedStation = station)
                },
                onImportSmsText = { raw, onDone ->
                    app.scope.launch {
                        val result = app.runtime.expressRepository.importFromSmsText(raw)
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
                    app.scope.launch {
                        val added = app.runtime.expressRepository.addManualParcel(code, station, carrier)
                        onDone(added != null)
                    }
                },
                onUpdateParcel = { id, code, station, carrier ->
                    app.scope.launch { app.runtime.expressRepository.updateParcel(id, code, station, carrier) }
                },
                onTogglePickedUp = { target ->
                    app.scope.launch { app.runtime.expressRepository.togglePickedUp(target.id) }
                },
                onMarkStationPickedUp = { station ->
                    app.scope.launch { app.runtime.expressRepository.markStationPickedUp(station) }
                },
                onDeleteParcel = { id ->
                    app.scope.launch { app.runtime.expressRepository.deleteParcel(id) }
                },
                onClearPickedUp = {
                    app.scope.launch { app.runtime.expressRepository.clearPickedUp() }
                },
                onOpenCampusMap = { app.push(SharedRoute.CampusMap(it)) },
            ),
        )

        SharedRoute.Bulletin -> LiveBulletin(
            services = app.services,
            back = app::pop,
            onOpenArticle = { item -> app.push(SharedRoute.BulletinDetail(item)) },
        )
        is SharedRoute.BulletinDetail -> LiveBulletinDetail(
            services = app.services,
            item = entry.item,
            onBack = app::pop,
        )
        is SharedRoute.SevenMa -> LiveSevenMa(
            runtime = app.runtime,
            onBack = app::pop,
            autoOpenScan = entry.autoOpenScan,
        )

        else -> SharedSettingsRouteHost(entry)
    }
}
