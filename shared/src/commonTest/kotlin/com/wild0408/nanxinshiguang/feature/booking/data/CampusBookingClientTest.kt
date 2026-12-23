package com.wild0408.nanxinshiguang.feature.booking.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CampusBookingClientTest {
    @Test
    fun acceptsOnlyTicketForBookingEntry() {
        val entry = CampusBookingCatalog.PORTAL_ENTRY_URL
        assertTrue(isBookingTicketUrl("$entry?ticket=ST-test"))
        assertFalse(isBookingTicketUrl(entry))
        assertFalse(isBookingTicketUrl("$entry?ticket="))
        assertFalse(isBookingTicketUrl("http://meeting.nuist.edu.cn/?ticket=ST-test"))
        assertFalse(isBookingTicketUrl(entry.replace(".cn/", ".cn.invalid/") + "?ticket=ST-test"))
        assertFalse(isBookingTicketUrl(entry.replace(".cn/", ".cn:8080/") + "?ticket=ST-test"))
    }

    @Test
    fun concurrentQueriesReuseFailedLoginWithoutRequestingAnotherTicket() = runBlocking {
        var attempts = 0
        val client = CampusBookingClient {
            attempts++
            BookingResult.NotLoggedIn("未绑定")
        }
        try {
            val results = List(4) { async { client.getVisibleDates("event") } }.awaitAll()
            assertEquals(1, attempts)
            assertTrue(results.all { it == BookingResult.NotLoggedIn("未绑定") })
        } finally {
            client.close()
        }
    }
}
