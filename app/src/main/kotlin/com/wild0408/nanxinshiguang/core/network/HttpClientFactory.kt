package com.wild0408.nanxinshiguang.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.engine.cio.endpoint
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * 统一的 Ktor CIO [HttpClient] 工厂。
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
     * 创建一个基于 Ktor CIO 引擎的直连 [HttpClient]。
     *
     * @param connectTimeoutMs TCP 建连超时（毫秒）
     * @param requestTimeoutMs 单次请求总超时（毫秒）
     * @param socketTimeoutMs Socket 读写超时（毫秒）
     * @param installJson 是否安装 kotlinx.serialization JSON [ContentNegotiation]
     * @param json 自定义 [Json] 实例（仅在 [installJson] 为 true 时生效）
     * @param followRedirects 是否自动跟随 HTTP 重定向
     * @param keepAliveMs 可选的 CIO endpoint Keep-Alive 时长（毫秒）
     * @param connectAttempts 可选的 CIO endpoint 建连重试次数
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
    ): HttpClient = HttpClient(CIO) {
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
        if (keepAliveMs != null || connectAttempts != null) {
            engine {
                endpoint {
                    keepAliveMs?.let { keepAliveTime = it }
                    connectAttempts?.let { this.connectAttempts = it }
                }
            }
        }
    }
}
