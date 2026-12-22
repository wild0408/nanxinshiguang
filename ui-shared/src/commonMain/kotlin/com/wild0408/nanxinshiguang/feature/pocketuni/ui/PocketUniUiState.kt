package com.wild0408.nanxinshiguang.feature.pocketuni.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniActivityDetail
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniActivityItem
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniActivitySort
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditActivityRecord
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditApplyRecord
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditCategory
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniMyActivityType

enum class PocketUniLoginMode(val label: String) {
    PASSWORD("账号密码"),
    QRCODE("PU 扫码"),
}

enum class PocketUniTab(val label: String) {
    CREDIT("学分总览"),
    ACTIVITIES("校园活动"),
    MY_ACTIVITIES("我的活动"),
}

enum class PocketUniCreditSubTab(val label: String) {
    ACTIVITY("活动学分"),
    APPLY("成果认定"),
}

@Immutable
data class PocketUniSmsChallenge(
    val username: String,
    val sid: Long,
    val confirmPhone: String,
    val maskedPhone: String,
)

@Immutable
data class PocketUniActionSuccess(
    val title: String,
    val subtitle: String,
)

@Immutable
data class PocketUniDetailSheetState(
    val activityId: Long,
    val fallbackTitle: String,
    val loading: Boolean = true,
    val detail: PocketUniActivityDetail? = null,
    val error: String? = null,
    val actionLoading: Boolean = false,
    val actionMessage: String? = null,
    val actionIsError: Boolean = false,
    val successFeedback: PocketUniActionSuccess? = null,
)

@Immutable
data class PocketUniUiState(
    // 登录表单状态
    val loginMode: PocketUniLoginMode = PocketUniLoginMode.PASSWORD,
    val usernameInput: String = "",
    val passwordInput: String = "",
    val rememberPassword: Boolean = true,
    val loginLoading: Boolean = false,
    val loginError: String? = null,
    // 短信二次验证
    val smsChallenge: PocketUniSmsChallenge? = null,
    val smsCodeInput: String = "",
    val smsSending: Boolean = false,
    val smsCooldownSec: Int = 0,
    // 二维码登录
    val qrLoading: Boolean = false,
    val qrImageBytes: ByteArray? = null,
    val qrStatusText: String = "请使用 PU 口袋校园 App 扫一扫登录",
    val qrExpired: Boolean = false,
    val qrCountdownSec: Int = 0,
    // 登录后主界面状态
    val activeTab: PocketUniTab = PocketUniTab.CREDIT,
    val refreshingOverview: Boolean = false,
    val overviewError: String? = null,
    // 学分明细
    val creditSubTab: PocketUniCreditSubTab = PocketUniCreditSubTab.ACTIVITY,
    val activityCategories: List<PocketUniCreditCategory> = emptyList(),
    val selectedActivityCategoryId: Long? = null,
    val activityCreditRecords: List<PocketUniCreditActivityRecord> = emptyList(),
    val activityCreditPage: Int = 1,
    val activityCreditHasMore: Boolean = false,
    val applyCategories: List<PocketUniCreditCategory> = emptyList(),
    val selectedApplyCategoryId: Long? = null,
    val applyCreditRecords: List<PocketUniCreditApplyRecord> = emptyList(),
    val applyCreditPage: Int = 1,
    val applyCreditHasMore: Boolean = false,
    val creditDetailLoading: Boolean = false,
    val creditDetailError: String? = null,
    // 校园活动列表
    val activityQuery: String = "",
    val activitySort: PocketUniActivitySort = PocketUniActivitySort.DEFAULT,
    val activities: List<PocketUniActivityItem> = emptyList(),
    val activitiesPage: Int = 1,
    val activitiesTotal: Int = 0,
    val activitiesHasMore: Boolean = false,
    val activitiesLoading: Boolean = false,
    val activitiesError: String? = null,
    // 我的活动
    val myActivityType: PocketUniMyActivityType = PocketUniMyActivityType.APPROVED,
    val myActivities: List<PocketUniActivityItem> = emptyList(),
    val myActivitiesPage: Int = 1,
    val myActivitiesTotal: Int = 0,
    val myActivitiesHasMore: Boolean = false,
    val myActivitiesLoading: Boolean = false,
    val myActivitiesError: String? = null,
    // 详情弹窗
    val detailSheet: PocketUniDetailSheetState? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PocketUniUiState) return false
        return loginMode == other.loginMode &&
            usernameInput == other.usernameInput &&
            passwordInput == other.passwordInput &&
            rememberPassword == other.rememberPassword &&
            loginLoading == other.loginLoading &&
            loginError == other.loginError &&
            smsChallenge == other.smsChallenge &&
            smsCodeInput == other.smsCodeInput &&
            smsSending == other.smsSending &&
            smsCooldownSec == other.smsCooldownSec &&
            qrLoading == other.qrLoading &&
            qrImageBytes.contentEquals(other.qrImageBytes) &&
            qrStatusText == other.qrStatusText &&
            qrExpired == other.qrExpired &&
            qrCountdownSec == other.qrCountdownSec &&
            activeTab == other.activeTab &&
            refreshingOverview == other.refreshingOverview &&
            overviewError == other.overviewError &&
            creditSubTab == other.creditSubTab &&
            activityCategories == other.activityCategories &&
            selectedActivityCategoryId == other.selectedActivityCategoryId &&
            activityCreditRecords == other.activityCreditRecords &&
            activityCreditPage == other.activityCreditPage &&
            activityCreditHasMore == other.activityCreditHasMore &&
            applyCategories == other.applyCategories &&
            selectedApplyCategoryId == other.selectedApplyCategoryId &&
            applyCreditRecords == other.applyCreditRecords &&
            applyCreditPage == other.applyCreditPage &&
            applyCreditHasMore == other.applyCreditHasMore &&
            creditDetailLoading == other.creditDetailLoading &&
            creditDetailError == other.creditDetailError &&
            activityQuery == other.activityQuery &&
            activitySort == other.activitySort &&
            activities == other.activities &&
            activitiesPage == other.activitiesPage &&
            activitiesTotal == other.activitiesTotal &&
            activitiesHasMore == other.activitiesHasMore &&
            activitiesLoading == other.activitiesLoading &&
            activitiesError == other.activitiesError &&
            myActivityType == other.myActivityType &&
            myActivities == other.myActivities &&
            myActivitiesPage == other.myActivitiesPage &&
            myActivitiesTotal == other.myActivitiesTotal &&
            myActivitiesHasMore == other.myActivitiesHasMore &&
            myActivitiesLoading == other.myActivitiesLoading &&
            myActivitiesError == other.myActivitiesError &&
            detailSheet == other.detailSheet
    }

    override fun hashCode(): Int {
        var result = loginMode.hashCode()
        result = 31 * result + usernameInput.hashCode()
        result = 31 * result + (qrImageBytes?.contentHashCode() ?: 0)
        result = 31 * result + activeTab.hashCode()
        result = 31 * result + creditSubTab.hashCode()
        result = 31 * result + activityCreditRecords.hashCode()
        result = 31 * result + applyCreditRecords.hashCode()
        result = 31 * result + activities.hashCode()
        result = 31 * result + myActivities.hashCode()
        result = 31 * result + (detailSheet?.hashCode() ?: 0)
        return result
    }
}

@Immutable
data class PocketUniActions(
    val onSelectLoginMode: (PocketUniLoginMode) -> Unit = {},
    val onUpdateUsername: (String) -> Unit = {},
    val onUpdatePassword: (String) -> Unit = {},
    val onUpdateRememberPassword: (Boolean) -> Unit = {},
    val onSubmitPasswordLogin: () -> Unit = {},
    val onUpdateSmsCode: (String) -> Unit = {},
    val onSendSmsCode: () -> Unit = {},
    val onSubmitSmsVerification: () -> Unit = {},
    val onCancelSmsChallenge: () -> Unit = {},
    val onStartQrLogin: () -> Unit = {},
    val onStopQrPolling: () -> Unit = {},
    val onRefreshCurrentTab: () -> Unit = {},
    val onLogout: () -> Unit = {},
    val onSelectTab: (PocketUniTab) -> Unit = {},
    val onSelectCreditSubTab: (PocketUniCreditSubTab) -> Unit = {},
    val onSelectCreditCategory: (Long?) -> Unit = {},
    val onLoadCreditDetails: (reset: Boolean) -> Unit = {},
    val onUpdateActivityQuery: (String) -> Unit = {},
    val onSelectActivitySort: (PocketUniActivitySort) -> Unit = {},
    val onLoadActivities: (reset: Boolean) -> Unit = {},
    val onSelectMyActivityType: (PocketUniMyActivityType) -> Unit = {},
    val onLoadMyActivities: (reset: Boolean) -> Unit = {},
    val onOpenActivityDetail: (Long, String) -> Unit = { _, _ -> },
    val onDismissActivityDetail: () -> Unit = {},
    val onJoinCurrentActivity: () -> Unit = {},
    val onCancelDirectCurrentActivity: () -> Unit = {},
    val onCancelApplyCurrentActivity: (String) -> Unit = {},
)
