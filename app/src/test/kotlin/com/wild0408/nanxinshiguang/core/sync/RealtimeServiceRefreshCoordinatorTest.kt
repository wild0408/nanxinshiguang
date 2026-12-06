package com.wild0408.nanxinshiguang.core.sync

import com.wild0408.nanxinshiguang.core.account.AccountSessionCoordinator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class RealtimeServiceRefreshCoordinatorTest {

    @Test
    fun rapidRepeatedRefreshWithinTtlIsSkipped() = runBlocking {
        var nowMs = 1_000L
        var calls = 0
        val coordinator = RealtimeServiceRefreshCoordinator(
            sources = listOf(RealtimeRefreshSource("source") { calls++ }),
            minRefreshIntervalMs = 5 * 60 * 1000L,
            clockMs = { nowMs },
        )

        coordinator.refreshOnAppStart()
        assertEquals(1, calls)

        nowMs += 60_000L
        coordinator.refreshOnAppStart()
        assertEquals(1, calls)

        nowMs += 4 * 60 * 1000L - 1L
        coordinator.refreshOnAppStart()
        assertEquals(1, calls)
    }

    @Test
    fun refreshExecutesAgainAfterTtlExpires() = runBlocking {
        var nowMs = 10_000L
        var calls = 0
        val coordinator = RealtimeServiceRefreshCoordinator(
            sources = listOf(RealtimeRefreshSource("source") { calls++ }),
            minRefreshIntervalMs = 300_000L,
            clockMs = { nowMs },
        )

        coordinator.refreshOnAppStart()
        assertEquals(1, calls)

        nowMs += 300_000L
        coordinator.refreshOnAppStart()
        assertEquals(2, calls)
    }

    @Test
    fun forceRefreshBypassesTtlCooldown() = runBlocking {
        var nowMs = 5_000L
        var calls = 0
        val coordinator = RealtimeServiceRefreshCoordinator(
            sources = listOf(RealtimeRefreshSource("source") { calls++ }),
            minRefreshIntervalMs = 300_000L,
            clockMs = { nowMs },
        )

        coordinator.refreshOnAppStart()
        assertEquals(1, calls)

        nowMs += 1_000L
        coordinator.refreshOnAppStart(force = true)
        assertEquals(2, calls)
    }

    @Test
    fun resetCooldownAllowsImmediateRefresh() = runBlocking {
        var nowMs = 5_000L
        var calls = 0
        val coordinator = RealtimeServiceRefreshCoordinator(
            sources = listOf(RealtimeRefreshSource("source") { calls++ }),
            minRefreshIntervalMs = 300_000L,
            clockMs = { nowMs },
        )

        coordinator.refreshOnAppStart()
        assertEquals(1, calls)

        coordinator.resetCooldown()
        nowMs += 1_000L
        coordinator.refreshOnAppStart()
        assertEquals(2, calls)
    }

    @Test
    fun accountEpochChangeBypassesTtlCooldown() = runBlocking {
        var nowMs = 5_000L
        var calls = 0
        val accountCoordinator = AccountSessionCoordinator(emptyList())
        val refreshCoordinator = RealtimeServiceRefreshCoordinator(
            sources = listOf(RealtimeRefreshSource("source") { calls++ }),
            minRefreshIntervalMs = 300_000L,
            clockMs = { nowMs },
            accountEpochProvider = { accountCoordinator.accountEpoch.value },
        )

        accountCoordinator.onAccountBound("20230001")
        refreshCoordinator.refreshOnAppStart()
        assertEquals(1, calls)

        nowMs += 1_000L
        refreshCoordinator.refreshOnAppStart()
        assertEquals(1, calls)

        accountCoordinator.onAccountBound("20230002")
        nowMs += 1_000L
        refreshCoordinator.refreshOnAppStart()
        assertEquals(2, calls)
    }

    @Test
    fun perSourceFailureIsIsolatedAndRemainingSourcesStillRun() = runBlocking {
        var firstCalls = 0
        var failingCalls = 0
        var thirdCalls = 0
        val coordinator = RealtimeServiceRefreshCoordinator(
            sources = listOf(
                RealtimeRefreshSource("first") { firstCalls++ },
                RealtimeRefreshSource("failing") {
                    failingCalls++
                    throw IllegalStateException("network timeout")
                },
                RealtimeRefreshSource("third") { thirdCalls++ },
            ),
            minRefreshIntervalMs = 300_000L,
            clockMs = { 0L },
        )

        coordinator.refreshOnAppStart()

        assertEquals(1, firstCalls)
        assertEquals(1, failingCalls)
        assertEquals(1, thirdCalls)
    }

    @Test
    fun concurrentRefreshCallsAreDeduplicatedByMutex() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var calls = 0
        val coordinator = RealtimeServiceRefreshCoordinator(
            sources = listOf(
                RealtimeRefreshSource("slow") {
                    calls++
                    started.complete(Unit)
                    release.await()
                },
            ),
            minRefreshIntervalMs = 300_000L,
            clockMs = { 10_000L },
        )

        val firstJob = launch(Dispatchers.Default) {
            coordinator.refreshOnAppStart()
        }
        started.await()

        coordinator.refreshOnAppStart(force = true)
        release.complete(Unit)
        firstJob.join()

        assertEquals(1, calls)
    }
}
