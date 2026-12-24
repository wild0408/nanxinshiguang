package com.wild0408.nanxinshiguang.feature.campuscard.data

import kotlinx.serialization.Serializable

/**
 * 校园一卡通子账户（如电子账户）。
 * 接口金额字段均以「分」为单位，转换为元需 `/ 100.0`。
 */
@Serializable
data class CampusCardSubAccount(
    val type: String,
    val name: String,
    val balanceFen: Long,
    val dayCostAmtFen: Long = 0L,
    val dayCostLimitFen: Long = 0L,
    val singleLimitFen: Long = 0L,
    val nonPwdLimitFen: Long = 0L,
) {
    val balanceYuan: Double get() = balanceFen / 100.0
    val dayCostAmtYuan: Double get() = dayCostAmtFen / 100.0
    val dayCostLimitYuan: Double get() = dayCostLimitFen / 100.0
    val singleLimitYuan: Double get() = singleLimitFen / 100.0
    val nonPwdLimitYuan: Double get() = nonPwdLimitFen / 100.0
}

/**
 * 校园卡主账户信息。
 */
@Serializable
data class CampusCardAccount(
    val account: String,
    val cardName: String = "校园卡",
    val dbBalanceFen: Long = 0L,
    val unsettleAmountFen: Long = 0L,
    val elecAccAmtFen: Long = 0L,
    val lostFlag: Int = 0,
    val freezeFlag: Int = 0,
    val accStatus: Int = 0,
    val bankAcc: String = "",
    val phone: String = "",
    val createDate: String = "",
    val subAccounts: List<CampusCardSubAccount> = emptyList(),
) {
    val totalCardBalanceYuan: Double get() = (dbBalanceFen + unsettleAmountFen) / 100.0
    val dbBalanceYuan: Double get() = dbBalanceFen / 100.0
    val unsettleAmountYuan: Double get() = unsettleAmountFen / 100.0
    val elecSubAccount: CampusCardSubAccount?
        get() = subAccounts.firstOrNull { it.name.contains("电子账户") }
            ?: subAccounts.firstOrNull { it.balanceFen > 0L }
            ?: subAccounts.firstOrNull()
    val elecBalanceYuan: Double
        get() {
            val subFen = elecSubAccount?.balanceFen
            val effectiveFen = when {
                subFen != null && subFen > 0L -> subFen
                elecAccAmtFen > 0L -> elecAccAmtFen
                else -> subFen ?: elecAccAmtFen
            }
            return effectiveFen / 100.0
        }
    /** 日常实际展示余额：以电子账户余额为准。 */
    val primaryDisplayBalanceYuan: Double get() = elecBalanceYuan
    val isLost: Boolean get() = lostFlag == 1
    val isFrozen: Boolean get() = freezeFlag == 1
    val maskedBankAcc: String?
        get() = bankAcc.trim().takeIf { it.length >= 4 }?.let { "尾号 ${it.takeLast(4)}" }
}

/**
 * 充值目标账户选项（校园卡主账户或电子账户）。
 */
data class RechargeTargetOption(
    val id: String,
    val title: String,
    val balanceYuan: Double,
    val isLost: Boolean,
)

/**
 * 账单交易类型筛选项。
 */
@Serializable
data class CampusCardTurnoverType(
    val id: String,
    val name: String,
)

/**
 * 单笔交易流水。
 */
@Serializable
data class CampusCardBillItem(
    val orderId: String,
    val resume: String,
    val tranAmtFen: Long,
    val isIncome: Boolean,
    val payName: String,
    val jnDateTime: String,
    val effectDate: String,
    val remark: String,
    val fromAccount: String,
    val toAccount: String,
    val posCode: String,
    val cardBalanceFen: Long?,
) {
    val tranAmtYuan: Double get() = tranAmtFen / 100.0
    val cardBalanceYuan: Double? get() = cardBalanceFen?.let { it / 100.0 }
}

data class CampusCardBillPage(
    val total: Int,
    val records: List<CampusCardBillItem>,
)

@Serializable
data class CampusCardTurnoverCount(
    val expensesFen: Long,
    val incomeFen: Long,
) {
    val expensesYuan: Double get() = expensesFen / 100.0
    val incomeYuan: Double get() = incomeFen / 100.0
}

@Serializable
data class CampusCardTrendPoint(
    val dateKey: String,
    val label: String,
    val expenseYuan: Double,
    val incomeYuan: Double,
)

@Serializable
data class CampusCardCategoryStat(
    val typeId: String,
    val name: String,
    val amountYuan: Double,
)

/**
 * 安全数字键盘数据（来自 `/berserker-secure/keyboard?type=Number&order=1`）。
 */
data class SecureNumberKeyboard(
    val uuid: String,
    val mapping: String,
    val keyImagesBase64: List<String>,
) {
    fun charAt(index: Int): Char? = mapping.getOrNull(index)

    fun encodePassword(mappedInput: String): String = "1\$1\$$mappedInput\$1\$$uuid"
}

/**
 * 充值档位与金额限制配置（来自 `/charge/feeitem/singleFeeitem`）。
 */
data class RechargeFeeConfig(
    val feeItemId: String,
    val viewFlag: String = "choose",
    val quickAmounts: List<Double>,
    val minAmount: Double?,
    val maxAmount: Double?,
    val onlyInt: Boolean,
    val allowCustomInput: Boolean,
)

/**
 * 电费充值宿舍位置选项（用于一卡通页内自行切换宿舍，不修改电费页已有绑定）。
 */
data class ElecLocationOption(
    val name: String,
    val value: String,
)

/**
 * 电费充值实时房间校验结果（包含 `third_party` 下单所需 JSON 数据与当前剩余电量）。
 */
data class ElecRoomThirdData(
    val thirdPartyJson: String,
    val balanceText: String?,
    val showPairs: List<Pair<String, String>>,
)

/**
 * 收银台可用支付方式（来自 `/charge/pay/getpayinfo`）。
 */
data class CashierPayMethod(
    val payId: String,
    val code: String,
    val baseCode: String,
    val name: String,
    val noPassword: Boolean,
    val chooseAccount: Boolean,
    val feeHint: String?,
) {
    val isCardOrAccount: Boolean
        get() = baseCode.equals("CARD", ignoreCase = true) ||
            baseCode.equals("CARDTSM", ignoreCase = true) ||
            baseCode.equals("ACCOUNT", ignoreCase = true) ||
            baseCode.equals("ACCOUNTTSM", ignoreCase = true) ||
            name.contains("电子账户") ||
            name.contains("校园卡")

    val isAccountPay: Boolean
        get() = baseCode.equals("ACCOUNT", ignoreCase = true) ||
            baseCode.equals("ACCOUNTTSM", ignoreCase = true) ||
            name.contains("电子账户")

    val isBankCard: Boolean
        get() = baseCode.contains("BANK", ignoreCase = true) ||
            baseCode.contains("ABC", ignoreCase = true) ||
            name.contains("银行") ||
            name.contains("农行")

    val isWeChat: Boolean
        get() = baseCode.contains("WX", ignoreCase = true) ||
            baseCode.contains("WECHAT", ignoreCase = true) ||
            name.contains("微信")

    val isAlipay: Boolean
        get() = baseCode.contains("ALI", ignoreCase = true) ||
            name.contains("支付宝")
}

data class CashierOrderInfo(
    val orderId: String,
    val feeItemId: String,
    val title: String,
    val tranAmtYuan: Double,
    val status: Int,
    val commitDate: String,
    val targetAccount: String,
    val payMethods: List<CashierPayMethod>,
)

/**
 * 提交支付（`/blade-pay/pay`）后的结果分支。
 */
sealed interface CashierPayResult {
    /** 银行卡等无跳转直充直接成功。 */
    data class DirectSuccess(val orderId: String, val payId: String, val message: String) : CashierPayResult

    /** 微信/支付宝返回扫码链接，由原生二维码渲染 + 轮询结果。 */
    data class QrCodeRequired(
        val orderId: String,
        val payId: String,
        val payMethodName: String,
        val qrCodeUrl: String,
    ) : CashierPayResult

    /** 部分网关返回外链/表单 URL 时的兜底。 */
    data class ExternalUrl(
        val orderId: String,
        val payId: String,
        val url: String,
    ) : CashierPayResult

    /** 错误码 60035：未绑定银行卡。 */
    data class BankCardNotBound(val message: String) : CashierPayResult

    /** 需要密码校验（如部分渠道）。 */
    data class NeedPassword(val message: String) : CashierPayResult

    data class Failure(val message: String) : CashierPayResult
}

data class CashierOrderStatus(
    val orderId: String,
    val status: Int, // 1=成功, 0=待支付/处理中, 其他=失败
    val actualAmtYuan: Double,
    val successDate: String,
    val detail: String,
) {
    val isPaid: Boolean get() = status == 1
}

/**
 * 校园卡本地缓存摘要（供秒开展示与服务页预览）。
 */
@Serializable
data class CampusCardSummaryCache(
    val studentId: String,
    val account: String,
    val cardName: String,
    val totalCardBalanceYuan: Double,
    val elecBalanceYuan: Double,
    val isLost: Boolean,
    val isFrozen: Boolean,
    val maskedBankAcc: String?,
    val updatedAt: Long,
)
