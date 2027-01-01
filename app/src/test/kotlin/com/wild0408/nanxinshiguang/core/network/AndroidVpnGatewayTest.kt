package com.wild0408.nanxinshiguang.core.network

import kotlinx.coroutines.*
import kotlin.test.*

class AndroidVpnGatewayTest {
    @Test
    fun backgroundBurstAndReset() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        var attempts = 0
        val gateway = CampusVpnGateway(object : VpnTunnel {
            override val isAvailable = true
            override suspend fun establish(): VpnSession {
                attempts++
                gate.await()
                error("offline")
            }
            override suspend fun release(session: VpnSession) = Unit
        })
        val jobs = List(8) {
            async(start = CoroutineStart.UNDISPATCHED) { runCatching { gateway.ensureReady() } }
        }
        gate.complete(Unit)
        assertTrue(jobs.awaitAll().all { it.exceptionOrNull()?.message == "offline" })
        assertFailsWith<java.io.IOException> { gateway.ensureReady() }
        assertEquals(1, attempts)
        gateway.reset()
        assertFailsWith<IllegalStateException> { gateway.ensureReady() }
        assertEquals(2, attempts)
        gateway.close()
    }
}
