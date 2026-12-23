package com.wild0408.nanxinshiguang.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import platform.Foundation.NSHTTPCookieAcceptPolicy

internal actual fun createPlatformHttpClient(
    keepAliveMs: Long?,
    connectAttempts: Int?,
    configure: HttpClientConfig<*>.() -> Unit,
): HttpClient = HttpClient(Darwin) {
    configure()
    engine {
        configureSession {
            // 共享层所有 Cookie 都由手写 CookieJar 管理，显式关闭系统级自动 Cookie 与缓存。
            HTTPCookieStorage = null
            HTTPShouldSetCookies = false
            HTTPCookieAcceptPolicy = NSHTTPCookieAcceptPolicy.NSHTTPCookieAcceptPolicyNever
            URLCache = null
        }
    }
}
