package com.wild0408.nanxinshiguang.feature.sevenma.data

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
