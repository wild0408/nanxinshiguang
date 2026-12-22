package com.wild0408.nanxinshiguang.feature.bus.ui

import com.wild0408.nanxinshiguang.feature.bus.data.BusRepository
import com.wild0408.nanxinshiguang.feature.bus.data.BusSnapshot
import com.wild0408.nanxinshiguang.feature.bus.data.BusVehicle
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.callContext
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.InternalAPI
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BusMapViewModelTest {

    @Test
    fun uiStateDefaultsAndLastUpdatedMillis() {
        val initial = BusMapUiState()
        assertNull(initial.snapshot)
        assertTrue(initial.loading)
        assertNull(initial.error)
        assertNull(initial.lastUpdatedMillis)

        val snapshot = BusSnapshot(
            vehicles = listOf(
                BusVehicle(
                    id = "NXD5",
                    online = true,
                    longitude = 118.715,
                    latitude = 32.202,
                    heading = 90.0,
                    speed = 18.5,
                    gpsTime = "2026-04-10 08:30:00",
                ),
            ),
            fetchedAtMillis = 1_712_738_000_000L,
        )
        val loaded = initial.copy(snapshot = snapshot, loading = false)
        assertEquals(1_712_738_000_000L, loaded.lastUpdatedMillis)
        assertFalse(loaded.loading)
    }

    @Test
    fun refreshNowSuccessErrorAndRecoveryTransitions() = runBlocking {
        var shouldFailStatus = false
        val client = HttpClient(
            FakeBusHttpEngine { request ->
                val url = request.url.toString()
                when {
                    url.contains("indexelct.html") -> """
                        <script>
                            var u = "StandardApiAction_login.action?account=campus&password=secret";
                            var v = "vehiIdno=NXD5,NXD6";
                        </script>
                    """.trimIndent()
                    url.contains("StandardApiAction_login.action") ->
                        """{"result":0,"jsession":"tok-123"}"""
                    url.contains("StandardApiAction_getDeviceStatus.action") -> {
                        if (shouldFailStatus) {
                            """{"result":5,"resultTip":"会话已过期"}"""
                        } else {
                            """
                            {
                              "result": 0,
                              "status": [
                                {
                                  "vid": "NXD5",
                                  "ol": 1,
                                  "mlng": "118.715000",
                                  "mlat": "32.202000",
                                  "hx": "45",
                                  "sp": "12.5",
                                  "gt": "2026-04-10 09:00:00"
                                },
                                {
                                  "vid": "NXD6",
                                  "ol": 0,
                                  "mlng": "118.718000",
                                  "mlat": "32.204000",
                                  "hx": "180"
                                }
                              ]
                            }
                            """.trimIndent()
                        }
                    }
                    else -> error("Unexpected request URL: $url")
                }
            },
        )
        try {
            val viewModel = BusMapViewModel(BusRepository(client))
            viewModel.stopPolling()

            // 1. 首次刷新成功
            viewModel.refreshNow()
            val afterSuccess = viewModel.uiState.value
            assertFalse(afterSuccess.loading)
            assertNull(afterSuccess.error)
            val successSnapshot = assertNotNull(afterSuccess.snapshot)
            assertNotNull(afterSuccess.lastUpdatedMillis)
            assertEquals(2, successSnapshot.vehicles.size)
            assertEquals("NXD5", successSnapshot.vehicles[0].id)
            assertTrue(successSnapshot.vehicles[0].online)
            assertEquals("NXD6", successSnapshot.vehicles[1].id)
            assertFalse(successSnapshot.vehicles[1].online)

            // 2. 接口返回错误时保留上一次快照并记录错误信息
            shouldFailStatus = true
            viewModel.refreshNow()
            val afterError = viewModel.uiState.value
            assertFalse(afterError.loading)
            assertEquals("会话已过期", afterError.error)
            assertEquals(afterSuccess.snapshot, afterError.snapshot)

            // 3. 恢复成功后清除错误并更新快照
            shouldFailStatus = false
            viewModel.refreshNow()
            val afterRecovery = viewModel.uiState.value
            assertFalse(afterRecovery.loading)
            assertNull(afterRecovery.error)
            val recoverySnapshot = assertNotNull(afterRecovery.snapshot)
            assertEquals(2, recoverySnapshot.vehicles.size)
        } finally {
            client.close()
        }
    }
}

@OptIn(InternalAPI::class)
private class FakeBusHttpEngine(
    private val handler: (HttpRequestData) -> String,
) : HttpClientEngineBase("fake-bus-engine") {
    override val config: HttpClientEngineConfig = HttpClientEngineConfig()
    override val dispatcher: CoroutineDispatcher = Dispatchers.Unconfined

    override suspend fun execute(data: HttpRequestData): HttpResponseData {
        val body = handler(data)
        val requestCallContext: CoroutineContext = callContext()
        return HttpResponseData(
            statusCode = HttpStatusCode.OK,
            requestTime = GMTDate(),
            headers = Headers.build {
                append(HttpHeaders.ContentType, "application/json; charset=utf-8")
            },
            version = HttpProtocolVersion.HTTP_1_1,
            body = ByteReadChannel(body.toByteArray(Charsets.UTF_8)),
            callContext = requestCallContext,
        )
    }
}
