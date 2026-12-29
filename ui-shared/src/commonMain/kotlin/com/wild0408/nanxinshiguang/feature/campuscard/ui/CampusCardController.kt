package com.wild0408.nanxinshiguang.feature.campuscard.ui

import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardCategoryStat
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTrendPoint
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverCount
import com.wild0408.nanxinshiguang.feature.campuscard.data.SecureNumberKeyboard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

interface CampusCardControllerDataSource {
    suspend fun getTurnoverCount(
        timeFrom: String?,
        timeTo: String?,
        turnoverType: String? = null,
    ): CampusCardTurnoverCount

    suspend fun getTurnoverTrend(dateStr: String, yearly: Boolean): List<CampusCardTrendPoint>

    suspend fun getTurnoverCategoryStats(
        timeFrom: String,
        timeTo: String,
        type: Int = 2,
    ): List<CampusCardCategoryStat>

    suspend fun lostCard(account: String): String
    suspend fun unlostCard(account: String, encodedPassword: String): String
    suspend fun getSecureNumberKeyboard(): SecureNumberKeyboard
    suspend fun modifyPayLimit(
        account: String,
        accType: String,
        dayCostLimitYuan: Double,
        singleLimitYuan: Double,
        nonPwdLimitYuan: Double,
    ): String

    fun onReloadBillsRequested(reset: Boolean, forceNetwork: Boolean = false) {}
    fun onRefreshAllRequested(forceNetwork: Boolean = false) {}
    suspend fun onCashierPasswordSubmitted(encodedPassword: String) {}
}

/**
 * 校园一卡通跨平台共享状态控制器（统一 Android `CampusCardViewModel` 与 KMP `LiveCard`）：
 * - 托管 Tab 切换、账单筛选与按月翻页（纯 KMP 日历运算，零 `java.util.Calendar`）；
 * - 托管消费统计（按月/按年切换与并发拉取汇总/趋势/分类占比）；
 * - 托管挂失、6 位安全键盘（解挂/收银台密码复用）与消费限额修改。
 */
class CampusCardController(
    private val scope: CoroutineScope,
    private val dataSource: CampusCardControllerDataSource,
    initialState: CampusCardUiState = CampusCardUiState(),
) {
    private enum class KeyboardPurpose { UNLOST_CARD, CASHIER_PAY }

    val mutableState: MutableStateFlow<CampusCardUiState> = MutableStateFlow(initialState)
    val state: StateFlow<CampusCardUiState> = mutableState.asStateFlow()

    private var statsJob: Job? = null
    private var keyboardJob: Job? = null
    private var keyboardPurpose: KeyboardPurpose = KeyboardPurpose.UNLOST_CARD

    fun consumeToast() {
        mutableState.update { it.copy(toastMessage = null) }
    }

    fun switchTab(tab: CampusCardTab) {
        mutableState.update { it.copy(activeTab = tab) }
        if (tab == CampusCardTab.STATS && mutableState.value.trendPoints.isEmpty() && !mutableState.value.statsLoading) {
            loadStats()
        }
    }

    // ==================== 账单筛选与月度翻页 ====================

    fun updateSearchQuery(query: String) {
        mutableState.update { it.copy(searchQuery = query) }
    }

    fun clearSearch() {
        if (mutableState.value.searchQuery.isEmpty()) return
        mutableState.update { it.copy(searchQuery = "") }
        dataSource.onReloadBillsRequested(reset = true)
    }

    fun submitSearch() {
        dataSource.onReloadBillsRequested(reset = true)
    }

    fun selectTurnoverType(typeId: String?) {
        mutableState.update { it.copy(selectedTypeId = typeId) }
        dataSource.onReloadBillsRequested(reset = true)
    }

    fun shiftBillMonth(delta: Int) {
        val (y, m) = campusCardParseYearMonth(mutableState.value.selectedYearMonth)
        val totalMonths = y * 12 + (m - 1) + delta
        val nextY = totalMonths / 12
        val nextM = (totalMonths % 12) + 1
        val curY = campusCardCurrentYearInt()
        val curM = campusCardCurrentMonthInt()
        if (nextY > curY || (nextY == curY && nextM > curM)) return
        val nextYm = "${nextY.toString().padStart(4, '0')}-${nextM.toString().padStart(2, '0')}"
        mutableState.update { it.copy(selectedYearMonth = nextYm, filterByMonth = true) }
        dataSource.onReloadBillsRequested(reset = true)
    }

    fun toggleFilterByMonth(enabled: Boolean) {
        mutableState.update { it.copy(filterByMonth = enabled) }
        dataSource.onReloadBillsRequested(reset = true)
    }

    // ==================== 消费统计 ====================

    fun setStatsYearly(yearly: Boolean) {
        mutableState.update { it.copy(statsYearly = yearly) }
        loadStats()
    }

    fun shiftStatsPeriod(delta: Int) {
        val cur = mutableState.value
        val curY = campusCardCurrentYearInt()
        val curM = campusCardCurrentMonthInt()
        if (cur.statsYearly) {
            val nextY = (cur.statsYear + delta).coerceIn(2015, curY)
            if (nextY == cur.statsYear) return
            mutableState.update { it.copy(statsYear = nextY) }
        } else {
            val totalMonths = cur.statsYear * 12 + (cur.statsMonth - 1) + delta
            val nextY = totalMonths / 12
            val nextM = (totalMonths % 12) + 1
            if (nextY < 2015 || nextY > curY || (nextY == curY && nextM > curM)) return
            mutableState.update {
                it.copy(
                    statsYear = nextY,
                    statsMonth = nextM,
                )
            }
        }
        loadStats()
    }

    fun loadStats() {
        val cur = mutableState.value
        if (cur.notLoggedIn) return
        val dateStr = if (cur.statsYearly) {
            cur.statsYear.toString()
        } else {
            "${cur.statsYear.toString().padStart(4, '0')}-${cur.statsMonth.toString().padStart(2, '0')}"
        }
        val (timeFrom, timeTo) = if (cur.statsYearly) {
            "${cur.statsYear}-01-01" to "${cur.statsYear}-12-31"
        } else {
            campusCardMonthDateBounds(dateStr)
        }

        statsJob?.cancel()
        statsJob = scope.launch {
            mutableState.update { it.copy(statsLoading = true) }
            try {
                val (summary, trend, categories) = coroutineScope {
                    val countDeferred = async { dataSource.getTurnoverCount(timeFrom, timeTo) }
                    val trendDeferred = async { dataSource.getTurnoverTrend(dateStr, cur.statsYearly) }
                    val catDeferred = async { dataSource.getTurnoverCategoryStats(timeFrom, timeTo, type = 2) }
                    Triple(countDeferred.await(), trendDeferred.await(), catDeferred.await())
                }
                mutableState.update {
                    it.copy(
                        statsLoading = false,
                        statsSummary = summary,
                        trendPoints = trend,
                        expenseCategories = categories,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    it.copy(
                        statsLoading = false,
                        toastMessage = e.message ?: "消费统计加载失败",
                    )
                }
            }
        }
    }

    // ==================== 挂失 / 安全键盘解挂 / 限额修改 ====================

    fun lostCard() {
        val account = mutableState.value.card?.account ?: return
        scope.launch {
            mutableState.update { it.copy(actionLoading = true) }
            try {
                val msg = dataSource.lostCard(account)
                mutableState.update { it.copy(actionLoading = false, toastMessage = msg) }
                dataSource.onRefreshAllRequested(forceNetwork = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(actionLoading = false, toastMessage = e.message ?: "挂失失败") }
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

    fun openCashierKeyboard(title: String, subtitle: String) {
        keyboardPurpose = KeyboardPurpose.CASHIER_PAY
        openSecureKeyboard(title = title, subtitle = subtitle)
    }

    private fun openSecureKeyboard(title: String, subtitle: String) {
        mutableState.update {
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
            mutableState.update {
                it.copy(keyboardDialog = it.keyboardDialog.copy(loading = true, inputMapped = "", error = null))
            }
            try {
                val kb = dataSource.getSecureNumberKeyboard()
                mutableState.update {
                    it.copy(keyboardDialog = it.keyboardDialog.copy(loading = false, keyboard = kb))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update {
                    it.copy(
                        keyboardDialog = it.keyboardDialog.copy(
                            loading = false,
                            error = e.message ?: "安全键盘加载失败",
                        ),
                    )
                }
            }
        }
    }

    fun dismissSecureKeyboard() {
        mutableState.update { it.copy(keyboardDialog = SecureKeyboardDialogState()) }
    }

    fun onSecureKeyClick(index: Int) {
        val dlg = mutableState.value.keyboardDialog
        if (dlg.submitting || dlg.loading) return
        val kb = dlg.keyboard ?: return
        val mapped = kb.charAt(index) ?: return
        if (dlg.inputMapped.length >= 6) return
        val updated = dlg.inputMapped + mapped
        mutableState.update {
            it.copy(keyboardDialog = it.keyboardDialog.copy(inputMapped = updated, error = null))
        }
        if (updated.length == 6) {
            submitSecureKeyboardPassword(kb.encodePassword(updated))
        }
    }

    fun onSecureKeyBackspace() {
        val dlg = mutableState.value.keyboardDialog
        if (dlg.submitting || dlg.inputMapped.isEmpty()) return
        mutableState.update {
            it.copy(keyboardDialog = it.keyboardDialog.copy(inputMapped = dlg.inputMapped.dropLast(1)))
        }
    }

    private fun submitSecureKeyboardPassword(encodedPassword: String) {
        scope.launch {
            mutableState.update { it.copy(keyboardDialog = it.keyboardDialog.copy(submitting = true, error = null)) }
            when (keyboardPurpose) {
                KeyboardPurpose.UNLOST_CARD -> {
                    val account = mutableState.value.card?.account ?: return@launch
                    try {
                        val msg = dataSource.unlostCard(account, encodedPassword)
                        mutableState.update {
                            it.copy(
                                keyboardDialog = SecureKeyboardDialogState(),
                                toastMessage = msg,
                            )
                        }
                        dataSource.onRefreshAllRequested(forceNetwork = false)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        mutableState.update {
                            it.copy(
                                keyboardDialog = it.keyboardDialog.copy(
                                    submitting = false,
                                    inputMapped = "",
                                    error = e.message ?: "密码错误或解挂失败",
                                ),
                            )
                        }
                        reloadSecureKeyboard()
                    }
                }

                KeyboardPurpose.CASHIER_PAY -> {
                    mutableState.update { it.copy(keyboardDialog = SecureKeyboardDialogState()) }
                    dataSource.onCashierPasswordSubmitted(encodedPassword)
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
        val account = mutableState.value.card?.account ?: return
        scope.launch {
            mutableState.update { it.copy(actionLoading = true) }
            try {
                val msg = dataSource.modifyPayLimit(
                    account = account,
                    accType = accType,
                    dayCostLimitYuan = dayCostLimitYuan,
                    singleLimitYuan = singleLimitYuan,
                    nonPwdLimitYuan = nonPwdLimitYuan,
                )
                mutableState.update { it.copy(actionLoading = false, toastMessage = msg) }
                onSuccess()
                dataSource.onRefreshAllRequested(forceNetwork = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(actionLoading = false, toastMessage = e.message ?: "限额修改失败") }
            }
        }
    }
}
