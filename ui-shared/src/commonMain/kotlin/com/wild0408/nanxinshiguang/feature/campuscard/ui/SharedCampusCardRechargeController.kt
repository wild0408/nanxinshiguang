package com.wild0408.nanxinshiguang.feature.campuscard.ui

import com.wild0408.nanxinshiguang.app.CampusServices
import com.wild0408.nanxinshiguang.app.friendlyErrorMessage
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardApi
import com.wild0408.nanxinshiguang.feature.campuscard.data.CashierOrderInfo
import com.wild0408.nanxinshiguang.feature.campuscard.data.CashierOrderStatus
import com.wild0408.nanxinshiguang.feature.campuscard.data.CashierPayMethod
import com.wild0408.nanxinshiguang.feature.campuscard.data.CashierPayResult
import com.wild0408.nanxinshiguang.feature.campuscard.data.ElecLocationOption
import com.wild0408.nanxinshiguang.feature.campuscard.data.ElecRoomThirdData
import com.wild0408.nanxinshiguang.feature.campuscard.data.RechargeFeeConfig
import com.wild0408.nanxinshiguang.feature.campuscard.data.RechargeTargetOption
import com.wild0408.nanxinshiguang.feature.campuscard.data.SecureNumberKeyboard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class KeyboardPurpose {
    UNLOST_CARD,
    CASHIER_PAY,
}

/**
 * 跨平台校园一卡通操作控制器（对齐 Android `CampusCardRechargeDelegate` + `CampusCardElectricityLocationHelper`
 * + `CampusCardViewModel` 的充值/挂失/解挂/限额/安全键盘逻辑）：
 * - 电子账户充值与宿舍电费充值、收银台下单、直充/密码支付、二维码轮询；
 * - 安全键盘输入挂失解挂密码与支付密码；
 * - 挂失与消费限额修改；
 * - 电费充值宿舍三级联动只读复用当前电费页绑定，不回写电费配置。
 */
internal class SharedCampusCardRechargeController(
    private val scope: CoroutineScope,
    private val services: CampusServices,
    private val getState: () -> CampusCardUiState,
    private val setState: (CampusCardUiState) -> Unit,
    private val onRefreshAll: () -> Unit,
) {
    private val api get() = services.runtime.campusCardApi

    private var qrPollJob: Job? = null
    private var feeConfigPreloadJob: Job? = null
    private var elecLocationJob: Job? = null
    private var elecBalanceJob: Job? = null
    private var keyboardJob: Job? = null
    private var cachedElecAccountFeeConfig: RechargeFeeConfig? = null
    private var cachedElectricityFeeConfig: RechargeFeeConfig? = null
    private var keyboardPurpose: KeyboardPurpose = KeyboardPurpose.UNLOST_CARD

    private fun update(transform: (CampusCardUiState) -> CampusCardUiState) {
        setState(transform(getState()))
    }

    private suspend fun <T> withCard(block: suspend (String) -> T): T = services.withCard(block)

    private suspend fun facadeFeeConfig(itemId: String): RechargeFeeConfig =
        withCard { api.getRechargeFeeConfig(it, itemId) }

    private suspend fun facadeElectricityLocations(
        level: Int,
        campusId: String? = null,
        buildingId: String? = null,
    ): List<ElecLocationOption> = withCard { api.getElectricityLocations(it, level, campusId, buildingId) }

    private suspend fun facadeElectricityThirdData(
        campusId: String,
        buildingId: String,
        roomId: String,
        customInfo: String,
    ): ElecRoomThirdData = withCard { api.getElectricityRoomThirdData(it, campusId, buildingId, roomId, customInfo) }

    private suspend fun facadeCreateOrderAndFetchCashier(
        targetAccountId: String,
        amountYuan: Double,
    ): CashierOrderInfo = withCard { token ->
        val orderId = api.createRechargeOrder(token, targetAccountId, amountYuan)
        api.getCashierPayInfo(token, orderId)
    }

    private suspend fun facadeCreateElectricityOrderAndFetchCashier(
        campusId: String,
        buildingId: String,
        roomId: String,
        customInfo: String,
        amountYuan: Double,
        viewFlag: String,
    ): CashierOrderInfo = withCard { token ->
        val third = api.getElectricityRoomThirdData(token, campusId, buildingId, roomId, customInfo)
        val orderId = api.createElectricityOrder(token, amountYuan, third.thirdPartyJson, viewFlag)
        api.getCashierPayInfo(token, orderId)
    }

    private suspend fun facadeSubmitPay(
        orderId: String,
        method: CashierPayMethod,
        encodedPassword: String?,
        fallbackAccountNo: String?,
        fallbackCccType: String?,
    ): CashierPayResult = withCard { token ->
        var resolvedAcc = fallbackAccountNo
        var resolvedCcc = fallbackCccType
        if (method.isCardOrAccount) {
            val (acc, ccc) = runCatching {
                api.fetchCashierDeductAccount(token, orderId, method)
            }.getOrDefault(null to null)
            if (!acc.isNullOrBlank()) resolvedAcc = acc
            if (!ccc.isNullOrBlank()) resolvedCcc = ccc
        }
        api.submitCashierPay(
            token = token,
            orderId = orderId,
            method = method,
            encodedPassword = encodedPassword,
            accountNo = resolvedAcc,
            cccType = resolvedCcc,
        )
    }

    private suspend fun facadeQueryOrderStatus(orderId: String, payId: String?): CashierOrderStatus? =
        withCard { api.queryOrderStatus(it, orderId, payId) }

    private suspend fun facadeCancelOrder(orderId: String) {
        runCatching { withCard { api.deleteOrder(it, orderId) } }
    }

    private suspend fun facadeLostCard(account: String): String = withCard { api.lostCard(it, account) }

    private suspend fun facadeUnlostCard(account: String, encodedPassword: String?): String =
        withCard { api.unlostCard(it, account, encodedPassword) }

    private suspend fun facadeModifyPayLimit(
        account: String,
        accType: String,
        dayCostLimitYuan: Double,
        singleLimitYuan: Double,
        nonPwdLimitYuan: Double,
    ): String = withCard {
        api.modifyPayLimit(
            token = it,
            account = account,
            accType = accType,
            dayCostLimitYuan = dayCostLimitYuan,
            singleLimitYuan = singleLimitYuan,
            nonPwdLimitYuan = nonPwdLimitYuan,
        )
    }

    private suspend fun facadeSecureKeyboard(): SecureNumberKeyboard = withCard { api.getSecureNumberKeyboard(it) }

    // ==================== 充值 ====================

    fun preloadRechargeFeeConfigs() {
        if (cachedElecAccountFeeConfig != null && cachedElectricityFeeConfig != null) return
        feeConfigPreloadJob?.cancel()
        feeConfigPreloadJob = scope.launch {
            delay(400L)
            if (cachedElecAccountFeeConfig == null) {
                cachedElecAccountFeeConfig = runCatching {
                    facadeFeeConfig(CampusCardApi.RECHARGE_FEE_ITEM_ID)
                }.getOrNull()
            }
            if (cachedElectricityFeeConfig == null) {
                cachedElectricityFeeConfig = runCatching {
                    facadeFeeConfig(CampusCardApi.ELECTRICITY_FEE_ITEM_ID)
                }.getOrNull()
            }
        }
    }

    private fun defaultQuickAmountText(cfg: RechargeFeeConfig?): String {
        val quick = cfg?.quickAmounts?.firstOrNull() ?: 50.0
        return if (quick % 1.0 == 0.0) quick.toLong().toString() else formatDecimal(quick, 2)
    }

    fun openRechargeSheet() {
        val card = getState().card ?: return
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
        update {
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
                val cfg = runCatching {
                    facadeFeeConfig(CampusCardApi.RECHARGE_FEE_ITEM_ID)
                }.getOrNull()
                if (cfg != null) {
                    cachedElecAccountFeeConfig = cfg
                    update { current ->
                        // 仅当弹窗仍在电子账户充值金额步时回填档位，避免覆盖用户已切换的页面/输入。
                        if (!current.rechargeSheet.visible ||
                            current.rechargeSheet.mode != RechargeMode.ELEC_ACCOUNT ||
                            current.rechargeSheet.step != RechargeStep.AMOUNT
                        ) {
                            current
                        } else {
                            current.copy(
                                rechargeSheet = current.rechargeSheet.copy(
                                    loading = false,
                                    feeConfig = cfg,
                                    amountInput = defaultQuickAmountText(cfg),
                                    error = null,
                                ),
                            )
                        }
                    }
                } else {
                    update { current ->
                        if (current.rechargeSheet.visible &&
                            current.rechargeSheet.loading &&
                            current.rechargeSheet.mode == RechargeMode.ELEC_ACCOUNT
                        ) {
                            current.copy(
                                rechargeSheet = current.rechargeSheet.copy(
                                    loading = false,
                                    error = "加载充值档位失败，请稍后重试",
                                ),
                            )
                        } else {
                            current
                        }
                    }
                }
            }
        }
    }

    fun openElectricityRechargeSheet() {
        val cachedCfg = cachedElectricityFeeConfig
        val preBound = services.dorm
        val configLoaded = preBound != null
        fun option(loc: com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityLocation) =
            ElecLocationOption(loc.name, loc.value)
        val initCampus = preBound?.let { option(it.campus) }
        val initBuilding = preBound?.let { option(it.building) }
        val initRoom = preBound?.let { option(it.room) }
        val initBalanceHint = preBound?.history?.lastOrNull()?.second?.let {
            "当前约余 ${formatDecimal(it, 2)} 度"
        }

        update {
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
        scope.launch {
            val boundElec = if (!configLoaded) runCatching { services.dormStore?.read() }.getOrNull() else preBound
            val cfg = cachedCfg ?: runCatching {
                facadeFeeConfig(CampusCardApi.ELECTRICITY_FEE_ITEM_ID)
            }.getOrNull()?.also { cachedElectricityFeeConfig = it }

            val defaultCampus = boundElec?.let { option(it.campus) }
            val defaultBuilding = boundElec?.let { option(it.building) }
            val defaultRoom = boundElec?.let { option(it.room) }
            val balanceHint = boundElec?.history?.lastOrNull()?.second?.let {
                "当前约余 ${formatDecimal(it, 2)} 度"
            }

            if (!configLoaded || cachedCfg == null) {
                update { uiState ->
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
                loadElecCampuses()
            } else if (defaultCampus != null && defaultBuilding != null) {
                refreshElecRoomBalanceHint(defaultCampus, defaultBuilding, defaultRoom)
            }
        }
    }

    fun startEditingElecRoom() {
        update { it.copy(rechargeSheet = it.rechargeSheet.copy(elecEditingRoom = true, error = null)) }
        if (getState().rechargeSheet.elecCampuses.isEmpty()) loadElecCampuses()
    }

    fun cancelEditingElecRoom() {
        if (getState().rechargeSheet.elecRoom != null) {
            update { it.copy(rechargeSheet = it.rechargeSheet.copy(elecEditingRoom = false, error = null)) }
        }
    }

    private fun loadElecCampuses() {
        elecLocationJob?.cancel()
        elecLocationJob = scope.launch {
            update { it.copy(rechargeSheet = it.rechargeSheet.copy(elecLocationLoading = true, error = null)) }
            try {
                val list = facadeElectricityLocations(level = 0)
                update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            elecCampuses = list,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            error = friendlyErrorMessage(e, "加载校区列表失败"),
                        ),
                    )
                }
            }
        }
    }

    fun selectElecCampus(campus: ElecLocationOption) {
        update {
            it.copy(
                rechargeSheet = it.rechargeSheet.copy(
                    elecCampus = campus,
                    elecBuilding = null,
                    elecRoom = null,
                    elecBuildings = emptyList(),
                    elecRooms = emptyList(),
                    elecRoomBalanceHint = null,
                    elecLocationLoading = true,
                    error = null,
                ),
            )
        }
        elecLocationJob?.cancel()
        elecLocationJob = scope.launch {
            try {
                val buildings = facadeElectricityLocations(level = 1, campusId = campus.value)
                update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            elecBuildings = buildings,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            error = friendlyErrorMessage(e, "加载楼栋列表失败"),
                        ),
                    )
                }
            }
        }
    }

    fun selectElecBuilding(building: ElecLocationOption) {
        val campus = getState().rechargeSheet.elecCampus ?: return
        update {
            it.copy(
                rechargeSheet = it.rechargeSheet.copy(
                    elecBuilding = building,
                    elecRoom = null,
                    elecRooms = emptyList(),
                    elecRoomBalanceHint = null,
                    elecLocationLoading = true,
                    error = null,
                ),
            )
        }
        elecLocationJob?.cancel()
        elecLocationJob = scope.launch {
            try {
                val rooms = facadeElectricityLocations(
                    level = 2,
                    campusId = campus.value,
                    buildingId = building.value,
                )
                update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            elecRooms = rooms,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            error = friendlyErrorMessage(e, "加载房间列表失败"),
                        ),
                    )
                }
            }
        }
    }

    fun selectElecRoom(room: ElecLocationOption) {
        val sheet = getState().rechargeSheet
        val campus = sheet.elecCampus ?: return
        val building = sheet.elecBuilding ?: return
        update {
            it.copy(
                rechargeSheet = it.rechargeSheet.copy(
                    elecRoom = room,
                    elecEditingRoom = false,
                    elecRoomBalanceHint = "正在查询剩余电量...",
                    error = null,
                ),
            )
        }
        refreshElecRoomBalanceHint(campus, building, room)
    }

    private fun refreshElecRoomBalanceHint(
        campus: ElecLocationOption,
        building: ElecLocationOption,
        room: ElecLocationOption,
    ) {
        elecBalanceJob?.cancel()
        elecBalanceJob = scope.launch {
            val customInfo = "${campus.name} ${building.name} ${room.name}"
            val hint = runCatching {
                facadeElectricityThirdData(
                    campusId = campus.value,
                    buildingId = building.value,
                    roomId = room.value,
                    customInfo = customInfo,
                ).balanceText?.let { "当前剩余电量 $it 度" }
            }.getOrNull()
            if (hint != null) {
                update { uiState ->
                    if (uiState.rechargeSheet.elecRoom?.value == room.value) {
                        uiState.copy(rechargeSheet = uiState.rechargeSheet.copy(elecRoomBalanceHint = hint))
                    } else {
                        uiState
                    }
                }
            }
        }
    }

    fun updateRechargeTarget(targetId: String) {
        update { it.copy(rechargeSheet = it.rechargeSheet.copy(selectedTargetId = targetId, error = null)) }
    }

    fun updateRechargeAmount(raw: String) {
        val onlyInt = getState().rechargeSheet.feeConfig?.onlyInt == true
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
        update { it.copy(rechargeSheet = it.rechargeSheet.copy(amountInput = filtered, error = null)) }
    }

    fun proceedToPayMethod() {
        val sheet = getState().rechargeSheet
        if (sheet.loading) return
        val amount = sheet.amountInput.toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "请输入正确的充值金额")) }
            return
        }
        val cfg = sheet.feeConfig
        if (cfg?.onlyInt == true && amount % 1.0 != 0.0) {
            update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "当前仅支持整数金额充值")) }
            return
        }
        val minAmount = cfg?.minAmount
        if (minAmount != null && amount < minAmount) {
            update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "单次充值不能低于 $minAmount 元")) }
            return
        }
        val maxAmount = cfg?.maxAmount
        if (maxAmount != null && amount > maxAmount) {
            update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "单次充值不能超过 $maxAmount 元")) }
            return
        }
        if (sheet.mode == RechargeMode.ELEC_ACCOUNT) {
            if (sheet.selectedTargetId.isBlank()) {
                update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "未检测到可充值的电子账户")) }
                return
            }
        } else {
            if (sheet.elecCampus == null || sheet.elecBuilding == null || sheet.elecRoom == null) {
                update { it.copy(rechargeSheet = it.rechargeSheet.copy(error = "请先选择要充值的宿舍房间")) }
                return
            }
        }

        scope.launch {
            update { it.copy(rechargeSheet = it.rechargeSheet.copy(loading = true, error = null)) }
            try {
                val orderInfo = if (sheet.mode == RechargeMode.ELEC_ACCOUNT) {
                    facadeCreateOrderAndFetchCashier(
                        targetAccountId = sheet.selectedTargetId,
                        amountYuan = amount,
                    )
                } else {
                    val c = sheet.elecCampus!!
                    val b = sheet.elecBuilding!!
                    val r = sheet.elecRoom!!
                    facadeCreateElectricityOrderAndFetchCashier(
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
                update {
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
            } catch (e: Throwable) {
                update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            loading = false,
                            error = friendlyErrorMessage(e, "生成充值订单失败"),
                        ),
                    )
                }
            }
        }
    }

    fun selectPayMethod(method: CashierPayMethod) {
        update { it.copy(rechargeSheet = it.rechargeSheet.copy(selectedPayMethod = method, error = null)) }
    }

    fun confirmCashierPay() {
        val sheet = getState().rechargeSheet
        if (sheet.loading) return
        val order = sheet.orderInfo ?: return
        val method = sheet.selectedPayMethod ?: return
        if (!method.noPassword && method.isCardOrAccount) {
            keyboardPurpose = KeyboardPurpose.CASHIER_PAY
            openSecureKeyboard(
                title = "输入支付密码",
                subtitle = "${method.name} · ¥${formatDecimal(order.tranAmtYuan, 2)}",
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
        val card = getState().card
        val fallbackAcc = card?.account
        val fallbackCcc = card?.subAccounts?.firstOrNull()?.type
        scope.launch {
            update { it.copy(rechargeSheet = it.rechargeSheet.copy(loading = true, error = null)) }
            try {
                when (
                    val result = facadeSubmitPay(
                        orderId = orderId,
                        method = method,
                        encodedPassword = encodedPassword,
                        fallbackAccountNo = fallbackAcc,
                        fallbackCccType = fallbackCcc,
                    )
                ) {
                    is CashierPayResult.DirectSuccess -> {
                        val status = runCatching {
                            delay(800L)
                            facadeQueryOrderStatus(orderId, result.payId)
                        }.getOrNull()
                        val confirmedPaid = status?.isPaid == true
                        val isPending = status == null || status.status == 0
                        update {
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
                                        confirmedPaid -> status?.successDate?.takeIf { d -> d.isNotBlank() }
                                            ?.let { d -> "${method.name}已到账 · $d" }
                                            ?: "${method.name}已成功到账，余额将自动更新"
                                        isPending -> "${method.name}已受理，入账可能存在短暂延迟，请稍后刷新余额或查看账单确认"
                                        else -> status?.detail?.takeIf { d -> d.isNotBlank() }
                                            ?: "订单状态异常（code=${status?.status}），请查看账单确认"
                                    },
                                    resultAmountYuan = status?.actualAmtYuan ?: it.rechargeSheet.orderInfo?.tranAmtYuan,
                                ),
                            )
                        }
                        onRefreshAll()
                    }

                    is CashierPayResult.QrCodeRequired -> {
                        update {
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
                        update {
                            it.copy(
                                rechargeSheet = it.rechargeSheet.copy(
                                    loading = false,
                                    error = result.message,
                                ),
                            )
                        }
                    }

                    is CashierPayResult.ExternalUrl -> {
                        update {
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
                        update { it.copy(rechargeSheet = it.rechargeSheet.copy(loading = false)) }
                        keyboardPurpose = KeyboardPurpose.CASHIER_PAY
                        openSecureKeyboard("输入支付密码", result.message)
                    }

                    is CashierPayResult.Failure -> {
                        update {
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
            } catch (e: Throwable) {
                update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            loading = false,
                            error = friendlyErrorMessage(e, "发起支付失败"),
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
            while (isActive && attempts < 72) {
                delay(2_500L)
                attempts++
                val status = runCatching { facadeQueryOrderStatus(orderId, payId) }.getOrNull()
                if (status != null && status.isPaid) {
                    update {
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
            update { it.copy(rechargeSheet = it.rechargeSheet.copy(qrPolling = false)) }
        }
    }

    fun checkQrPaymentNow() {
        val sheet = getState().rechargeSheet
        val orderId = sheet.orderInfo?.orderId ?: return
        val payId = sheet.selectedPayMethod?.payId
        scope.launch {
            update { it.copy(rechargeSheet = it.rechargeSheet.copy(loading = true, error = null)) }
            val status = runCatching { facadeQueryOrderStatus(orderId, payId) }.getOrNull()
            if (status != null && status.isPaid) {
                qrPollJob?.cancel()
                update {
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
                update {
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
        val sheet = getState().rechargeSheet
        if (sheet.loading) return
        when (sheet.step) {
            RechargeStep.PAY_METHOD -> {
                val draftOrderId = sheet.orderInfo?.orderId
                update {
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
                    scope.launch { facadeCancelOrder(draftOrderId) }
                }
            }

            RechargeStep.QR_CODE -> {
                qrPollJob?.cancel()
                qrPollJob = null
                update {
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
        val sheet = getState().rechargeSheet
        val draftOrderId = if (sheet.step == RechargeStep.PAY_METHOD) sheet.orderInfo?.orderId else null
        update { it.copy(rechargeSheet = RechargeSheetState()) }
        if (!draftOrderId.isNullOrBlank()) {
            scope.launch { facadeCancelOrder(draftOrderId) }
        }
    }

    // ==================== 挂失 / 解挂 / 限额 / 安全键盘 ====================

    fun lostCard() {
        val account = getState().card?.account ?: return
        scope.launch {
            update { it.copy(actionLoading = true) }
            try {
                val msg = facadeLostCard(account)
                update { it.copy(actionLoading = false, toastMessage = msg) }
                onRefreshAll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                update { it.copy(actionLoading = false, toastMessage = friendlyErrorMessage(e, "挂失失败")) }
            }
        }
    }

    fun openUnlostKeyboard() {
        keyboardPurpose = KeyboardPurpose.UNLOST_CARD
        openSecureKeyboard(
            title = "输入校园卡密码解挂",
            subtitle = "请点击下方安全键盘输入 6 位查询密码",
        )
    }

    private fun openSecureKeyboard(title: String, subtitle: String) {
        update {
            it.copy(
                keyboardDialog = SecureKeyboardDialogState(
                    visible = true,
                    title = title,
                    subtitle = subtitle,
                    loading = true,
                ),
            )
        }
        reloadSecureKeyboard()
    }

    fun reloadSecureKeyboard() {
        keyboardJob?.cancel()
        keyboardJob = scope.launch {
            update {
                it.copy(keyboardDialog = it.keyboardDialog.copy(loading = true, inputMapped = "", error = null))
            }
            try {
                val kb = facadeSecureKeyboard()
                update { it.copy(keyboardDialog = it.keyboardDialog.copy(loading = false, keyboard = kb)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                update {
                    it.copy(
                        keyboardDialog = it.keyboardDialog.copy(
                            loading = false,
                            error = friendlyErrorMessage(e, "安全键盘加载失败"),
                        ),
                    )
                }
            }
        }
    }

    fun dismissSecureKeyboard() {
        update { it.copy(keyboardDialog = SecureKeyboardDialogState()) }
    }

    fun onSecureKeyClick(index: Int) {
        val dlg = getState().keyboardDialog
        if (dlg.submitting || dlg.loading) return
        val kb = dlg.keyboard ?: return
        val mapped = kb.charAt(index) ?: return
        if (dlg.inputMapped.length >= 6) return
        val updated = dlg.inputMapped + mapped
        update { it.copy(keyboardDialog = it.keyboardDialog.copy(inputMapped = updated, error = null)) }
        if (updated.length == 6) {
            submitSecureKeyboardPassword(kb.encodePassword(updated))
        }
    }

    fun onSecureKeyBackspace() {
        val dlg = getState().keyboardDialog
        if (dlg.submitting || dlg.inputMapped.isEmpty()) return
        update {
            it.copy(keyboardDialog = it.keyboardDialog.copy(inputMapped = dlg.inputMapped.dropLast(1)))
        }
    }

    private fun submitSecureKeyboardPassword(encodedPassword: String) {
        scope.launch {
            update { it.copy(keyboardDialog = it.keyboardDialog.copy(submitting = true, error = null)) }
            when (keyboardPurpose) {
                KeyboardPurpose.UNLOST_CARD -> {
                    val account = getState().card?.account ?: return@launch
                    try {
                        val msg = facadeUnlostCard(account, encodedPassword)
                        update {
                            it.copy(
                                keyboardDialog = SecureKeyboardDialogState(),
                                toastMessage = msg,
                            )
                        }
                        onRefreshAll()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        update {
                            it.copy(
                                keyboardDialog = it.keyboardDialog.copy(
                                    submitting = false,
                                    inputMapped = "",
                                    error = friendlyErrorMessage(e, "密码错误或解挂失败"),
                                ),
                            )
                        }
                        reloadSecureKeyboard()
                    }
                }

                KeyboardPurpose.CASHIER_PAY -> {
                    val sheet = getState().rechargeSheet
                    val order = sheet.orderInfo ?: return@launch
                    val method = sheet.selectedPayMethod ?: return@launch
                    update { it.copy(keyboardDialog = SecureKeyboardDialogState()) }
                    executeCashierPay(order.orderId, method, encodedPassword)
                }
            }
        }
    }

    fun modifyPayLimit(
        accType: String,
        dayCostLimitYuan: Double,
        singleLimitYuan: Double,
        nonPwdLimitYuan: Double,
        onSuccess: () -> Unit,
    ) {
        val account = getState().card?.account ?: return
        scope.launch {
            update { it.copy(actionLoading = true) }
            try {
                val msg = facadeModifyPayLimit(
                    account = account,
                    accType = accType,
                    dayCostLimitYuan = dayCostLimitYuan,
                    singleLimitYuan = singleLimitYuan,
                    nonPwdLimitYuan = nonPwdLimitYuan,
                )
                update { it.copy(actionLoading = false, toastMessage = msg) }
                onSuccess()
                onRefreshAll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                update { it.copy(actionLoading = false, toastMessage = friendlyErrorMessage(e, "限额修改失败")) }
            }
        }
    }

    fun onCleared() {
        qrPollJob?.cancel()
        feeConfigPreloadJob?.cancel()
        elecLocationJob?.cancel()
        elecBalanceJob?.cancel()
        keyboardJob?.cancel()
    }
}
