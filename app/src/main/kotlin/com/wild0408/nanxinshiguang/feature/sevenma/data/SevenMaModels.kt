package com.wild0408.nanxinshiguang.feature.sevenma.data

import kotlinx.serialization.Serializable

/**
 * 7MA（七马校园出行）登录态。
 * 与学校统一认证及 PocketUni 会话完全隔离。
 */
sealed interface SevenMaAuthState {
    data object LoggedOut : SevenMaAuthState

    data class LoggedIn(
        val userId: Long,
        val phoneMasked: String,
        val nickname: String,
        val schoolName: String,
    ) : SevenMaAuthState

    data class SessionKicked(
        val message: String,
    ) : SevenMaAuthState
}

/**
 * 7MA 接口统一返回封装。
 */
sealed interface SevenMaResult<out T> {
    data class Success<T>(val data: T) : SevenMaResult<T>
    data class SessionKicked(val message: String) : SevenMaResult<Nothing>
    data class Error(
        val message: String,
        val code: Int? = null,
        val verificationLoginKey: String? = null,
    ) : SevenMaResult<Nothing>
}

@Serializable
data class SevenMaUserProfile(
    val userId: Long = 0L,
    val phone: String = "",
    val nickname: String = "",
    val schoolId: Int = 0,
    val schoolName: String = "",
    val balance: String = "0.00",
    val points: Int = 0,
    val creditScore: Int = 0,
    val cert1Status: Int = 0,
    val cert2Status: Int = 0,
)

@Serializable
data class SevenMaCaptchaChallenge(
    val skipCaptcha: Boolean = false,
    val type: String = "",
    val token: String = "",
    val tips: String = "",
    val backgroundImageBase64: String = "",
    val sliderImageBase64: String = "",
    val sliderY: Int = 0,
)

@Serializable
data class SevenMaCaptchaPoint(
    val x: Int,
    val y: Int,
    val t: Long,
)

@Serializable
data class SevenMaCyclingOrder(
    val orderId: Long = 0L,
    val orderSn: String = "",
    val carNumber: String = "",
    val carmodelId: Int = 0,
    val lockId: Int = 0,
    val carLockStatus: Int = 0,
    val carStartTime: String = "",
    val carEndTime: String = "",
    val createdAt: String = "",
    val orderAmount: String = "0.00",
    val orderState: Int = 0,
    val estimatedCost: String = "0.00",
    val electricity: String = "",
    val mileage: String = "",
    val helmetStatus: Int = 0,
    val isOverArea: Int = 0,
    val temporaryLock: Int = 0,
    val allowTemporaryLock: Int = 0,
    val backCarMode: Int = 0,
    val actionMode: Int = 0,
    val showOpenCloseHelmetBtn: Boolean = false,
    val firstPrice: String = "",
    val firstTime: Int = 0,
    val continuedPrice: String = "",
    val continuedTime: Int = 0,
    val remark: String = "",
    val temporaryContent: String = "",
)

@Serializable
data class SevenMaCarAuthority(
    val code: Int = 0,
    val message: String = "",
    val unauthorizedCode: Int = 0,
    val noticeCode: Int = 0,
    val order: SevenMaCyclingOrder? = null,
    val refreshIntervalMs: Long = 10_000L,
) {
    /** unauthorizedCode == 6 表示当前有进行中的骑行订单。 */
    val isRiding: Boolean get() = unauthorizedCode == 6

    /** unauthorizedCode == 7 或 noticeCode == 7 表示存在待支付行程。 */
    val hasUnpaidOrder: Boolean get() = unauthorizedCode == 7 || noticeCode == 7
}

@Serializable
data class SevenMaCarDetail(
    val number: String = "",
    val qrcode: String = "",
    val schoolId: Int = 0,
    val carmodelId: Int = 0,
    val carmodelName: String = "",
    val lockId: Int = 0,
    val lockName: String = "",
    val lockTitle: String = "",
    val lockStatus: Int = 0,
    val electricity: String = "",
    val mileage: String = "",
    val firstTime: Int = 0,
    val firstPrice: Double = 0.0,
    val continuedTime: Int = 0,
    val continuedPrice: Double = 0.0,
    val allowTemporaryLock: Boolean = false,
    val bluetoothUnlockSwitch: Int = 0,
    val networkUnlockSwitch: Int = 0,
    val backCarMode: Int = 0,
    val actionMode: Int = 0,
    val showOpenCloseHelmetBtn: Boolean = false,
    val lowPowerThreshold: Int = 0,
    val remark: String = "",
) {
    val electricityPercent: Double?
        get() = electricity.replace("%", "").trim().toDoubleOrNull()

    val isLowPowerBlocked: Boolean
        get() {
            val percent = electricityPercent ?: return false
            return carmodelId == 2 && lowPowerThreshold > 0 && percent <= lowPowerThreshold
        }

    val isLockOpenOrInUse: Boolean
        get() = lockStatus != 1
}

@Serializable
data class SevenMaRidingCard(
    val id: Long = 0L,
    val cardCode: String = "",
    val title: String = "",
    val carmodelId: Int = 0,
    val remainTimes: String = "",
    val expireTime: String = "",
    val statusText: String = "",
)

@Serializable
data class SevenMaOrderRecord(
    val orderId: Long = 0L,
    val orderSn: String = "",
    val orderType: Int = 0,
    val carNumber: String = "",
    val carType: Int = 0,
    val orderAmount: String = "0.00",
    val orderState: Int = 0,
    val paymentName: String = "",
    val createdAt: String = "",
    val carStartTime: String = "",
    val carEndTime: String = "",
)

data class SevenMaOrderPage(
    val orders: List<SevenMaOrderRecord> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
)

@Serializable
data class SevenMaSurroundingCar(
    val id: Long = 0L,
    val number: String = "",
    val longitude: Double = 0.0,
    val latitude: Double = 0.0,
    val carmodelId: Int = 0,
    val electricity: String = "",
    val mileage: String = "",
) {
    /** 解析电量百分比整数（0..100），无法解析或空值时返回 null。 */
    fun batteryPercentOrNull(): Int? {
        val raw = electricity.trim().removeSuffix("%").trim()
        if (raw.isEmpty()) return null
        val parsed = raw.toDoubleOrNull() ?: return null
        return parsed.toInt().coerceIn(0, 100)
    }

    /** 是否属于低电量助力车（已知电量且低于阈值；单车或无电量字段的车辆不误伤）。 */
    fun isLowBatteryEbike(thresholdPercent: Int = DEFAULT_LOW_BATTERY_FILTER_PERCENT): Boolean {
        if (carmodelId < 2) return false
        val pct = batteryPercentOrNull() ?: return false
        return pct < thresholdPercent
    }

    companion object {
        const val DEFAULT_LOW_BATTERY_FILTER_PERCENT = 30
    }
}

@Serializable
data class SevenMaPaymentMethod(
    val id: Int = 0,
    val name: String = "",
    val shortName: String = "",
)

@Serializable
data class SevenMaPayResult(
    val paymentId: Int = 0,
    val alipayOrderInfo: String? = null,
    val paidDirectly: Boolean = false,
    val message: String = "",
)

@Serializable
data class SevenMaRechargePrice(
    val id: Long = 0L,
    val title: String = "",
    val price: String = "0.00",
    val giftAmount: String = "0.00",
)

@Serializable
data class SevenMaLoginPayload(
    val token: String = "",
    val userId: Long = 0L,
    val phone: String = "",
    val nickname: String = "",
    val schoolName: String = "",
)

@Serializable
data class SevenMaSharedKey(
    val sessionId: String = "",
    val socketKey: String = "",
    val socketUrl: String = "",
)

data class SevenMaLocationPoint(
    val longitude: Double,
    val latitude: Double,
)

data class SevenMaOverviewState(
    val isLoading: Boolean = false,
    val profile: SevenMaUserProfile? = null,
    val authority: SevenMaCarAuthority? = null,
    val cards: List<SevenMaRidingCard> = emptyList(),
    val orders: List<SevenMaOrderRecord> = emptyList(),
    val selectedOrderType: Int = 1,
    val errorMessage: String? = null,
    val lastUpdatedMs: Long = 0L,
    val authorityStale: Boolean = true,
    val verificationRequired: Boolean = false,
    val verificationLoginKey: String? = null,
    val isLoadingOrders: Boolean = false,
    val ordersPage: Int = 0,
    val ordersHasMore: Boolean = false,
    val ordersErrorMessage: String? = null,
    internal val ordersRequestId: Long = 0,
) {
    val canControlRide: Boolean
        get() = !authorityStale && !verificationRequired && authority?.isRiding == true
}

internal fun SevenMaOverviewState.beginOrderTypeLoad(orderType: Int): SevenMaOverviewState = copy(
    selectedOrderType = orderType,
    orders = emptyList(),
    ordersPage = 0,
    ordersHasMore = false,
    isLoadingOrders = true,
    ordersErrorMessage = null,
)

internal fun SevenMaOverviewState.applyOrderPage(
    orderType: Int,
    page: SevenMaOrderPage,
    append: Boolean = false,
): SevenMaOverviewState {
    if (selectedOrderType != orderType) return this
    if (append && page.currentPage <= ordersPage) {
        return copy(isLoadingOrders = false, ordersHasMore = false, ordersErrorMessage = null)
    }
    return copy(
        orders = if (append) (orders + page.orders).distinctBy {
            when {
                it.orderId > 0 -> it.orderId
                it.orderSn.isNotBlank() -> it.orderSn
                else -> it
            }
        } else page.orders,
        ordersPage = page.currentPage,
        ordersHasMore = page.orders.isNotEmpty() && page.currentPage < page.totalPages,
        isLoadingOrders = false,
        ordersErrorMessage = null,
    )
}

internal fun SevenMaOverviewState.failOrderPage(orderType: Int, message: String): SevenMaOverviewState =
    if (selectedOrderType != orderType) this
    else copy(isLoadingOrders = false, ordersErrorMessage = message)

internal fun SevenMaOverviewState.shouldShowOrdersPlaceholder(): Boolean =
    isLoadingOrders && orders.isEmpty()
