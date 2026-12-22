package com.wild0408.nanxinshiguang.feature.campuscard.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardAccount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardBillItem
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardCategoryStat
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTrendPoint
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverCount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverType
import com.wild0408.nanxinshiguang.feature.campuscard.data.CashierOrderInfo
import com.wild0408.nanxinshiguang.feature.campuscard.data.CashierPayMethod
import com.wild0408.nanxinshiguang.feature.campuscard.data.ElecLocationOption
import com.wild0408.nanxinshiguang.feature.campuscard.data.RechargeFeeConfig
import com.wild0408.nanxinshiguang.feature.campuscard.data.RechargeTargetOption
import com.wild0408.nanxinshiguang.feature.campuscard.data.SecureNumberKeyboard
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

enum class CampusCardTab { BILLS, STATS }

enum class RechargeMode {
    ELEC_ACCOUNT,
    ELECTRICITY,
}

enum class RechargeStep {
    AMOUNT,
    PAY_METHOD,
    QR_CODE,
    RESULT,
}

@Immutable
data class RechargeSheetState(
    val visible: Boolean = false,
    val mode: RechargeMode = RechargeMode.ELEC_ACCOUNT,
    val step: RechargeStep = RechargeStep.AMOUNT,
    val feeConfig: RechargeFeeConfig? = null,
    val targets: List<RechargeTargetOption> = emptyList(),
    val selectedTargetId: String = "",
    // 电费充值宿舍选择（默认读取电费页绑定宿舍，支持在弹窗内自行更改且不覆盖电费页绑定）
    val elecCampus: ElecLocationOption? = null,
    val elecBuilding: ElecLocationOption? = null,
    val elecRoom: ElecLocationOption? = null,
    val elecCampuses: List<ElecLocationOption> = emptyList(),
    val elecBuildings: List<ElecLocationOption> = emptyList(),
    val elecRooms: List<ElecLocationOption> = emptyList(),
    val elecLocationLoading: Boolean = false,
    val elecEditingRoom: Boolean = false,
    val elecRoomBalanceHint: String? = null,
    val amountInput: String = "50",
    val loading: Boolean = false,
    val orderInfo: CashierOrderInfo? = null,
    val selectedPayMethod: CashierPayMethod? = null,
    val qrCodeUrl: String? = null,
    val qrPayMethodName: String = "",
    val qrPolling: Boolean = false,
    val resultSuccess: Boolean = false,
    val resultTitle: String = "",
    val resultMessage: String = "",
    val resultAmountYuan: Double? = null,
    val error: String? = null,
)

@Immutable
data class SecureKeyboardDialogState(
    val visible: Boolean = false,
    val title: String = "",
    val subtitle: String = "",
    val loading: Boolean = false,
    val submitting: Boolean = false,
    val keyboard: SecureNumberKeyboard? = null,
    val inputMapped: String = "",
    val error: String? = null,
)

@Immutable
data class CampusCardUiState(
    val initialized: Boolean = false,
    val notLoggedIn: Boolean = false,
    val loadingOverview: Boolean = false,
    val cachedSummary: CampusCardSummaryCache? = null,
    val card: CampusCardAccount? = null,
    val error: String? = null,
    val toastMessage: String? = null,

    val activeTab: CampusCardTab = CampusCardTab.BILLS,

    // 账单流水
    val turnoverTypes: List<CampusCardTurnoverType> = emptyList(),
    val selectedTypeId: String? = null,
    val searchQuery: String = "",
    val selectedYearMonth: String = campusCardCurrentYearMonthString(),
    val filterByMonth: Boolean = true,
    val bills: List<CampusCardBillItem> = emptyList(),
    val billsTotal: Int = 0,
    val billsPage: Int = 1,
    val billsNextPage: Int = 2,
    val loadingBills: Boolean = false,
    val loadingMoreBills: Boolean = false,
    val billSyncing: Boolean = false,
    val billLastSyncedAt: Long? = null,
    val billSummary: CampusCardTurnoverCount = CampusCardTurnoverCount(0L, 0L),

    // 消费统计
    val statsYearly: Boolean = false,
    val statsYear: Int = campusCardCurrentYearInt(),
    val statsMonth: Int = campusCardCurrentMonthInt(),
    val statsLoading: Boolean = false,
    val statsSummary: CampusCardTurnoverCount = CampusCardTurnoverCount(0L, 0L),
    val trendPoints: List<CampusCardTrendPoint> = emptyList(),
    val expenseCategories: List<CampusCardCategoryStat> = emptyList(),

    // 挂失/解挂 & 限额操作状态
    val actionLoading: Boolean = false,
    val keyboardDialog: SecureKeyboardDialogState = SecureKeyboardDialogState(),
    val rechargeSheet: RechargeSheetState = RechargeSheetState(),
) {
    val canShiftBillMonthForward: Boolean
        get() {
            val (y, m) = campusCardParseYearMonth(selectedYearMonth)
            val curY = campusCardCurrentYearInt()
            val curM = campusCardCurrentMonthInt()
            return y < curY || (y == curY && m < curM)
        }

    val canShiftStatsPeriodForward: Boolean
        get() {
            val curY = campusCardCurrentYearInt()
            val curM = campusCardCurrentMonthInt()
            return if (statsYearly) {
                statsYear < curY
            } else {
                statsYear < curY || (statsYear == curY && statsMonth < curM)
            }
        }
}

@Immutable
data class CampusCardActions(
    val onConsumeToast: () -> Unit = {},
    val onRefreshAll: (forceNetwork: Boolean) -> Unit = {},
    val onOpenRechargeSheet: () -> Unit = {},
    val onOpenElectricityRechargeSheet: () -> Unit = {},
    val onOpenUnlostKeyboard: () -> Unit = {},
    val onLostCard: () -> Unit = {},
    val onSwitchTab: (CampusCardTab) -> Unit = {},
    val onUpdateSearchQuery: (String) -> Unit = {},
    val onSubmitSearch: () -> Unit = {},
    val onClearSearch: () -> Unit = {},
    val onSelectTurnoverType: (String?) -> Unit = {},
    val onShiftBillMonth: (Int) -> Unit = {},
    val onToggleFilterByMonth: (Boolean) -> Unit = {},
    val onLoadMoreBills: () -> Unit = {},
    val onSetStatsYearly: (Boolean) -> Unit = {},
    val onShiftStatsPeriod: (Int) -> Unit = {},
    val onDismissRechargeSheet: () -> Unit = {},
    val onStepBackRechargeSheet: () -> Unit = {},
    val onUpdateRechargeTarget: (String) -> Unit = {},
    val onUpdateRechargeAmount: (String) -> Unit = {},
    val onStartEditingElecRoom: () -> Unit = {},
    val onCancelEditingElecRoom: () -> Unit = {},
    val onSelectElecCampus: (ElecLocationOption) -> Unit = {},
    val onSelectElecBuilding: (ElecLocationOption) -> Unit = {},
    val onSelectElecRoom: (ElecLocationOption) -> Unit = {},
    val onProceedToPayMethod: () -> Unit = {},
    val onSelectPayMethod: (CashierPayMethod) -> Unit = {},
    val onConfirmCashierPay: () -> Unit = {},
    val onCheckQrPaymentNow: () -> Unit = {},
    val onDismissSecureKeyboard: () -> Unit = {},
    val onSecureKeyClick: (Int) -> Unit = {},
    val onSecureKeyBackspace: () -> Unit = {},
    val onReloadSecureKeyboard: () -> Unit = {},
    val onModifyPayLimit: (
        accType: String,
        dayLimit: Double,
        singleLimit: Double,
        nonPwdLimit: Double,
        onSuccess: () -> Unit,
    ) -> Unit = { _, _, _, _, _ -> },
    val onSaveQrCode: ((qrUrl: String, fileName: String) -> Unit)? = null,
)

private fun currentLocalDate() =
    Instant.fromEpochMilliseconds(currentTimeMillis()).toLocalDateTime(TimeZone.currentSystemDefault()).date

fun campusCardCurrentYearInt(): Int = currentLocalDate().year

fun campusCardCurrentMonthInt(): Int = currentLocalDate().month.number

fun campusCardCurrentYearMonthString(): String {
    val d = currentLocalDate()
    return "${d.year.toString().padStart(4, '0')}-${d.month.number.toString().padStart(2, '0')}"
}

fun campusCardParseYearMonth(ym: String): Pair<Int, Int> {
    val parts = ym.split("-")
    val y = parts.getOrNull(0)?.toIntOrNull() ?: campusCardCurrentYearInt()
    val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 12) ?: campusCardCurrentMonthInt()
    return y to m
}

fun campusCardMonthDateBounds(ym: String): Pair<String, String> {
    val (y, m) = campusCardParseYearMonth(ym)
    val maxDay = when (m) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if ((y % 4 == 0 && y % 100 != 0) || (y % 400 == 0)) 29 else 28
        else -> 30
    }
    val ys = y.toString().padStart(4, '0')
    val ms = m.toString().padStart(2, '0')
    val ds = maxDay.toString().padStart(2, '0')
    return "$ys-$ms-01" to "$ys-$ms-$ds"
}
