package com.wild0408.nanxinshiguang.feature.campuscard.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CampusCardScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: CampusCardViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lowThresholdYuan by viewModel.lowThresholdYuan.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LifecycleResumeEffect(Unit) {
        viewModel.refreshOverviewOnResume()
        onPauseOrDispose {}
    }

    val actions = remember(viewModel, context, scope) {
        CampusCardActions(
            onConsumeToast = viewModel::consumeToast,
            onRefreshAll = viewModel::refreshAll,
            onOpenRechargeSheet = viewModel::openRechargeSheet,
            onOpenElectricityRechargeSheet = viewModel::openElectricityRechargeSheet,
            onOpenUnlostKeyboard = viewModel::openUnlostKeyboard,
            onLostCard = viewModel::lostCard,
            onSwitchTab = viewModel::switchTab,
            onUpdateSearchQuery = viewModel::updateSearchQuery,
            onSubmitSearch = viewModel::submitSearch,
            onClearSearch = viewModel::clearSearch,
            onSelectTurnoverType = viewModel::selectTurnoverType,
            onShiftBillMonth = viewModel::shiftBillMonth,
            onToggleFilterByMonth = viewModel::toggleFilterByMonth,
            onLoadMoreBills = { viewModel.loadBills(reset = false) },
            onSetStatsYearly = viewModel::setStatsYearly,
            onShiftStatsPeriod = viewModel::shiftStatsPeriod,
            onDismissRechargeSheet = viewModel::dismissRechargeSheet,
            onStepBackRechargeSheet = viewModel::stepBackRechargeSheet,
            onUpdateRechargeTarget = viewModel::updateRechargeTarget,
            onUpdateRechargeAmount = viewModel::updateRechargeAmount,
            onStartEditingElecRoom = viewModel::startEditingElecRoom,
            onCancelEditingElecRoom = viewModel::cancelEditingElecRoom,
            onSelectElecCampus = viewModel::selectElecCampus,
            onSelectElecBuilding = viewModel::selectElecBuilding,
            onSelectElecRoom = viewModel::selectElecRoom,
            onProceedToPayMethod = viewModel::proceedToPayMethod,
            onSelectPayMethod = viewModel::selectPayMethod,
            onConfirmCashierPay = viewModel::confirmCashierPay,
            onCheckQrPaymentNow = viewModel::checkQrPaymentNow,
            onDismissSecureKeyboard = viewModel::dismissSecureKeyboard,
            onSecureKeyClick = viewModel::onSecureKeyClick,
            onSecureKeyBackspace = viewModel::onSecureKeyBackspace,
            onReloadSecureKeyboard = viewModel::reloadSecureKeyboard,
            onModifyPayLimit = viewModel::modifyPayLimit,
            onSaveQrCode = { qrUrl, fileName ->
                scope.launch {
                    val res = withContext(Dispatchers.IO) {
                        val bmp = CampusCardMediaUtils.generateQrBitmap(qrUrl, 560)
                            ?: return@withContext Result.failure<Unit>(IllegalStateException("二维码生成失败"))
                        CampusCardMediaUtils.saveBitmapToGallery(context, bmp, fileName)
                    }
                    res.onSuccess {
                        ToastManager.show("二维码已保存到相册，可打开扫一扫付款")
                    }.onFailure {
                        ToastManager.show(it.message ?: "保存失败")
                    }
                }
            },
        )
    }

    CampusCardContent(
        state = state,
        actions = actions,
        onOpenPortalBind = { onNavigate(Destination.PortalBind) },
        onBack = onBack,
        lowThresholdYuan = lowThresholdYuan.toDouble(),
        onLowThresholdChanged = { next -> viewModel.setLowThresholdYuan(next.toFloat()) },
    )
}
