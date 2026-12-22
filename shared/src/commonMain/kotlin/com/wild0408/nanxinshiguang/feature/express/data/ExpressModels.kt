package com.wild0408.nanxinshiguang.feature.express.data

import kotlinx.serialization.Serializable

@Serializable
enum class ExpressParcelSource {
    SMS,
    CLIPBOARD_PASTE,
    MANUAL,
    NOTIFICATION,
}

@Serializable
data class ExpressParcel(
    val id: String,
    val pickupCode: String,
    val station: String,
    val carrier: String,
    val platform: String = "",
    val trackingTail: String = "",
    val rawSms: String = "",
    val smsId: Long? = null,
    val smsSender: String = "",
    val receivedAtMillis: Long,
    val isPickedUp: Boolean = false,
    val pickedUpAtMillis: Long? = null,
    val source: ExpressParcelSource = ExpressParcelSource.SMS,
) {
    /** 用于跨同步周期去重与忽略记录的稳定键。 */
    val dedupKey: String
        get() = buildExpressDedupKey(smsId = smsId, pickupCode = pickupCode)

    /** 用于内容级去重（避免手动粘贴后再同步短信产生重复卡片）。 */
    val contentFingerprint: String
        get() = buildExpressContentFingerprint(pickupCode = pickupCode, station = station)
}

fun buildExpressDedupKey(smsId: Long?, pickupCode: String): String {
    val normalizedCode = pickupCode.trim().uppercase()
    return if (smsId != null) {
        "sms:$smsId:$normalizedCode"
    } else {
        "manual:$normalizedCode"
    }
}

fun buildExpressContentFingerprint(pickupCode: String, station: String): String {
    val normalizedCode = pickupCode.trim().uppercase()
    val normalizedStation = station.trim()
        .replace(Regex("""\s+"""), "")
        .lowercase()
    return "$normalizedCode|$normalizedStation"
}

data class RawSmsMessage(
    val id: Long,
    val sender: String,
    val body: String,
    val receivedAtMillis: Long,
)

data class ParsedExpressSms(
    val pickupCode: String,
    val station: String,
    val carrier: String,
    val platform: String = "",
    val trackingTail: String = "",
    val rawSms: String,
)

data class ExpressSyncSummary(
    val scannedSmsCount: Int,
    val matchedParcelCount: Int,
    val newlyAddedCount: Int,
    val syncedAtMillis: Long,
)

data class ExpressState(
    val parcels: List<ExpressParcel> = emptyList(),
    val lastSyncMillis: Long = 0L,
    val scanDays: Int = DEFAULT_EXPRESS_SCAN_DAYS,
    val isLoaded: Boolean = false,
) {
    val pendingParcels: List<ExpressParcel>
        get() = parcels.filter { !it.isPickedUp }

    val pickedUpParcels: List<ExpressParcel>
        get() = parcels.filter { it.isPickedUp }

    val pendingCount: Int
        get() = parcels.count { !it.isPickedUp }
}

const val DEFAULT_EXPRESS_SCAN_DAYS = 30
