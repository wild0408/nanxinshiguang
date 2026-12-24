package com.wild0408.nanxinshiguang.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.curl.Curl
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import platform.posix.R_OK
import platform.posix.access

/**
 * 鸿蒙原生（ohosArm64 / ohosX64）Ktor [HttpClient] 引擎装配，与 `:shared` 中
 * `createPlatformHttpClient` 的 `expect` 声明 1:1 对齐。
 *
 * 配置语义与 `HttpClientFactory.jvm.kt` 保持一致：
 * - 超时（`HttpTimeout`）、重定向（`followRedirects`）、JSON（`ContentNegotiation`）等
 *   全部由共享层传入的 [configure] 统一装配，本文件不重复配置；
 * - OHOS 使用 CPF 移植的 Ktor Curl 引擎（内置 libcurl + OpenSSL），因为 Ktor CIO 在
 *   Kotlin/Native OHOS 上不支持 TLS；`keepAliveMs` / `connectAttempts` 为 CIO 专属参数，
 *   在 Curl 引擎上忽略。
 *
 * 安全基线：始终使用引擎/系统默认 TLS 证书校验，禁止注入信任所有证书的自定义 TrustManager。
 */
internal actual fun createPlatformHttpClient(
    keepAliveMs: Long?,
    connectAttempts: Int?,
    proxyPort: Int?,
    configure: HttpClientConfig<*>.() -> Unit,
): HttpClient = HttpClient(Curl) {
    configure()
    engine {
        // 显式指定 HarmonyOS 系统 CA（部分 libcurl OHOS 静态构建默认 CA 路径失效，
        // 会导致 HTTPS 全部报 CURLE_PEER_FAILED_VERIFICATION）。
        val caChoice = detectOhosCa()
        caChoice.file?.let { caInfo = it }
        caChoice.directory?.let { caPath = it }
    }
}

private data class OhosCaChoice(val file: String?, val directory: String?)

@OptIn(ExperimentalForeignApi::class)
private fun canReadPath(path: String): Boolean = memScoped {
    access(path.cstr.ptr, R_OK) == 0
}

private fun detectOhosCa(): OhosCaChoice {
    val bundles = listOf(
        "/etc/ssl/certs/cacert.pem",
        "/system/etc/ssl/certs/cacert.pem",
    )
    bundles.firstOrNull(::canReadPath)?.let { return OhosCaChoice(file = it, directory = null) }
    val directories = listOf(
        "/etc/security/certificates",
        "/system/etc/security/certificates",
    )
    directories.firstOrNull(::canReadPath)?.let { return OhosCaChoice(file = null, directory = it) }
    return OhosCaChoice(file = null, directory = null)
}
