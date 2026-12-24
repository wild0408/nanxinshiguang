package com.wild0408.nanxinshiguang.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import platform.Foundation.NSHTTPCookieAcceptPolicy

internal actual fun createPlatformHttpClient(
    keepAliveMs: Long?,
    connectAttempts: Int?,
    proxyPort: Int?,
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
            if (proxyPort != null) {
                connectionProxyDictionary = mapOf<Any?, Any?>(
                    "HTTPEnable" to 1,
                    "HTTPProxy" to "127.0.0.1",
                    "HTTPPort" to proxyPort,
                    "HTTPSEnable" to 1,
                    "HTTPSProxy" to "127.0.0.1",
                    "HTTPSPort" to proxyPort,
                    "ProxyAutoConfigEnable" to 0,
                )
            }
        }
    }
}
