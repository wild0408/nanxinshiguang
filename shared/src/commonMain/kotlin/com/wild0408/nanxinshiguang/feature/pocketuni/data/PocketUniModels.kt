package com.wild0408.nanxinshiguang.feature.pocketuni.data

import kotlinx.serialization.Serializable

object PocketUniConstants {
    const val BASE_URL = "https://apis.pocketuni.net"
    const val ORIGIN = "https://class.pocketuni.net"
    const val REFERER = "https://class.pocketuni.net/"
    const val NUIST_SID = 223825283317760L
    const val NUIST_SCHOOL_NAME = "南京信息工程大学"
}

@Serializable
data class PocketUniCredentials(
    val username: String,
    val password: String = "",
    val sid: Long = PocketUniConstants.NUIST_SID,
    val token: String,
    val deadline: String = "",
    val loginMethod: String = "password",
)

@Serializable
data class PocketUniUserProfile(
    val id: Long = 0L,
    val sid: Long = PocketUniConstants.NUIST_SID,
    val username: String = "",
    val realname: String = "",
    val nickname: String = "",
    val roleAliasName: String = "",
    val degreeName: String = "",
    val creditName: String = "学分",
    val schoolName: String = PocketUniConstants.NUIST_SCHOOL_NAME,
) {
    val displayName: String
        get() = realname.ifBlank { nickname.ifBlank { username } }
}

@Serializable
data class PocketUniCreditSummary(
    val totalCredit: Double = 0.0,
    val activityCredit: Double = 0.0,
    val applyCredit: Double = 0.0,
    val rank: Int = 0,
    val overPercent: Double = 0.0,
    val level: String = "",
    val updatedAtEpochMs: Long = 0L,
)

data class PocketUniCreditCategory(
    val id: Long?,
    val name: String,
    val credit: Double,
    val isOther: Boolean = false,
)

data class PocketUniCreditActivityRecord(
    val id: Long,
    val name: String,
    val credit: Double,
    val puAmount: Double,
    val startTime: String,
    val endTime: String,
    val isSignIn: String,
    val isSignOut: String,
    val statusName: String,
)

data class PocketUniCreditApplyRecord(
    val id: Long,
    val name: String,
    val formName: String,
    val credit: Double,
    val createdAt: String,
    val auditTime: String,
    val status: Int,
    val statusText: String,
)

data class PocketUniActivityItem(
    val id: Long,
    val name: String,
    val logoUrl: String,
    val credit: Double,
    val puAmount: Double,
    val allowUserCount: Int,
    val startTime: String,
    val endTime: String,
    val statusName: String,
    val startTimeValue: String,
    val puType: Int = 0,
)

data class PocketUniActivityDetail(
    val id: Long,
    val name: String,
    val logoUrl: String,
    val statusName: String,
    val credit: Double,
    val puAmount: Double,
    val startTime: String,
    val endTime: String,
    val joinStartTime: String,
    val joinEndTime: String,
    val allowUserCount: Int,
    val joinUserCount: Int,
    val signInUserCount: Int,
    val signOutUserCount: Int,
    val needSignOut: Boolean,
    val address: String,
    val categoryName: String,
    val sponsor: String,
    val description: String,
    val buttonName: String,
    val buttonEvent: String,
    val isCreator: Boolean,
) {
    val canJoin: Boolean get() = buttonEvent == "join"
    val canDirectCancel: Boolean get() = buttonEvent == "cancel" && !isCreator
    val canApplyCancel: Boolean get() = buttonEvent == "cancel_apply" && !isCreator
}

data class PocketUniPageResult<T>(
    val items: List<T>,
    val totalCount: Int,
    val page: Int,
    val limit: Int,
) {
    val hasMore: Boolean
        get() = items.isNotEmpty() && (page * limit < totalCount)
}

enum class PocketUniActivitySort(val code: Int, val label: String) {
    DEFAULT(0, "综合"),
    UPCOMING(1, "即将开始"),
    HOTTEST(2, "最热"),
}

enum class PocketUniMyActivityType(val code: Int, val label: String) {
    APPROVED(2, "已通过"),
    PENDING(1, "审核中"),
    REJECTED(3, "未通过"),
}

data class PocketUniQrCode(
    val qrcodeId: String,
    val imageBytes: ByteArray,
)

sealed interface PocketUniLoginResult {
    data class Success(
        val token: String,
        val sid: Long,
        val deadline: String,
        val user: PocketUniUserProfile? = null,
    ) : PocketUniLoginResult

    data class NeedSmsVerification(
        val username: String,
        val sid: Long,
        val confirmPhone: String,
        val maskedPhone: String,
    ) : PocketUniLoginResult

    data class Failure(val message: String) : PocketUniLoginResult
}

sealed interface PocketUniQrPollResult {
    data object Waiting : PocketUniQrPollResult
    data class Confirmed(
        val token: String,
        val sid: Long,
        val deadline: String,
    ) : PocketUniQrPollResult
    data class Expired(val message: String) : PocketUniQrPollResult
    data class Error(val message: String) : PocketUniQrPollResult
}

sealed interface PocketUniAuthState {
    data object Loading : PocketUniAuthState
    data object LoggedOut : PocketUniAuthState
    data class LoggedIn(
        val username: String,
        val sid: Long,
        val hasPassword: Boolean,
    ) : PocketUniAuthState
    data class Invalid(val message: String) : PocketUniAuthState
}

open class PocketUniApiException(
    val code: Int,
    override val message: String,
) : Exception(message)

class PocketUniUnauthorizedException(
    message: String = "PU 登录状态已过期，请重新登录",
) : PocketUniApiException(401, message)
