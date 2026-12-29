package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.viewmodel.SharedExpressViewModel
import com.wild0408.nanxinshiguang.feature.booking.ui.LiveBooking
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressActions
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContent
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressContentUiState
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
        SharedRoute.Express -> {
            val vm = viewModel(key = "express") {
                SharedExpressViewModel(app.runtime.expressRepository)
            }
            val sharedUi by vm.sharedUiState.collectAsState()
            LaunchedEffect(sharedUi.feedbackMessage) {
                val msg = sharedUi.feedbackMessage ?: return@LaunchedEffect
                ToastManager.show(msg)
                vm.consumeFeedback()
            }
            ExpressContent(
                expressState = app.expressState,
                uiState = ExpressContentUiState(
                    selectedTab = sharedUi.selectedTab,
                    selectedStation = sharedUi.selectedStation,
                ),
                actions = ExpressActions(
                    onBack = app::pop,
                    onSelectTab = vm::selectTab,
                    onSelectStation = vm::selectStation,
                    onImportSmsText = vm::importFromSmsText,
                    onAddManualParcel = vm::addManualParcel,
                    onUpdateParcel = vm::updateParcel,
                    onTogglePickedUp = vm::togglePickedUp,
                    onMarkStationPickedUp = vm::markStationPickedUp,
                    onDeleteParcel = vm::deleteParcel,
                    onClearPickedUp = vm::clearPickedUp,
                    onOpenCampusMap = { app.push(SharedRoute.CampusMap(it)) },
                ),
            )
        }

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
