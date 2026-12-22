package com.wild0408.nanxinshiguang.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.cio.CIO
import io.ktor.client.engine.cio.endpoint

internal actual fun createPlatformHttpClient(
    keepAliveMs: Long?,
    connectAttempts: Int?,
    configure: HttpClientConfig<*>.() -> Unit,
): HttpClient = HttpClient(CIO) {
    configure()
    if (keepAliveMs != null || connectAttempts != null) {
        engine {
            endpoint {
                keepAliveMs?.let { keepAliveTime = it }
                connectAttempts?.let { this.connectAttempts = it }
            }
        }
    }
}
