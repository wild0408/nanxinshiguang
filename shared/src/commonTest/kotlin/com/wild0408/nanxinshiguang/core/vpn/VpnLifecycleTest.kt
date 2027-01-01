package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.vpn.tunnel.TunnelFrame
import com.wild0408.nanxinshiguang.core.vpn.tunnel.connectCandidates
import kotlinx.coroutines.*
import kotlin.test.*

class VpnLifecycleTest {
    private class Fake : VpnTunnel {
        override val isAvailable = true
        val started = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val released = CompletableDeferred<Long>()
        var calls = 0
        var fail = false
        var alive = true

        override suspend fun establish(): VpnSession {
            val id = (++calls).toLong()
            started.complete(Unit)
            withContext(NonCancellable) { gate.await() }
            if (fail) error("offline")
            return VpnSession(id, 1234)
        }
        override suspend fun release(session: VpnSession) { released.complete(session.engineId) }
        override fun isHealthy(session: VpnSession) = alive
    }

    @Test
    fun failedBurstSharesOneFailureAndBackoff() = runBlocking {
        val tunnel = Fake().apply { fail = true }
        val gateway = CampusVpnGateway(tunnel, backoffBaseMillis = 30000)
        val jobs = List(8) {
            async(start = CoroutineStart.UNDISPATCHED) { runCatching { gateway.ensureReady() } }
        }
        tunnel.gate.complete(Unit)
        assertTrue(jobs.awaitAll().all { it.exceptionOrNull()?.message == "offline" })
        assertFailsWith<VpnSocketException> { gateway.ensureReady() }
        assertEquals(1, tunnel.calls)
        tunnel.fail = false
        assertEquals(2L, gateway.ensureReady(userInitiated = true).engineId)
        gateway.close()
    }

    @Test
    fun cancelledWaiterDoesNotCancelSharedConnection() = runBlocking {
        val tunnel = Fake()
        val gateway = CampusVpnGateway(tunnel)
        val jobs = List(8) { async(start = CoroutineStart.UNDISPATCHED) { gateway.ensureReady() } }
        tunnel.started.await()
        jobs.first().cancelAndJoin()
        tunnel.gate.complete(Unit)
        assertEquals(1, jobs.drop(1).awaitAll().distinct().size)
        assertEquals(1, tunnel.calls)
        gateway.close()
    }

    @Test
    fun resetDoesNotWaitForBlockedWorkerAndDisposesLateResult() = runBlocking {
        val tunnel = Fake()
        val gateway = CampusVpnGateway(tunnel)
        val old = async { runCatching { gateway.ensureReady() } }
        tunnel.started.await()
        withTimeout(2000) {
            gateway.reset()
            assertTrue(old.await().isFailure)
        }
        assertIs<CampusVpnGateway.State.Disconnected>(gateway.currentState())
        tunnel.gate.complete(Unit)
        assertEquals(1L, withTimeout(2000) { tunnel.released.await() })
        assertEquals(2L, gateway.ensureReady().engineId)
        gateway.invalidate(1)
        assertIs<CampusVpnGateway.State.Ready>(gateway.currentState())
        gateway.close()
    }

    @Test
    fun timeoutReleasesLateSessionAndDoesNotPublishIt() = runBlocking {
        val tunnel = Fake()
        val gateway = CampusVpnGateway(tunnel, timeoutMs = 250)
        val request = async { runCatching { gateway.ensureReady() } }
        withTimeout(2000) { tunnel.started.await() }
        assertIs<VpnSocketException>(withTimeout(2000) { request.await() }.exceptionOrNull())
        tunnel.gate.complete(Unit)
        assertEquals(1L, withTimeout(2000) { tunnel.released.await() })
        assertIs<CampusVpnGateway.State.Disconnected>(gateway.currentState())
        gateway.close()
    }

    @Test
    fun onlyCurrentEngineCanVerifyReachability() = runBlocking {
        val tunnel = Fake()
        val gateway = CampusVpnGateway(tunnel)
        tunnel.gate.complete(Unit)
        val first = gateway.ensureReady()
        gateway.invalidate(first.engineId)
        val second = gateway.ensureReady()
        gateway.targetConnected(first.engineId)
        assertFalse(assertIs<CampusVpnGateway.State.Ready>(gateway.currentState()).reachedTarget)
        gateway.targetConnected(second.engineId)
        assertTrue(assertIs<CampusVpnGateway.State.Ready>(gateway.currentState()).reachedTarget)
        gateway.close()
    }

    @Test
    fun loginNeverWaitsForItsOwnTunnel() = runBlocking {
        val tunnel = Fake()
        val gateway = CampusVpnGateway(tunnel)
        withContext(PortalLoginHeld) { assertFailsWith<VpnSocketException> { gateway.ensureReady() } }
        withContext(VpnBootstrap) { assertFailsWith<VpnSocketException> { gateway.ensureReady() } }
        assertEquals(0, tunnel.calls)
        tunnel.gate.complete(Unit)
        val session = gateway.ensureReady()
        withContext(PortalLoginHeld) { assertEquals(session, gateway.ensureReady()) }
        gateway.close()
    }

    @Test
    fun endpointFailureAdvancesButHandshakeRejectionStops() = runBlocking {
        val endpoints = listOf("one" to 443, "one" to 443, "two" to 443)
        val tried = mutableListOf<String>()
        val connected = connectCandidates(endpoints) { host, _ ->
            tried += host
            if (host == "one") throw VpnSocketException("offline")
            host
        }
        assertEquals("two", connected)
        assertEquals(listOf("one", "two"), tried)
        tried.clear()
        assertFailsWith<TunnelFrame.FrameException> {
            connectCandidates<String>(endpoints) { host, _ ->
                tried += host
                throw TunnelFrame.FrameException("rejected")
            }
        }
        assertEquals(listOf("one"), tried)
        Unit
    }
}
