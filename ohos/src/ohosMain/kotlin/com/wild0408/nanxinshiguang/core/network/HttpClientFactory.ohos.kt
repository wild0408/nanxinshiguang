package com.wild0408.nanxinshiguang.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.cio.CIO
import io.ktor.client.engine.cio.endpoint

/**
 * 鸿蒙原生（ohosArm64）Ktor [HttpClient] 引擎装配，与 `:shared` 中
 * `createPlatformHttpClient` 的 `expect` 声明 1:1 对齐。
 *
 * 配置语义与 `HttpClientFactory.jvm.kt` 保持一致：
 * - 超时（`HttpTimeout`）、重定向（`followRedirects`）、JSON（`ContentNegotiation`）等
 *   全部由共享层传入的 [configure] 统一装配，本文件不重复配置；
 * - `keepAliveMs` / `connectAttempts` 映射到 CIO endpoint 配置。
 *
 * 安全基线：始终使用引擎/系统默认 TLS 证书校验，禁止注入信任所有证书的自定义 TrustManager。
 *
 * 外部阻塞（详见 `ohos/README.md`）：
 * - 官方 Ktor 3.x 尚未发布 `ohosArm64` 变体（`ktor-client-core` / `ktor-client-cio` 等均无 ohos 制品）；
 * - 当前按 Ktor 公共 CIO API 编写，接入工具链侧的 Ktor-OHOS 移植版引擎后：
 *   1. 若移植版保留 `io.ktor.client.engine.cio.CIO` 包名与 endpoint DSL，本文件无需改动；
 *   2. 若替换为专用引擎（如 OHOS NetworkKit 封装），只需替换下方 `HttpClient(CIO)` 的引擎工厂并
 *      同步调整 `engine { ... }` 配置块，共享层的调用签名与配置语义保持不变。
 */
internal actual fun createPlatformHttpClient(
    keepAliveMs: Long?,
    connectAttempts: Int?,
    proxyPort: Int?,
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
