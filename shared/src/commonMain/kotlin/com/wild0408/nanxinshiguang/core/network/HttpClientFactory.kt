package com.wild0408.nanxinshiguang.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

internal expect fun createPlatformHttpClient(
    keepAliveMs: Long?,
    connectAttempts: Int?,
    proxyPort: Int?,
    configure: HttpClientConfig<*>.() -> Unit,
): HttpClient

/**
 * 统一的跨平台 Ktor [HttpClient] 工厂（JVM/Android 使用 CIO 引擎，iOS 使用 Darwin 引擎）。
 *
 * 安全基线：
 * - 始终使用系统默认 TLS 证书校验，禁止信任所有证书的自定义 `TrustManager`；
 * - 所有客户端默认配置连接、读取与请求超时，防止网络异常挂起耗尽资源。
 */
object HttpClientFactory {

    val defaultJson: Json = Json {
        ignoreUnknownKeys = true
    }

    /**
     * 共享底层直连引擎的基座客户端：
     * 通过 `sharedDirectBaseClient.config { ... }` 派生的客户端复用同一引擎连接池与 TLS 会话，
     * 且派生客户端 `close()` 时不会关闭共享引擎，避免 15+ 个业务客户端各自创建独立连接池与线程。
     */
    private val sharedDirectBaseClient: HttpClient by lazy {
        createPlatformHttpClient(
            keepAliveMs = null,
            connectAttempts = null,
            proxyPort = null,
        ) {}
    }

    /**
     * 创建一个基于当前平台默认引擎的直连 [HttpClient]。
     *
     * @param connectTimeoutMs TCP 建连超时（毫秒）
     * @param requestTimeoutMs 单次请求总超时（毫秒）
     * @param socketTimeoutMs Socket 读写超时（毫秒）
     * @param installJson 是否安装 kotlinx.serialization JSON [ContentNegotiation]
     * @param json 自定义 [Json] 实例（仅在 [installJson] 为 true 时生效）
     * @param followRedirects 是否自动跟随 HTTP 重定向
     * @param keepAliveMs 可选的 CIO endpoint Keep-Alive 时长（毫秒，仅 CIO 引擎生效）
     * @param connectAttempts 可选的 CIO endpoint 建连重试次数（仅 CIO 引擎生效）
     * @param extraConfig 可选附加客户端配置（如 `defaultRequest` 默认头）
     */
    fun createDirectClient(
        connectTimeoutMs: Long = 10_000L,
        requestTimeoutMs: Long = 15_000L,
        socketTimeoutMs: Long = 15_000L,
        installJson: Boolean = false,
        json: Json = defaultJson,
        followRedirects: Boolean = true,
        keepAliveMs: Long? = null,
        connectAttempts: Int? = null,
        extraConfig: HttpClientConfig<*>.() -> Unit = {},
    ): HttpClient {
        val configureBlock: HttpClientConfig<*>.() -> Unit = {
            this.followRedirects = followRedirects
            if (installJson) {
                install(ContentNegotiation) {
                    json(json)
                }
            }
            install(HttpTimeout) {
                connectTimeoutMillis = connectTimeoutMs
                requestTimeoutMillis = requestTimeoutMs
                socketTimeoutMillis = socketTimeoutMs
            }
            extraConfig()
        }
        return if (keepAliveMs == null && connectAttempts == null) {
            sharedDirectBaseClient.config(configureBlock)
        } else {
            createPlatformHttpClient(
                keepAliveMs = keepAliveMs,
                connectAttempts = connectAttempts,
                proxyPort = null,
                configure = configureBlock,
            )
        }
    }

    /**
     * 创建通过本地回环 HTTP CONNECT 代理访问的 [HttpClient]（用于校园 VPN 隧道白名单域名）。
     * 仅 iOS 共享端实际启用代理；JVM/桌面当前忽略代理参数保持直连。
     */
    fun createTunneledClient(
        proxyPort: Int,
        connectTimeoutMs: Long = 15_000L,
        requestTimeoutMs: Long = 25_000L,
        socketTimeoutMs: Long = 25_000L,
        installJson: Boolean = false,
        json: Json = defaultJson,
        followRedirects: Boolean = false,
        extraConfig: HttpClientConfig<*>.() -> Unit = {},
    ): HttpClient = createPlatformHttpClient(
        keepAliveMs = null,
        connectAttempts = null,
        proxyPort = proxyPort,
    ) {
        this.followRedirects = followRedirects
        if (installJson) {
            install(ContentNegotiation) {
                json(json)
            }
        }
        install(HttpTimeout) {
            connectTimeoutMillis = connectTimeoutMs
            requestTimeoutMillis = requestTimeoutMs
            socketTimeoutMillis = socketTimeoutMs
        }
        extraConfig()
    }
}
