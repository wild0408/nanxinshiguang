package com.wild0408.nanxinshiguang.feature

import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardAccount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardCategoryStat
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTrendPoint
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardTurnoverCount
import com.wild0408.nanxinshiguang.feature.campuscard.data.SecureNumberKeyboard
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardController
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardControllerDataSource
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardTab
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CampusCardControllerTest {

    @Test
    fun campusCardControllerHandlesMonthShiftStatsKeyboardAndPayLimit() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var reloadBillCalls = 0
        var refreshAllCalls = 0
        var unlostSubmittedPassword: String? = null
        var payLimitSaved = false

        val sampleCard = CampusCardAccount(
            account = "10086",
            cardName = "校园卡",
            elecAccAmtFen = 8850L,
        )
        val sampleKeyboard = SecureNumberKeyboard(
            uuid = "uuid-123",
            mapping = "abcdefghij",
            keyImagesBase64 = List(10) { "" },
        )

        val controller = CampusCardController(
            scope = scope,
            initialState = CampusCardUiState(
                initialized = true,
                notLoggedIn = false,
                card = sampleCard,
                selectedYearMonth = "2026-06",
                statsYear = 2026,
                statsMonth = 6,
            ),
            dataSource = object : CampusCardControllerDataSource {
                override suspend fun getTurnoverCount(
                    timeFrom: String?,
                    timeTo: String?,
                    turnoverType: String?,
                ): CampusCardTurnoverCount = CampusCardTurnoverCount(expensesFen = 12300L, incomeFen = 5000L)

                override suspend fun getTurnoverTrend(
                    dateStr: String,
                    yearly: Boolean,
                ): List<CampusCardTrendPoint> = listOf(
                    CampusCardTrendPoint(dateKey = "2026-06-01", label = "06-01", expenseYuan = 12.0, incomeYuan = 0.0),
                )

                override suspend fun getTurnoverCategoryStats(
                    timeFrom: String,
                    timeTo: String,
                    type: Int,
                ): List<CampusCardCategoryStat> = listOf(
                    CampusCardCategoryStat(typeId = "1", name = "餐饮", amountYuan = 100.0),
                )

                override suspend fun lostCard(account: String): String = "挂失成功"
                override suspend fun unlostCard(account: String, encodedPassword: String): String {
                    unlostSubmittedPassword = encodedPassword
                    return "解挂成功"
                }
                override suspend fun getSecureNumberKeyboard(): SecureNumberKeyboard = sampleKeyboard
                override suspend fun modifyPayLimit(
                    account: String,
                    accType: String,
                    dayCostLimitYuan: Double,
                    singleLimitYuan: Double,
                    nonPwdLimitYuan: Double,
                ): String {
                    payLimitSaved = true
                    return "限额修改成功"
                }

                override fun onReloadBillsRequested(reset: Boolean, forceNetwork: Boolean) {
                    reloadBillCalls++
                }

                override fun onRefreshAllRequested(forceNetwork: Boolean) {
                    refreshAllCalls++
                }
            },
        )

        // Month shift backwards triggers reload
        controller.shiftBillMonth(-1)
        assertEquals("2026-05", controller.state.value.selectedYearMonth)
        assertEquals(1, reloadBillCalls)

        // Switch to STATS auto-loads summary, trend, and categories in parallel
        controller.switchTab(CampusCardTab.STATS)
        assertEquals(12300L, controller.state.value.statsSummary.expensesFen)
        assertEquals(1, controller.state.value.trendPoints.size)
        assertEquals(1, controller.state.value.expenseCategories.size)

        // Secure keyboard 6-digit input submits encoded password & triggers refreshAll
        controller.openUnlostKeyboard()
        assertTrue(controller.state.value.keyboardDialog.visible)
        controller.onSecureKeyClick(1)
        controller.onSecureKeyClick(2)
        controller.onSecureKeyBackspace()
        assertEquals("b", controller.state.value.keyboardDialog.inputMapped)
        repeat(5) { controller.onSecureKeyClick(3) }
        assertFalse(controller.state.value.keyboardDialog.visible)
        assertEquals(sampleKeyboard.encodePassword("bddddd"), unlostSubmittedPassword)
        assertEquals(1, refreshAllCalls)

        // Modify pay limit invokes onSuccess and refreshes
        var callbackCalled = false
        controller.modifyPayLimit("1", 100.0, 50.0, 30.0) { callbackCalled = true }
        assertTrue(payLimitSaved)
        assertTrue(callbackCalled)
        assertEquals(2, refreshAllCalls)

        scope.cancel()
    }
}
