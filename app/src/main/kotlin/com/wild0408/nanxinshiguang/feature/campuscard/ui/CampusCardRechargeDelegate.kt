package com.wild0408.nanxinshiguang.feature.campuscard.ui

import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardApi
import com.wild0408.nanxinshiguang.feature.campuscard.data.CashierPayMethod
import com.wild0408.nanxinshiguang.feature.campuscard.data.CashierPayResult
import com.wild0408.nanxinshiguang.feature.campuscard.data.ElecLocationOption
import com.wild0408.nanxinshiguang.feature.campuscard.data.RechargeFeeConfig
import com.wild0408.nanxinshiguang.feature.campuscard.data.RechargeTargetOption
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 原生充值委托（电子账户充值 + 宿舍电费充值、收银台下单、直充/密码支付、二维码轮询）。
 */
internal class CampusCardRechargeDelegate(
    private val scope: CoroutineScope,
    private val repository: CampusCardRepository,
    private val state: MutableStateFlow<CampusCardUiState>,
    private val elecLocationHelper: CampusCardElectricityLocationHelper,
    private val onRefreshAll: () -> Unit,
    private val onRequestCashierPassword: (title: String, subtitle: String) -> Unit,
) {
    private var qrPollJob: Job? = null
    private var feeConfigPreloadJob: Job? = null
    private var cachedElecAccountFeeConfig: RechargeFeeConfig? = null
    private var cachedElectricityFeeConfig: RechargeFeeConfig? = null

    fun preloadRechargeFeeConfigs() {
        if (cachedElecAccountFeeConfig != null && cachedElectricityFeeConfig != null) return
        feeConfigPreloadJob?.cancel()
        feeConfigPreloadJob = scope.launch {
            delay(400L)
            if (cachedElecAccountFeeConfig == null) {
                cachedElecAccountFeeConfig = runCatching {
                    repository.getRechargeFeeConfig(CampusCardApi.RECHARGE_FEE_ITEM_ID)
                }.getOrNull()
            }
            if (cachedElectricityFeeConfig == null) {
                cachedElectricityFeeConfig = runCatching {
                    repository.getRechargeFeeConfig(CampusCardApi.ELECTRICITY_FEE_ITEM_ID)
                }.getOrNull()
            }
        }
    }

    private fun defaultQuickAmountText(cfg: RechargeFeeConfig?): String {
        val quick = cfg?.quickAmounts?.firstOrNull() ?: 50.0
        return if (quick % 1.0 == 0.0) quick.toLong().toString() else String.format(Locale.US, "%.2f", quick)
    }

    fun openRechargeSheet() {
        val card = state.value.card ?: return
        // 仅保留电子账户作为充值目标（移除校园卡主账户）
        val targets = card.subAccounts.map { sub ->
            RechargeTargetOption(
                id = sub.type,
                title = sub.name,
                balanceYuan = sub.balanceYuan,
                isLost = card.isLost,
            )
        }
        val defaultTarget = targets.firstOrNull { !it.isLost }?.id ?: targets.firstOrNull()?.id.orEmpty()
        val cachedCfg = cachedElecAccountFeeConfig
        state.update {
            it.copy(
                rechargeSheet = RechargeSheetState(
                    visible = true,
                    mode = RechargeMode.ELEC_ACCOUNT,
                    step = RechargeStep.AMOUNT,
                    feeConfig = cachedCfg,
                    targets = targets,
                    selectedTargetId = defaultTarget,
                    amountInput = defaultQuickAmountText(cachedCfg),
                    loading = cachedCfg == null,
                ),
            )
        }
        if (cachedCfg == null) {
            scope.launch {
                val cfg = runCatching { repository.getRechargeFeeConfig(CampusCardApi.RECHARGE_FEE_ITEM_ID) }.getOrNull()
                if (cfg != null) cachedElecAccountFeeConfig = cfg
                state.update { uiState ->
                    if (!uiState.rechargeSheet.visible || uiState.rechargeSheet.mode != RechargeMode.ELEC_ACCOUNT) {
                        return@update uiState
                    }
                    uiState.copy(
                        rechargeSheet = uiState.rechargeSheet.copy(
                            loading = false,
                            feeConfig = cfg,
                            amountInput = if (cfg != null) defaultQuickAmountText(cfg) else uiState.rechargeSheet.amountInput,
                        ),
                    )
                }
            }
        }
    }

    fun openElectricityRechargeSheet() {
        val cachedCfg = cachedElectricityFeeConfig
        val preBound = elecLocationHelper.currentBoundElectricity
        val configLoaded = elecLocationHelper.isConfigLoaded
        val initCampus = preBound?.let { ElecLocationOption(it.campus.name, it.campus.value) }
        val initBuilding = preBound?.let { ElecLocationOption(it.building.name, it.building.value) }
        val initRoom = preBound?.let { ElecLocationOption(it.room.name, it.room.value) }
        val initBalanceHint = preBound?.cachedBalance?.let {
            "当前约余 ${String.format(Locale.US, "%.2f", it)} 度"
        }

        state.update {
            it.copy(
                rechargeSheet = RechargeSheetState(
                    visible = true,
                    mode = RechargeMode.ELECTRICITY,
                    step = RechargeStep.AMOUNT,
                    feeConfig = cachedCfg,
                    elecCampus = initCampus,
                    elecBuilding = initBuilding,
                    elecRoom = initRoom,
                    elecEditingRoom = configLoaded && initRoom == null,
                    elecRoomBalanceHint = initBalanceHint,
                    amountInput = defaultQuickAmountText(cachedCfg),
                    loading = cachedCfg == null,
                ),
            )
        }
        val needsLoadBound = !configLoaded
        scope.launch {
            // 只读读取电费页已绑定宿舍作为默认值，绝不修改电费页配置
            val (boundElec, cfg) = coroutineScope {
                val boundElecDeferred = if (!needsLoadBound) {
                    null
                } else {
                    async { elecLocationHelper.resolveBoundConfig() }
                }
                val cfgDeferred = if (cachedCfg == null) {
                    async {
                        runCatching {
                            repository.getRechargeFeeConfig(CampusCardApi.ELECTRICITY_FEE_ITEM_ID)
                        }.getOrNull()
                    }
                } else {
                    null
                }
                val resolvedBound = boundElecDeferred?.await() ?: preBound
                val resolvedCfg = cfgDeferred?.await()?.also { cachedElectricityFeeConfig = it } ?: cachedCfg
                resolvedBound to resolvedCfg
            }

            val defaultCampus = boundElec?.let { ElecLocationOption(it.campus.name, it.campus.value) }
            val defaultBuilding = boundElec?.let { ElecLocationOption(it.building.name, it.building.value) }
            val defaultRoom = boundElec?.let { ElecLocationOption(it.room.name, it.room.value) }
            val balanceHint = boundElec?.cachedBalance?.let {
                "当前约余 ${String.format(Locale.US, "%.2f", it)} 度"
            }

            if (needsLoadBound || cachedCfg == null) {
                state.update { uiState ->
                    if (!uiState.rechargeSheet.visible || uiState.rechargeSheet.mode != RechargeMode.ELECTRICITY) {
                        return@update uiState
                    }
                    uiState.copy(
                        rechargeSheet = uiState.rechargeSheet.copy(
                            loading = false,
                            feeConfig = cfg,
                            elecCampus = uiState.rechargeSheet.elecCampus ?: defaultCampus,
                            elecBuilding = uiState.rechargeSheet.elecBuilding ?: defaultBuilding,
                            elecRoom = uiState.rechargeSheet.elecRoom ?: defaultRoom,
                            elecEditingRoom = (uiState.rechargeSheet.elecRoom ?: defaultRoom) == null,
                            elecRoomBalanceHint = uiState.rechargeSheet.elecRoomBalanceHint ?: balanceHint,
                            amountInput = if (cachedCfg == null && cfg != null) {
                                defaultQuickAmountText(cfg)
                            } else {
                                uiState.rechargeSheet.amountInput
                            },
                        ),
                    )
                }
            }
            if (defaultRoom == null) {
                elecLocationHelper.loadElecCampuses()
            } else {
                elecLocationHelper.refreshElecRoomBalanceHint(defaultCampus!!, defaultBuilding!!, defaultRoom)
            }
        }
    }

    fun startEditingElecRoom() = elecLocationHelper.startEditingElecRoom()

    fun cancelEditingElecRoom() = elecLocationHelper.cancelEditingElecRoom()

    fun selectElecCampus(campus: ElecLocationOption) = elecLocationHelper.selectElecCampus(campus)

    fun selectElecBuilding(building: ElecLocationOption) = elecLocationHelper.selectElecBuilding(building)

    fun selectElecRoom(room: ElecLocationOption) = elecLocationHelper.selectElecRoom(room)

    fun updateRechargeTarget(targetId: String) {
        state.update {
            it.copy(rechargeSheet = it.rechargeSheet.copy(selectedTargetId = targetId, error = null))
        }
    }

    fun updateRechargeAmount(raw: String) {
        val onlyInt = state.value.rechargeSheet.feeConfig?.onlyInt == true
        val filtered = if (onlyInt) {
            raw.filter { it.isDigit() }
        } else {
            val base = raw.filter { it.isDigit() || it == '.' }
            if (base.count { it == '.' } > 1) return
            val normalized = if (base.startsWith(".")) "0$base" else base
            val dotIdx = normalized.indexOf('.')
            if (dotIdx >= 0 && normalized.length - dotIdx - 1 > 2) return
            normalized
        }
        state.update {
            it.copy(rechargeSheet = it.rechargeSheet.copy(amountInput = filtered, error = null))
        }
    }

    fun proceedToPayMethod() {
        val sheet = state.value.rechargeSheet
        if (sheet.loading) return
        val amount = sheet.amountInput.toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "请输入正确的充值金额")) }
            return
        }
        val cfg = sheet.feeConfig
        if (cfg?.onlyInt == true && amount % 1.0 != 0.0) {
            state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "当前仅支持整数金额充值")) }
            return
        }
        val minAmount = cfg?.minAmount
        if (minAmount != null && amount < minAmount) {
            state.update {
                it.copy(rechargeSheet = it.rechargeSheet.copy(error = "单次充值不能低于 $minAmount 元"))
            }
            return
        }
        val maxAmount = cfg?.maxAmount
        if (maxAmount != null && amount > maxAmount) {
            state.update {
                it.copy(rechargeSheet = it.rechargeSheet.copy(error = "单次充值不能超过 $maxAmount 元"))
            }
            return
        }

        if (sheet.mode == RechargeMode.ELEC_ACCOUNT) {
            if (sheet.selectedTargetId.isBlank()) {
                state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "未检测到可充值的电子账户")) }
                return
            }
        } else {
            if (sheet.elecCampus == null || sheet.elecBuilding == null || sheet.elecRoom == null) {
                state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "请先选择要充值的宿舍房间")) }
                return
            }
        }

        scope.launch {
            state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(loading = true, error = null)) }
            try {
                val orderInfo = if (sheet.mode == RechargeMode.ELEC_ACCOUNT) {
                    repository.createOrderAndFetchCashier(
                        targetAccountId = sheet.selectedTargetId,
                        amountYuan = amount,
                    )
                } else {
                    val c = sheet.elecCampus!!
                    val b = sheet.elecBuilding!!
                    val r = sheet.elecRoom!!
                    repository.createElectricityOrderAndFetchCashier(
                        campusId = c.value,
                        buildingId = b.value,
                        roomId = r.value,
                        customInfo = "${c.name} ${b.name} ${r.name}",
                        amountYuan = amount,
                        viewFlag = cfg?.viewFlag ?: "choose",
                    )
                }
                val preferredMethod = orderInfo.payMethods.firstOrNull { it.isBankCard }
                    ?: orderInfo.payMethods.firstOrNull()
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            loading = false,
                            step = RechargeStep.PAY_METHOD,
                            orderInfo = orderInfo,
                            selectedPayMethod = preferredMethod,
                            error = null,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            loading = false,
                            error = e.message ?: "生成充值订单失败",
                        ),
                    )
                }
            }
        }
    }

    fun selectPayMethod(method: CashierPayMethod) {
        state.update {
            it.copy(rechargeSheet = it.rechargeSheet.copy(selectedPayMethod = method, error = null))
        }
    }

    fun confirmCashierPay() {
        val sheet = state.value.rechargeSheet
        if (sheet.loading) return
        val order = sheet.orderInfo ?: return
        val method = sheet.selectedPayMethod ?: return
        if (!method.noPassword && method.isCardOrAccount) {
            onRequestCashierPassword(
                "输入支付密码",
                "${method.name} · ¥${String.format(Locale.US, "%.2f", order.tranAmtYuan)}",
            )
            return
        }
        executeCashierPay(order.orderId, method, encodedPassword = null)
    }

    fun executeCashierPay(
        orderId: String,
        method: CashierPayMethod,
        encodedPassword: String?,
    ) {
        val card = state.value.card
        val fallbackAcc = card?.account
        val fallbackCcc = card?.subAccounts?.firstOrNull()?.type
        scope.launch {
            state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(loading = true, error = null)) }
            try {
                when (
                    val result = repository.submitPay(
                        orderId = orderId,
                        method = method,
                        encodedPassword = encodedPassword,
                        fallbackAccountNo = fallbackAcc,
                        fallbackCccType = fallbackCcc,
                    )
                ) {
                    is CashierPayResult.DirectSuccess -> {
                        // 银行卡/电子账户直充完成后轮询一次最终订单状态确认入账
                        val status = runCatching {
                            delay(800L)
                            repository.queryOrderStatus(orderId, result.payId)
                        }.getOrNull()
                        val confirmedPaid = status?.isPaid == true
                        val isPending = status == null || status.status == 0
                        state.update {
                            it.copy(
                                rechargeSheet = it.rechargeSheet.copy(
                                    loading = false,
                                    step = RechargeStep.RESULT,
                                    resultSuccess = confirmedPaid,
                                    resultTitle = when {
                                        confirmedPaid -> "支付成功"
                                        isPending -> "支付处理中"
                                        else -> "支付未确认"
                                    },
                                    resultMessage = when {
                                        confirmedPaid -> status.successDate.takeIf { d -> d.isNotBlank() }
                                            ?.let { d -> "${method.name}已到账 · $d" }
                                            ?: "${method.name}已成功到账，余额将自动更新"
                                        isPending -> "${method.name}已受理，入账可能存在短暂延迟，请稍后刷新余额或查看账单确认"
                                        else -> status.detail.takeIf { d -> d.isNotBlank() }
                                            ?: "订单状态异常（code=${status.status}），请查看账单确认"
                                    },
                                    resultAmountYuan = status?.actualAmtYuan ?: it.rechargeSheet.orderInfo?.tranAmtYuan,
                                ),
                            )
                        }
                        onRefreshAll()
                    }

                    is CashierPayResult.QrCodeRequired -> {
                        state.update {
                            it.copy(
                                rechargeSheet = it.rechargeSheet.copy(
                                    loading = false,
                                    step = RechargeStep.QR_CODE,
                                    qrCodeUrl = result.qrCodeUrl,
                                    qrPayMethodName = result.payMethodName,
                                    qrPolling = true,
                                    error = null,
                                ),
                            )
                        }
                        startQrOrderPolling(result.orderId, result.payId)
                    }

                    is CashierPayResult.BankCardNotBound -> {
                        state.update {
                            it.copy(
                                rechargeSheet = it.rechargeSheet.copy(
                                    loading = false,
                                    error = result.message,
                                ),
                            )
                        }
                    }

                    is CashierPayResult.ExternalUrl -> {
                        state.update {
                            it.copy(
                                rechargeSheet = it.rechargeSheet.copy(
                                    loading = false,
                                    step = RechargeStep.QR_CODE,
                                    qrCodeUrl = result.url,
                                    qrPayMethodName = method.name,
                                    qrPolling = true,
                                    error = null,
                                ),
                            )
                        }
                        startQrOrderPolling(result.orderId, result.payId)
                    }

                    is CashierPayResult.NeedPassword -> {
                        state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(loading = false)) }
                        onRequestCashierPassword("输入支付密码", result.message)
                    }

                    is CashierPayResult.Failure -> {
                        state.update {
                            it.copy(
                                rechargeSheet = it.rechargeSheet.copy(
                                    loading = false,
                                    error = result.message,
                                ),
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            loading = false,
                            error = e.message ?: "发起支付失败",
                        ),
                    )
                }
            }
        }
    }

    private fun startQrOrderPolling(orderId: String, payId: String) {
        qrPollJob?.cancel()
        qrPollJob = scope.launch {
            var attempts = 0
            while (isActive && attempts < 72) { // 最长约 3 分钟
                delay(2_500L)
                attempts++
                val status = runCatching { repository.queryOrderStatus(orderId, payId) }.getOrNull()
                if (status != null && status.isPaid) {
                    state.update {
                        it.copy(
                            rechargeSheet = it.rechargeSheet.copy(
                                qrPolling = false,
                                step = RechargeStep.RESULT,
                                resultSuccess = true,
                                resultTitle = "充值成功",
                                resultMessage = status.successDate.takeIf { d -> d.isNotBlank() }
                                    ?.let { d -> "支付已到账 · $d" }
                                    ?: "扫码支付已成功到账",
                                resultAmountYuan = status.actualAmtYuan,
                            ),
                        )
                    }
                    onRefreshAll()
                    return@launch
                }
            }
            state.update {
                it.copy(rechargeSheet = it.rechargeSheet.copy(qrPolling = false))
            }
        }
    }

    fun checkQrPaymentNow() {
        val sheet = state.value.rechargeSheet
        val orderId = sheet.orderInfo?.orderId ?: return
        val payId = sheet.selectedPayMethod?.payId
        scope.launch {
            state.update { it.copy(rechargeSheet = it.rechargeSheet.copy(loading = true, error = null)) }
            val status = runCatching { repository.queryOrderStatus(orderId, payId) }.getOrNull()
            if (status != null && status.isPaid) {
                qrPollJob?.cancel()
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            loading = false,
                            qrPolling = false,
                            step = RechargeStep.RESULT,
                            resultSuccess = true,
                            resultTitle = "充值成功",
                            resultMessage = "扫码支付已成功到账",
                            resultAmountYuan = status.actualAmtYuan,
                        ),
                    )
                }
                onRefreshAll()
            } else {
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            loading = false,
                            error = "暂未检测到到账，如已完成支付请稍候再试",
                        ),
                    )
                }
            }
        }
    }

    fun stepBackRechargeSheet() {
        val sheet = state.value.rechargeSheet
        if (sheet.loading) return
        when (sheet.step) {
            RechargeStep.PAY_METHOD -> {
                val draftOrderId = sheet.orderInfo?.orderId
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            step = RechargeStep.AMOUNT,
                            orderInfo = null,
                            selectedPayMethod = null,
                            error = null,
                        ),
                    )
                }
                if (!draftOrderId.isNullOrBlank()) {
                    scope.launch { repository.cancelOrder(draftOrderId) }
                }
            }

            RechargeStep.QR_CODE -> {
                qrPollJob?.cancel()
                qrPollJob = null
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            step = RechargeStep.PAY_METHOD,
                            qrCodeUrl = null,
                            qrPolling = false,
                            error = null,
                        ),
                    )
                }
            }

            else -> Unit
        }
    }

    fun dismissRechargeSheet() {
        qrPollJob?.cancel()
        qrPollJob = null
        val sheet = state.value.rechargeSheet
        // 仅在尚未发起支付的收银台草稿态取消订单；进入扫码页后不再自动删单，避免误删刚支付成功的订单
        val draftOrderId = if (sheet.step == RechargeStep.PAY_METHOD) sheet.orderInfo?.orderId else null
        state.update { it.copy(rechargeSheet = RechargeSheetState()) }
        if (!draftOrderId.isNullOrBlank()) {
            scope.launch { repository.cancelOrder(draftOrderId) }
        }
    }

    fun onCleared() {
        qrPollJob?.cancel()
    }
}
