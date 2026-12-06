package com.wild0408.nanxinshiguang.core.account

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountSessionCoordinatorTest {

    @Test
    fun firstBindSetsActiveAccountWithoutClearingStoresOrIncrementingEpoch() = runBlocking {
        val storeA = RecordingStore("storeA")
        val storeB = RecordingStore("storeB")
        val coordinator = AccountSessionCoordinator(listOf(storeA, storeB))

        coordinator.onAccountBound("20230001")

        assertEquals("20230001", coordinator.activeAccountId.value)
        assertEquals(0L, coordinator.accountEpoch.value)
        assertTrue(storeA.switchEvents.isEmpty())
        assertTrue(storeB.switchEvents.isEmpty())
        assertEquals(0, storeA.unbindCount)
        assertEquals(0, storeB.unbindCount)
    }

    @Test
    fun sameAccountRebindPreservesAllStoresAndKeepsEpochUnchanged() = runBlocking {
        val storeA = RecordingStore("storeA")
        val storeB = RecordingStore("storeB")
        val coordinator = AccountSessionCoordinator(listOf(storeA, storeB))

        coordinator.onAccountBound("20230001")
        coordinator.onAccountBound("20230001")
        coordinator.onAccountBound(" 20230001 ")

        assertEquals("20230001", coordinator.activeAccountId.value)
        assertEquals(0L, coordinator.accountEpoch.value)
        assertTrue(storeA.switchEvents.isEmpty())
        assertTrue(storeB.switchEvents.isEmpty())
        assertEquals(0, storeA.unbindCount)
        assertEquals(0, storeB.unbindCount)
    }

    @Test
    fun crossAccountSwitchIncrementsEpochAndNotifiesAllStores() = runBlocking {
        val storeA = RecordingStore("storeA")
        val storeB = RecordingStore("storeB")
        val coordinator = AccountSessionCoordinator(listOf(storeA, storeB))

        coordinator.onAccountBound("20230001")
        coordinator.onAccountBound("20230002")

        assertEquals("20230002", coordinator.activeAccountId.value)
        assertEquals(1L, coordinator.accountEpoch.value)
        assertEquals(listOf<Pair<String?, String>>("20230001" to "20230002"), storeA.switchEvents)
        assertEquals(listOf<Pair<String?, String>>("20230001" to "20230002"), storeB.switchEvents)
        assertEquals(0, storeA.unbindCount)
        assertEquals(0, storeB.unbindCount)
    }

    @Test
    fun explicitUnbindIncrementsEpochClearsActiveAccountAndNotifiesAllStores() = runBlocking {
        val storeA = RecordingStore("storeA")
        val storeB = RecordingStore("storeB")
        val coordinator = AccountSessionCoordinator(listOf(storeA, storeB))

        coordinator.onAccountBound("20230001")
        coordinator.onAccountUnbound()

        assertNull(coordinator.activeAccountId.value)
        assertEquals(1L, coordinator.accountEpoch.value)
        assertTrue(storeA.switchEvents.isEmpty())
        assertTrue(storeB.switchEvents.isEmpty())
        assertEquals(1, storeA.unbindCount)
        assertEquals(1, storeB.unbindCount)
    }

    @Test
    fun unbindThenSameAccountRebindPreservesOfflineStoresWithoutSwitchClear() = runBlocking {
        val store = RecordingStore("store")
        val coordinator = AccountSessionCoordinator(listOf(store))

        coordinator.onAccountBound("20230001")
        coordinator.onAccountUnbound()
        assertEquals(1L, coordinator.accountEpoch.value)
        assertEquals(1, store.unbindCount)

        coordinator.onAccountBound("20230001")

        assertEquals("20230001", coordinator.activeAccountId.value)
        assertEquals(1L, coordinator.accountEpoch.value)
        assertTrue(store.switchEvents.isEmpty())
    }

    @Test
    fun unbindThenDifferentAccountBindTriggersSwitchClearAndIncrementsEpoch() = runBlocking {
        val store = RecordingStore("store")
        val coordinator = AccountSessionCoordinator(listOf(store))

        coordinator.onAccountBound("20230001")
        coordinator.onAccountUnbound()
        coordinator.onAccountBound("20230099")

        assertEquals("20230099", coordinator.activeAccountId.value)
        assertEquals(2L, coordinator.accountEpoch.value)
        assertEquals(1, store.unbindCount)
        assertEquals(listOf<Pair<String?, String>>("20230001" to "20230099"), store.switchEvents)
    }

    @Test
    fun failingStoreIsIsolatedAndDoesNotBlockRemainingStores() = runBlocking {
        val first = RecordingStore("first")
        val broken = RecordingStore("broken", failOnSwitch = true, failOnUnbind = true)
        val last = RecordingStore("last")
        val coordinator = AccountSessionCoordinator(listOf(first, broken, last))

        coordinator.onAccountBound("20230001")
        coordinator.onAccountBound("20230002")

        assertEquals(1L, coordinator.accountEpoch.value)
        assertEquals(listOf<Pair<String?, String>>("20230001" to "20230002"), first.switchEvents)
        assertEquals(listOf<Pair<String?, String>>("20230001" to "20230002"), last.switchEvents)

        coordinator.onAccountUnbound()

        assertEquals(2L, coordinator.accountEpoch.value)
        assertNull(coordinator.activeAccountId.value)
        assertEquals(1, first.unbindCount)
        assertEquals(1, last.unbindCount)
    }

    @Test
    fun blankStudentIdIsIgnored() = runBlocking {
        val store = RecordingStore("store")
        val coordinator = AccountSessionCoordinator(listOf(store))

        coordinator.onAccountBound("   ")

        assertNull(coordinator.activeAccountId.value)
        assertEquals(0L, coordinator.accountEpoch.value)
        assertTrue(store.switchEvents.isEmpty())
    }

    private class RecordingStore(
        override val storeName: String,
        private val failOnSwitch: Boolean = false,
        private val failOnUnbind: Boolean = false,
    ) : AccountScopedStore {
        val switchEvents = mutableListOf<Pair<String?, String>>()
        var unbindCount = 0

        override suspend fun onAccountSwitched(previousAccountId: String?, newAccountId: String) {
            if (failOnSwitch) throw IllegalStateException("simulated switch failure")
            switchEvents += previousAccountId to newAccountId
        }

        override suspend fun onAccountUnbound() {
            if (failOnUnbind) throw IllegalStateException("simulated unbind failure")
            unbindCount++
        }
    }
}
