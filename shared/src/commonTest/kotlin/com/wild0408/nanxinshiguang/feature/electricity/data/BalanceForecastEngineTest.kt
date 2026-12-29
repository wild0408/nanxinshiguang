package com.wild0408.nanxinshiguang.feature.electricity.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BalanceForecastEngineTest {

    private val dayMs = 86_400_000L

    @Test
    fun forecastElectricityComputesDailyUsageIgnoringRechargeSpikes() {
        val base = 1_700_000_000_000L
        // Day 0: 30 kWh -> Day 2: 20 kWh (used 10) -> Day 3: 70 kWh (recharged +50, ignored) -> Day 5: 55 kWh (used 15)
        // Total drop = 25 kWh over 5 days = 5.0 kWh/day; remaining 12 kWh -> ~2.4 days
        val history = listOf(
            base to 30.0,
            base + 2 * dayMs to 20.0,
            base + 3 * dayMs to 70.0,
            base + 5 * dayMs to 55.0,
        )

        val forecast = BalanceForecastEngine.forecastElectricity(
            currentBalanceKwh = 12.0,
            history = history,
            thresholdKwh = 15.0,
            nowMillis = base + 5 * dayMs,
        )

        assertNotNull(forecast.dailyUsageKwh)
        assertEquals(5.0, forecast.dailyUsageKwh, 0.01)
        assertEquals(2, forecast.estimatedDaysRounded)
        assertTrue(forecast.isLowBalance)
        assertTrue(forecast.isUrgentDaysLeft)
    }

    @Test
    fun forecastElectricityHandlesInsufficientHistoryAndDisabledThreshold() {
        val forecast = BalanceForecastEngine.forecastElectricity(
            currentBalanceKwh = 8.0,
            history = listOf(1_000L to 8.0),
            thresholdKwh = 0.0,
            nowMillis = 2_000L,
        )
        assertNull(forecast.dailyUsageKwh)
        assertNull(forecast.estimatedDaysLeft)
        assertFalse(forecast.isLowBalance)
        assertFalse(forecast.isUrgentDaysLeft)
    }

    @Test
    fun campusCardAlertAndCooldownWorkCorrectly() {
        val alert = BalanceForecastEngine.evaluateCampusCardAlert(
            currentBalanceYuan = 18.5,
            thresholdYuan = 20.0,
        )
        assertTrue(alert.isLowBalance)

        val now = 10_000_000_000L
        assertTrue(BalanceForecastEngine.shouldNotify(isLow = true, lastNotifiedAtMs = 0L, nowMillis = now))
        assertFalse(
            BalanceForecastEngine.shouldNotify(
                isLow = true,
                lastNotifiedAtMs = now - 60_000L,
                nowMillis = now,
            ),
        )
        assertTrue(
            BalanceForecastEngine.shouldNotify(
                isLow = true,
                lastNotifiedAtMs = now - BalanceForecastEngine.ALERT_COOLDOWN_MS - 1L,
                nowMillis = now,
            ),
        )
    }
}
