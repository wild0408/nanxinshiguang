package com.wild0408.nanxinshiguang.feature.sevenma.data

import kotlinx.coroutines.Job
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SevenMaStateGuardTest {

    @Test
    fun orderPageParserReadsSourcePaginationEnvelope() {
        val page = SevenMaResponseParser.parseOrderPage(SevenMaMsgPack.decodeToJsonElement(
            SevenMaMsgPack.encode(mapOf(
                "data" to listOf(mapOf("order_id" to 123, "order_type" to 1)),
                "meta" to mapOf("pagination" to mapOf("current_page" to 2, "total_pages" to 4)),
            )),
        ))
        assertEquals(2, page.currentPage)
        assertEquals(4, page.totalPages)
        assertEquals(123L, page.orders.single().orderId)
    }
    @Test
    fun orderPageParserReadsNestedOrdersWithPagination() {
        val page = SevenMaResponseParser.parseOrderPage(Json.parseToJsonElement(
            """{"data":{"orders":[{"order_id":42}],"pagination":{"current_page":2,"total_pages":3}}}""",
        ))
        assertEquals(listOf(42L), page.orders.map { it.orderId })
        assertEquals(2, page.currentPage)
        assertEquals(3, page.totalPages)
    }

    @Test
    fun realtimeAuthorityWinsOverOlderRefreshResult() {
        val pushed = AuthorityRefreshState(authority = "pushed", stale = false)

        assertEquals(
            pushed,
            mergeAuthorityRefresh(
                current = pushed,
                fetchedAuthority = "older refresh",
                refreshSucceeded = true,
                hasNewerRealtimeUpdate = true,
            ),
        )
        assertEquals(
            AuthorityRefreshState(authority = "refresh", stale = false),
            mergeAuthorityRefresh(pushed, "refresh", refreshSucceeded = true, hasNewerRealtimeUpdate = false),
        )
        assertEquals(
            AuthorityRefreshState(authority = "pushed", stale = true),
            mergeAuthorityRefresh(pushed.copy(stale = true), null, refreshSucceeded = false, hasNewerRealtimeUpdate = true),
        )
    }

    @Test
    fun switchingOrderTypeClearsOldOrdersAndShowsLoadingPlaceholder() {
        val previous = SevenMaOverviewState(
            orders = listOf(SevenMaOrderRecord(orderId = 1, orderSn = "old")),
            selectedOrderType = 1,
            ordersPage = 4,
            ordersHasMore = true,
        )

        val loading = previous.beginOrderTypeLoad(2)

        assertEquals(2, loading.selectedOrderType)
        assertTrue(loading.orders.isEmpty())
        assertEquals(0, loading.ordersPage)
        assertFalse(loading.ordersHasMore)
        assertTrue(loading.isLoadingOrders)
        assertTrue(loading.shouldShowOrdersPlaceholder())
    }

    @Test
    fun orderPagesAppendAndStopAtLastPage() {
        val initial = SevenMaOverviewState(selectedOrderType = 1, isLoadingOrders = true)
            .applyOrderPage(1, SevenMaOrderPage(
                orders = listOf(SevenMaOrderRecord(orderId = 1)),
                currentPage = 1,
                totalPages = 2,
            ))
        assertEquals(1, initial.orders.size)
        assertTrue(initial.ordersHasMore)
        assertFalse(initial.isLoadingOrders)

        val second = initial.copy(isLoadingOrders = true).applyOrderPage(1, SevenMaOrderPage(
            orders = listOf(SevenMaOrderRecord(orderId = 1), SevenMaOrderRecord(orderId = 2)),
            currentPage = 2,
            totalPages = 2,
        ), append = true)
        assertEquals(listOf(1L, 2L), second.orders.map { it.orderId })
        assertFalse(second.ordersHasMore)
        assertFalse(initial.applyOrderPage(1, SevenMaOrderPage(currentPage = 1, totalPages = 2), append = true).ordersHasMore)
        val failed = initial.copy(isLoadingOrders = true).failOrderPage(1, "network error")
        assertEquals(initial.orders, failed.orders)
        assertTrue(failed.ordersHasMore)
        assertFalse(failed.isLoadingOrders)

        assertEquals(second, second.applyOrderPage(2, SevenMaOrderPage(
            orders = listOf(SevenMaOrderRecord(orderId = 3)), currentPage = 1, totalPages = 1,
        )))
    }

    @Test
    fun staleConnectionEpochCannotUpdateNewSession() {
        val epoch = SevenMaConnectionEpoch()
        val old = epoch.current()
        assertTrue(epoch.accepts(old))
        val current = epoch.invalidate()
        assertFalse(epoch.accepts(old))
        assertTrue(epoch.accepts(current))
        assertFalse(epoch.accepts(current + 1))
    }

    @Test
    fun staleReaderCannotClearNewConnectionHeartbeat() {
        val oldHeartbeat = Job()
        val newHeartbeat = Job()
        val activeHeartbeat = java.util.concurrent.atomic.AtomicReference<Job?>(newHeartbeat)

        SevenMaWsClient.cancelHeartbeatIfOwned(activeHeartbeat, oldHeartbeat)

        assertTrue(activeHeartbeat.get() === newHeartbeat)
        assertTrue(oldHeartbeat.isCancelled)
        assertFalse(newHeartbeat.isCancelled)

        SevenMaWsClient.cancelHeartbeatIfOwned(activeHeartbeat, newHeartbeat)
        assertNull(activeHeartbeat.get())
        assertTrue(newHeartbeat.isCancelled)
    }

    @Test
    fun unrelatedPushAndAckCannotCompleteLockCommand() {
        assertFalse(SevenMaWsClient.matchesCommand(83002, "", "", 3002, "order_open_car"))
        assertFalse(SevenMaWsClient.matchesCommand(666, "order_state", "", 3002, "order_open_car"))
        assertFalse(SevenMaWsClient.matchesCommand(666, "order_open_car", "lock_state", 3002, "order_open_car"))
        assertTrue(SevenMaWsClient.matchesCommand(666, "order_open_car", "", 3002, "order_open_car"))
        assertTrue(SevenMaWsClient.matchesCommand(3002, "", "", 3002, "order_open_car"))
    }

    @Test
    fun orderStateParsesNestedPushAndRejectsIncompleteData() {
        val payload = SevenMaMsgPack.encode(mapOf(
            "scene" to mapOf("fn" to "order_state"),
            "data" to mapOf("status_code" to 200, "data" to mapOf(
                "unauthorized_code" to 7,
                "order" to mapOf("order_id" to 123, "order_state" to 30),
            )),
        ))
        val result = SevenMaWsClient.parseOrderStateResponse(payload)
        assertTrue(result is SevenMaResult.Success)
        assertTrue(result.data.hasUnpaidOrder)
        assertEquals(123L, result.data.order?.orderId)
        assertTrue(SevenMaWsClient.parseOrderStateResponse(
            SevenMaMsgPack.encode(mapOf("status_code" to 200, "data" to emptyMap<String, Any>())),
        ) is SevenMaResult.Error)
    }

    @Test
    fun returnPayloadCanOmitBackTypeForServerSideDecision() {
        val payload = SevenMaMsgPack.encode(mapOf(
            "scene" to mapOf("fn" to "order_close_car"),
            "data" to mapOf("status_code" to 200, "data" to mapOf("ret" to 2)),
        ))
        assertTrue(
            SevenMaWsClient.parseLockControlResponse(payload, "还车成功", "关锁失败") is SevenMaResult.Success,
        )
    }

    @Test
    fun orderStatePreservesVerificationChallenge() {
        val result = SevenMaWsClient.parseOrderStateResponse(SevenMaMsgPack.encode(mapOf(
            "scene" to mapOf("fn" to "order_state"),
            "data" to mapOf("status_code" to 40301, "data" to mapOf("login_key" to "fixture-key")),
        )))
        assertTrue(result is SevenMaResult.Error)
        assertEquals("fixture-key", result.verificationLoginKey)
    }

    @Test
    fun businessVerificationPreservesKeyWithoutTreatingItAsLogout() {
        val root = Json.parseToJsonElement("""{"status_code":40301,"message":"verify","data":{"login_key":"fixture-key"}}""").jsonObject
        val error = SevenMaResponseParser.parseBusinessError(root, 40301, "error")
        assertEquals(40301, error.code)
        assertEquals("fixture-key", error.verificationLoginKey)
        assertNull(SevenMaResponseParser.parseBusinessError(root, 406, "error").verificationLoginKey)
    }

    @Test
    fun ridingControlsRequireFreshStateWithoutVerification() {
        val riding = SevenMaOverviewState(
            authority = SevenMaCarAuthority(unauthorizedCode = 6), authorityStale = false,
        )
        assertTrue(riding.canControlRide)
        assertFalse(riding.copy(authorityStale = true).canControlRide)
        assertFalse(riding.copy(verificationRequired = true).canControlRide)
        assertFalse(riding.copy(authority = SevenMaCarAuthority(unauthorizedCode = 7)).canControlRide)
        assertFalse(SevenMaOverviewState().canControlRide)
    }
}
