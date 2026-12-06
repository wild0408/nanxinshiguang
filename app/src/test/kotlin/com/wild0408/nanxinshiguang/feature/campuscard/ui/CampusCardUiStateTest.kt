package com.wild0408.nanxinshiguang.feature.campuscard.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CampusCardUiStateTest {

    @Test
    fun uiStateDefaultsAndBillMonthForwardGuard() {
        val currentYear = campusCardCurrentYearInt()
        val currentMonth = campusCardCurrentMonthInt()
        val defaultState = CampusCardUiState()

        assertFalse(defaultState.initialized)
        assertFalse(defaultState.notLoggedIn)
        assertEquals(CampusCardTab.BILLS, defaultState.activeTab)
        assertTrue(defaultState.filterByMonth)
        assertEquals(campusCardCurrentYearMonthString(), defaultState.selectedYearMonth)
        assertFalse(defaultState.canShiftBillMonthForward)

        val pastYearState = defaultState.copy(selectedYearMonth = "${currentYear - 1}-12")
        assertTrue(pastYearState.canShiftBillMonthForward)

        val futureYearState = defaultState.copy(selectedYearMonth = "${currentYear + 1}-01")
        assertFalse(futureYearState.canShiftBillMonthForward)

        if (currentMonth > 1) {
            val prevMonth = "%04d-%02d".format(currentYear, currentMonth - 1)
            assertTrue(defaultState.copy(selectedYearMonth = prevMonth).canShiftBillMonthForward)
        }
    }

    @Test
    fun statsPeriodForwardGuardHandlesMonthlyAndYearlyModes() {
        val currentYear = campusCardCurrentYearInt()
        val currentMonth = campusCardCurrentMonthInt()
        val base = CampusCardUiState()

        // 当前年月：无论月度还是年度都不能继续向后翻
        assertFalse(base.copy(statsYearly = false, statsYear = currentYear, statsMonth = currentMonth).canShiftStatsPeriodForward)
        assertFalse(base.copy(statsYearly = true, statsYear = currentYear, statsMonth = currentMonth).canShiftStatsPeriodForward)

        // 去年：月度与年度均允许向前翻到更近周期
        assertTrue(base.copy(statsYearly = false, statsYear = currentYear - 1, statsMonth = 12).canShiftStatsPeriodForward)
        assertTrue(base.copy(statsYearly = true, statsYear = currentYear - 1, statsMonth = 12).canShiftStatsPeriodForward)

        // 明年：不允许继续向后翻
        assertFalse(base.copy(statsYearly = false, statsYear = currentYear + 1, statsMonth = 1).canShiftStatsPeriodForward)
        assertFalse(base.copy(statsYearly = true, statsYear = currentYear + 1, statsMonth = 1).canShiftStatsPeriodForward)
    }

    @Test
    fun rechargeSheetAndSecureKeyboardStateTransitions() {
        val defaultSheet = RechargeSheetState()
        assertFalse(defaultSheet.visible)
        assertEquals(RechargeMode.ELEC_ACCOUNT, defaultSheet.mode)
        assertEquals(RechargeStep.AMOUNT, defaultSheet.step)
        assertEquals("50", defaultSheet.amountInput)
        assertFalse(defaultSheet.loading)
        assertNull(defaultSheet.error)

        val qrSheet = defaultSheet.copy(
            visible = true,
            mode = RechargeMode.ELECTRICITY,
            step = RechargeStep.QR_CODE,
            amountInput = "100",
            qrCodeUrl = "https://pay.example/qr/123",
            qrPayMethodName = "微信支付",
            qrPolling = true,
        )
        assertTrue(qrSheet.visible)
        assertEquals(RechargeMode.ELECTRICITY, qrSheet.mode)
        assertEquals(RechargeStep.QR_CODE, qrSheet.step)
        assertEquals("100", qrSheet.amountInput)
        assertTrue(qrSheet.qrPolling)

        val resultSheet = qrSheet.copy(
            step = RechargeStep.RESULT,
            qrPolling = false,
            resultSuccess = true,
            resultTitle = "充值成功",
            resultAmountYuan = 100.0,
        )
        assertEquals(RechargeStep.RESULT, resultSheet.step)
        assertTrue(resultSheet.resultSuccess)
        assertEquals(100.0, resultSheet.resultAmountYuan)

        val defaultDialog = SecureKeyboardDialogState()
        assertFalse(defaultDialog.visible)
        assertEquals("", defaultDialog.inputMapped)
        assertNull(defaultDialog.keyboard)
        assertNull(defaultDialog.error)

        val activeDialog = defaultDialog.copy(
            visible = true,
            title = "输入消费密码",
            inputMapped = "123456",
            submitting = true,
            error = "密码错误",
        )
        assertTrue(activeDialog.visible)
        assertTrue(activeDialog.submitting)
        assertEquals("123456", activeDialog.inputMapped)
        assertEquals("密码错误", activeDialog.error)
    }

    @Test
    fun dateAndYearMonthHelpersParseClampAndComputeBounds() {
        val currentYm = campusCardCurrentYearMonthString()
        assertTrue(Regex("""\d{4}-\d{2}""").matches(currentYm))
        assertEquals(campusCardCurrentYearInt() to campusCardCurrentMonthInt(), campusCardParseYearMonth(currentYm))

        assertEquals(2025 to 2, campusCardParseYearMonth("2025-02"))
        assertEquals(2025 to 1, campusCardParseYearMonth("2025-00"))
        assertEquals(2025 to 12, campusCardParseYearMonth("2025-19"))
        assertEquals(campusCardCurrentYearInt() to campusCardCurrentMonthInt(), campusCardParseYearMonth("invalid"))

        assertEquals("2025-01-01" to "2025-01-31", campusCardMonthDateBounds("2025-01"))
        assertEquals("2025-04-01" to "2025-04-30", campusCardMonthDateBounds("2025-04"))
        assertEquals("2025-02-01" to "2025-02-28", campusCardMonthDateBounds("2025-02"))
        assertEquals("2024-02-01" to "2024-02-29", campusCardMonthDateBounds("2024-02"))
    }
}
