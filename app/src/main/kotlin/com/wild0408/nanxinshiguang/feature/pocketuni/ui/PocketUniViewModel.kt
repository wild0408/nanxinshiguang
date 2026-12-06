package com.wild0408.nanxinshiguang.feature.pocketuni.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniActivityDetail
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniActivityItem
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniActivitySort
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditActivityRecord
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditApplyRecord
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditCategory
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditSummary
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniLoginResult
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniMyActivityType
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniQrPollResult
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniRepository
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniUserProfile
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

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
)

@KoinViewModel
class PocketUniViewModel(
    private val repository: PocketUniRepository,
    private val portalRepository: PortalCredentialRepository,
) : ViewModel() {

    val authState: StateFlow<PocketUniAuthState> = repository.authState
    val profile: StateFlow<PocketUniUserProfile?> = repository.profile
    val creditSummary: StateFlow<PocketUniCreditSummary?> = repository.creditSummary

    private val _uiState = MutableStateFlow(PocketUniUiState())
    val uiState: StateFlow<PocketUniUiState> = _uiState.asStateFlow()

    private var qrPollJob: Job? = null
    private var smsTimerJob: Job? = null
    private var loadedActivitiesOnce = false
    private var loadedMyActivitiesOnce = false
    private var loadedCreditDetailsOnce = false

    init {
        viewModelScope.launch {
            repository.ensureLoaded()
            // 若尚未填写学号，尝试使用已绑定统一门户的学号预填（不影响独立密码与鉴权）
            val portalStudentId = (portalRepository.state.value as? PortalBindingState.Bound)
                ?.bundle?.studentId.orEmpty()
            if (portalStudentId.isNotBlank() && _uiState.value.usernameInput.isBlank()) {
                _uiState.update { it.copy(usernameInput = portalStudentId) }
            }
            if (repository.authState.value is PocketUniAuthState.LoggedIn) {
                onAuthenticatedInit()
            }
        }
    }

    private fun onAuthenticatedInit() {
        refreshOverview()
        loadCreditDetails(reset = true)
    }

    fun selectLoginMode(mode: PocketUniLoginMode) {
        if (_uiState.value.loginMode == mode) return
        _uiState.update { it.copy(loginMode = mode, loginError = null) }
        if (mode == PocketUniLoginMode.QRCODE) {
            startQrLogin()
        } else {
            stopQrPolling()
        }
    }

    fun updateUsername(value: String) {
        _uiState.update { it.copy(usernameInput = value, loginError = null) }
    }

    fun updatePassword(value: String) {
        _uiState.update { it.copy(passwordInput = value, loginError = null) }
    }

    fun updateRememberPassword(value: Boolean) {
        _uiState.update { it.copy(rememberPassword = value) }
    }

    fun updateSmsCode(value: String) {
        _uiState.update { it.copy(smsCodeInput = value, loginError = null) }
    }

    fun cancelSmsChallenge() {
        smsTimerJob?.cancel()
        _uiState.update {
            it.copy(
                smsChallenge = null,
                smsCodeInput = "",
                smsCooldownSec = 0,
                loginError = null,
            )
        }
    }

    fun submitPasswordLogin() {
        val state = _uiState.value
        val user = state.usernameInput.trim()
        val pass = state.passwordInput
        if (user.isBlank() || pass.isBlank()) {
            _uiState.update { it.copy(loginError = "请输入 PU 账号（学号）和密码") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(loginLoading = true, loginError = null) }
            val result = runCatching {
                repository.loginWithPassword(
                    username = user,
                    password = pass,
                    rememberPassword = state.rememberPassword,
                )
            }.getOrElse { err ->
                PocketUniLoginResult.Failure(err.message ?: "网络连接失败，请稍后重试")
            }
            when (result) {
                is PocketUniLoginResult.Success -> {
                    _uiState.update {
                        it.copy(
                            loginLoading = false,
                            loginError = null,
                            passwordInput = "",
                            smsChallenge = null,
                        )
                    }
                    resetLoadedFlags()
                    onAuthenticatedInit()
                }

                is PocketUniLoginResult.NeedSmsVerification -> {
                    _uiState.update {
                        it.copy(
                            loginLoading = false,
                            loginError = null,
                            smsCodeInput = "",
                            smsChallenge = PocketUniSmsChallenge(
                                username = result.username,
                                sid = result.sid,
                                confirmPhone = result.confirmPhone,
                                maskedPhone = result.maskedPhone,
                            ),
                        )
                    }
                    sendSmsVerificationCode()
                }

                is PocketUniLoginResult.Failure -> {
                    _uiState.update {
                        it.copy(loginLoading = false, loginError = result.message)
                    }
                }
            }
        }
    }

    fun sendSmsVerificationCode() {
        val challenge = _uiState.value.smsChallenge ?: return
        if (_uiState.value.smsSending || _uiState.value.smsCooldownSec > 0) return
        viewModelScope.launch {
            _uiState.update { it.copy(smsSending = true, loginError = null) }
            runCatching {
                repository.sendSmsCode(challenge.confirmPhone)
            }.onSuccess {
                _uiState.update { it.copy(smsSending = false, smsCooldownSec = 60) }
                startSmsCooldown()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        smsSending = false,
                        loginError = err.message ?: "短信验证码发送失败",
                    )
                }
            }
        }
    }

    private fun startSmsCooldown() {
        smsTimerJob?.cancel()
        smsTimerJob = viewModelScope.launch {
            while (isActive && _uiState.value.smsCooldownSec > 0) {
                delay(1000L)
                _uiState.update { it.copy(smsCooldownSec = (it.smsCooldownSec - 1).coerceAtLeast(0)) }
            }
        }
    }

    fun submitSmsVerification() {
        val state = _uiState.value
        val challenge = state.smsChallenge ?: return
        val code = state.smsCodeInput.trim()
        if (code.isBlank()) {
            _uiState.update { it.copy(loginError = "请输入短信验证码") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(loginLoading = true, loginError = null) }
            val result = runCatching {
                repository.verifySmsLogin(
                    username = challenge.username,
                    password = state.passwordInput,
                    phone = challenge.confirmPhone,
                    code = code,
                    rememberPassword = state.rememberPassword,
                    sid = challenge.sid,
                )
            }.getOrElse { err ->
                PocketUniLoginResult.Failure(err.message ?: "验证失败，请稍后重试")
            }
            when (result) {
                is PocketUniLoginResult.Success -> {
                    smsTimerJob?.cancel()
                    _uiState.update {
                        it.copy(
                            loginLoading = false,
                            loginError = null,
                            passwordInput = "",
                            smsChallenge = null,
                            smsCodeInput = "",
                            smsCooldownSec = 0,
                        )
                    }
                    resetLoadedFlags()
                    onAuthenticatedInit()
                }

                is PocketUniLoginResult.NeedSmsVerification -> {
                    _uiState.update { it.copy(loginLoading = false, loginError = "请重新输入短信验证码") }
                }

                is PocketUniLoginResult.Failure -> {
                    _uiState.update { it.copy(loginLoading = false, loginError = result.message) }
                }
            }
        }
    }

    fun startQrLogin() {
        stopQrPolling()
        qrPollJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    qrLoading = true,
                    qrExpired = false,
                    qrImageBytes = null,
                    qrStatusText = "正在获取登录二维码…",
                    loginError = null,
                )
            }
            val qr = runCatching { repository.fetchQrCode() }.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        qrLoading = false,
                        qrExpired = true,
                        qrStatusText = err.message ?: "二维码加载失败，点击重试",
                    )
                }
                return@launch
            }
            _uiState.update {
                it.copy(
                    qrLoading = false,
                    qrImageBytes = qr.imageBytes,
                    qrExpired = false,
                    qrCountdownSec = 60,
                    qrStatusText = "请使用 PU 口袋校园 App 扫一扫确认登录",
                )
            }

            val deadlineMs = System.currentTimeMillis() + 60_000L
            while (isActive) {
                val remain = ((deadlineMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
                _uiState.update { it.copy(qrCountdownSec = remain) }
                if (remain <= 0) {
                    _uiState.update {
                        it.copy(
                            qrExpired = true,
                            qrStatusText = "二维码已过期，请点击刷新",
                        )
                    }
                    break
                }
                delay(1500L)
                if (!isActive) break
                val poll = runCatching { repository.pollQrLogin(qr.qrcodeId) }
                    .getOrElse { PocketUniQrPollResult.Waiting }
                when (poll) {
                    PocketUniQrPollResult.Waiting -> Unit
                    is PocketUniQrPollResult.Confirmed -> {
                        _uiState.update {
                            it.copy(
                                qrImageBytes = null,
                                qrCountdownSec = 0,
                                qrStatusText = "登录成功",
                                loginError = null,
                            )
                        }
                        resetLoadedFlags()
                        onAuthenticatedInit()
                        break
                    }

                    is PocketUniQrPollResult.Expired -> {
                        _uiState.update {
                            it.copy(
                                qrExpired = true,
                                qrStatusText = poll.message.ifBlank { "二维码已过期，请点击刷新" },
                            )
                        }
                        break
                    }

                    is PocketUniQrPollResult.Error -> {
                        _uiState.update {
                            it.copy(
                                qrExpired = true,
                                qrStatusText = poll.message,
                            )
                        }
                        break
                    }
                }
            }
        }
    }

    fun stopQrPolling() {
        qrPollJob?.cancel()
        qrPollJob = null
    }

    fun selectTab(tab: PocketUniTab) {
        _uiState.update { it.copy(activeTab = tab) }
        when (tab) {
            PocketUniTab.CREDIT -> {
                if (!loadedCreditDetailsOnce) {
                    loadCreditDetails(reset = true)
                }
            }

            PocketUniTab.ACTIVITIES -> {
                if (!loadedActivitiesOnce) {
                    loadActivities(reset = true)
                }
            }

            PocketUniTab.MY_ACTIVITIES -> {
                if (!loadedMyActivitiesOnce) {
                    loadMyActivities(reset = true)
                }
            }
        }
    }

    fun refreshCurrentTab() {
        if (authState.value !is PocketUniAuthState.LoggedIn) return
        refreshOverview()
        when (_uiState.value.activeTab) {
            PocketUniTab.CREDIT -> loadCreditDetails(reset = true)
            PocketUniTab.ACTIVITIES -> loadActivities(reset = true)
            PocketUniTab.MY_ACTIVITIES -> loadMyActivities(reset = true)
        }
    }

    fun refreshOverview() {
        viewModelScope.launch {
            _uiState.update { it.copy(refreshingOverview = true, overviewError = null) }
            runCatching {
                repository.refreshProfileAndCredit()
            }.onSuccess {
                _uiState.update { it.copy(refreshingOverview = false, overviewError = null) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        refreshingOverview = false,
                        overviewError = err.message ?: "刷新二课学分失败",
                    )
                }
            }
        }
    }

    fun selectCreditSubTab(subTab: PocketUniCreditSubTab) {
        if (_uiState.value.creditSubTab == subTab) return
        _uiState.update { it.copy(creditSubTab = subTab) }
        loadCreditDetails(reset = true)
    }

    fun selectCreditCategory(categoryId: Long?) {
        val state = _uiState.value
        if (state.creditSubTab == PocketUniCreditSubTab.ACTIVITY) {
            if (state.selectedActivityCategoryId == categoryId) return
            _uiState.update { it.copy(selectedActivityCategoryId = categoryId) }
        } else {
            if (state.selectedApplyCategoryId == categoryId) return
            _uiState.update { it.copy(selectedApplyCategoryId = categoryId) }
        }
        loadCreditDetails(reset = true)
    }

    fun loadCreditDetails(reset: Boolean) {
        val state = _uiState.value
        if (state.creditDetailLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(creditDetailLoading = true, creditDetailError = null) }
            val subTab = _uiState.value.creditSubTab
            runCatching {
                if (subTab == PocketUniCreditSubTab.ACTIVITY) {
                    val cats = if (reset || _uiState.value.activityCategories.isEmpty()) {
                        runCatching { repository.fetchCreditActivityCategories() }
                            .getOrDefault(_uiState.value.activityCategories)
                    } else {
                        _uiState.value.activityCategories
                    }
                    val nextPage = if (reset) 1 else _uiState.value.activityCreditPage + 1
                    val ids = listOfNotNull(_uiState.value.selectedActivityCategoryId)
                    val pageResult = repository.fetchCreditActivityList(page = nextPage, categoryIds = ids)
                    _uiState.update { cur ->
                        val merged = if (reset) pageResult.items else cur.activityCreditRecords + pageResult.items
                        cur.copy(
                            activityCategories = cats,
                            activityCreditRecords = merged,
                            activityCreditPage = nextPage,
                            activityCreditHasMore = pageResult.hasMore,
                            creditDetailLoading = false,
                            creditDetailError = null,
                        )
                    }
                } else {
                    val cats = if (reset || _uiState.value.applyCategories.isEmpty()) {
                        runCatching { repository.fetchCreditApplyCategories() }
                            .getOrDefault(_uiState.value.applyCategories)
                    } else {
                        _uiState.value.applyCategories
                    }
                    val nextPage = if (reset) 1 else _uiState.value.applyCreditPage + 1
                    val ids = listOfNotNull(_uiState.value.selectedApplyCategoryId)
                    val pageResult = repository.fetchCreditApplyList(page = nextPage, categoryIds = ids)
                    _uiState.update { cur ->
                        val merged = if (reset) pageResult.items else cur.applyCreditRecords + pageResult.items
                        cur.copy(
                            applyCategories = cats,
                            applyCreditRecords = merged,
                            applyCreditPage = nextPage,
                            applyCreditHasMore = pageResult.hasMore,
                            creditDetailLoading = false,
                            creditDetailError = null,
                        )
                    }
                }
                loadedCreditDetailsOnce = true
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        creditDetailLoading = false,
                        creditDetailError = err.message ?: "学分明细加载失败",
                    )
                }
            }
        }
    }

    fun updateActivityQuery(query: String) {
        _uiState.update { it.copy(activityQuery = query) }
    }

    fun selectActivitySort(sort: PocketUniActivitySort) {
        if (_uiState.value.activitySort == sort) return
        _uiState.update { it.copy(activitySort = sort) }
        loadActivities(reset = true)
    }

    fun loadActivities(reset: Boolean) {
        val state = _uiState.value
        if (state.activitiesLoading) return
        viewModelScope.launch {
            val nextPage = if (reset) 1 else state.activitiesPage + 1
            _uiState.update { it.copy(activitiesLoading = true, activitiesError = null) }
            runCatching {
                repository.fetchActivityList(
                    page = nextPage,
                    sort = _uiState.value.activitySort,
                    title = _uiState.value.activityQuery,
                )
            }.onSuccess { result ->
                loadedActivitiesOnce = true
                _uiState.update { cur ->
                    val merged = if (reset) result.items else cur.activities + result.items
                    cur.copy(
                        activities = merged,
                        activitiesPage = nextPage,
                        activitiesTotal = result.totalCount,
                        activitiesHasMore = result.hasMore,
                        activitiesLoading = false,
                        activitiesError = null,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        activitiesLoading = false,
                        activitiesError = err.message ?: "校园活动加载失败",
                    )
                }
            }
        }
    }

    fun selectMyActivityType(type: PocketUniMyActivityType) {
        if (_uiState.value.myActivityType == type) return
        _uiState.update { it.copy(myActivityType = type) }
        loadMyActivities(reset = true)
    }

    fun loadMyActivities(reset: Boolean) {
        val state = _uiState.value
        if (state.myActivitiesLoading) return
        viewModelScope.launch {
            val nextPage = if (reset) 1 else state.myActivitiesPage + 1
            _uiState.update { it.copy(myActivitiesLoading = true, myActivitiesError = null) }
            runCatching {
                repository.fetchMyActivities(
                    type = _uiState.value.myActivityType,
                    page = nextPage,
                )
            }.onSuccess { result ->
                loadedMyActivitiesOnce = true
                _uiState.update { cur ->
                    val merged = if (reset) result.items else cur.myActivities + result.items
                    cur.copy(
                        myActivities = merged,
                        myActivitiesPage = nextPage,
                        myActivitiesTotal = result.totalCount,
                        myActivitiesHasMore = result.hasMore,
                        myActivitiesLoading = false,
                        myActivitiesError = null,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        myActivitiesLoading = false,
                        myActivitiesError = err.message ?: "我的活动加载失败",
                    )
                }
            }
        }
    }

    fun openActivityDetail(activityId: Long, fallbackTitle: String) {
        _uiState.update {
            it.copy(
                detailSheet = PocketUniDetailSheetState(
                    activityId = activityId,
                    fallbackTitle = fallbackTitle,
                    loading = true,
                ),
            )
        }
        reloadActivityDetail(activityId)
    }

    private fun reloadActivityDetail(activityId: Long, keepMessage: Pair<String, Boolean>? = null) {
        viewModelScope.launch {
            runCatching {
                repository.fetchActivityDetail(activityId)
            }.onSuccess { detail ->
                _uiState.update { cur ->
                    val sheet = cur.detailSheet ?: return@update cur
                    if (sheet.activityId != activityId) return@update cur
                    cur.copy(
                        detailSheet = sheet.copy(
                            loading = false,
                            detail = detail,
                            error = null,
                            actionLoading = false,
                            actionMessage = keepMessage?.first ?: sheet.actionMessage,
                            actionIsError = keepMessage?.second ?: sheet.actionIsError,
                        ),
                    )
                }
            }.onFailure { err ->
                _uiState.update { cur ->
                    val sheet = cur.detailSheet ?: return@update cur
                    if (sheet.activityId != activityId) return@update cur
                    cur.copy(
                        detailSheet = sheet.copy(
                            loading = false,
                            error = err.message ?: "活动详情加载失败",
                            actionLoading = false,
                        ),
                    )
                }
            }
        }
    }

    fun dismissActivityDetail() {
        _uiState.update { it.copy(detailSheet = null) }
    }

    fun joinCurrentActivity() {
        val sheet = _uiState.value.detailSheet ?: return
        if (sheet.actionLoading || sheet.successFeedback != null) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(detailSheet = sheet.copy(actionLoading = true, actionMessage = null, actionIsError = false))
            }
            runCatching {
                repository.joinActivity(sheet.activityId)
            }.onSuccess { msg ->
                val activityTitle = sheet.detail?.name?.ifBlank { sheet.fallbackTitle } ?: sheet.fallbackTitle
                val subtitle = listOfNotNull(
                    activityTitle.takeIf { it.isNotBlank() },
                    msg.takeIf { it.isNotBlank() && it != "报名成功" },
                ).joinToString(" · ")
                _uiState.update { cur ->
                    val curSheet = cur.detailSheet ?: return@update cur
                    cur.copy(
                        detailSheet = curSheet.copy(
                            actionLoading = false,
                            actionMessage = null,
                            actionIsError = false,
                            successFeedback = PocketUniActionSuccess(
                                title = "报名成功",
                                subtitle = subtitle,
                            ),
                        ),
                    )
                }
                if (loadedMyActivitiesOnce) loadMyActivities(reset = true)
                if (loadedActivitiesOnce) loadActivities(reset = true)
            }.onFailure { err ->
                _uiState.update { cur ->
                    val curSheet = cur.detailSheet ?: return@update cur
                    cur.copy(
                        detailSheet = curSheet.copy(
                            actionLoading = false,
                            actionMessage = err.message ?: "报名失败",
                            actionIsError = true,
                        ),
                    )
                }
            }
        }
    }

    fun cancelDirectCurrentActivity() {
        val sheet = _uiState.value.detailSheet ?: return
        if (sheet.actionLoading || sheet.successFeedback != null) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(detailSheet = sheet.copy(actionLoading = true, actionMessage = null, actionIsError = false))
            }
            runCatching {
                repository.cancelJoinActivity(sheet.activityId)
            }.onSuccess { msg ->
                val activityTitle = sheet.detail?.name?.ifBlank { sheet.fallbackTitle } ?: sheet.fallbackTitle
                val subtitle = listOfNotNull(
                    activityTitle.takeIf { it.isNotBlank() },
                    msg.takeIf { it.isNotBlank() && it != "取消报名成功" },
                ).joinToString(" · ")
                _uiState.update { cur ->
                    val curSheet = cur.detailSheet ?: return@update cur
                    cur.copy(
                        detailSheet = curSheet.copy(
                            actionLoading = false,
                            actionMessage = null,
                            actionIsError = false,
                            successFeedback = PocketUniActionSuccess(
                                title = "取消成功",
                                subtitle = subtitle,
                            ),
                        ),
                    )
                }
                if (loadedMyActivitiesOnce) loadMyActivities(reset = true)
                if (loadedActivitiesOnce) loadActivities(reset = true)
            }.onFailure { err ->
                _uiState.update { cur ->
                    val curSheet = cur.detailSheet ?: return@update cur
                    cur.copy(
                        detailSheet = curSheet.copy(
                            actionLoading = false,
                            actionMessage = err.message ?: "取消报名失败",
                            actionIsError = true,
                        ),
                    )
                }
            }
        }
    }

    fun cancelApplyCurrentActivity(reason: String) {
        val sheet = _uiState.value.detailSheet ?: return
        if (sheet.actionLoading || sheet.successFeedback != null) return
        val trimmed = reason.trim()
        if (trimmed.isBlank()) {
            _uiState.update {
                it.copy(detailSheet = sheet.copy(actionMessage = "请输入取消原因", actionIsError = true))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(detailSheet = sheet.copy(actionLoading = true, actionMessage = null, actionIsError = false))
            }
            runCatching {
                repository.cancelApplyActivity(sheet.activityId, trimmed)
            }.onSuccess { msg ->
                val activityTitle = sheet.detail?.name?.ifBlank { sheet.fallbackTitle } ?: sheet.fallbackTitle
                val subtitle = listOfNotNull(
                    activityTitle.takeIf { it.isNotBlank() },
                    msg.takeIf { it.isNotBlank() && it != "取消申请已提交" },
                ).joinToString(" · ")
                _uiState.update { cur ->
                    val curSheet = cur.detailSheet ?: return@update cur
                    cur.copy(
                        detailSheet = curSheet.copy(
                            actionLoading = false,
                            actionMessage = null,
                            actionIsError = false,
                            successFeedback = PocketUniActionSuccess(
                                title = "取消申请已提交",
                                subtitle = subtitle,
                            ),
                        ),
                    )
                }
                if (loadedMyActivitiesOnce) loadMyActivities(reset = true)
            }.onFailure { err ->
                _uiState.update { cur ->
                    val curSheet = cur.detailSheet ?: return@update cur
                    cur.copy(
                        detailSheet = curSheet.copy(
                            actionLoading = false,
                            actionMessage = err.message ?: "取消申请提交失败",
                            actionIsError = true,
                        ),
                    )
                }
            }
        }
    }

    fun logout() {
        stopQrPolling()
        smsTimerJob?.cancel()
        viewModelScope.launch {
            repository.logout()
            resetLoadedFlags()
            _uiState.update {
                PocketUniUiState(usernameInput = it.usernameInput)
            }
        }
    }

    private fun resetLoadedFlags() {
        loadedActivitiesOnce = false
        loadedMyActivitiesOnce = false
        loadedCreditDetailsOnce = false
    }

    override fun onCleared() {
        stopQrPolling()
        smsTimerJob?.cancel()
        super.onCleared()
    }
}
