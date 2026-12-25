package com.wild0408.nanxinshiguang.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.ProxyBuilder
import io.ktor.client.engine.curl.Curl
import io.ktor.client.engine.http
import com.wild0408.nanxinshiguang.core.storage.defaultPlatformCacheDir
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import okio.FileSystem
import okio.Path.Companion.toPath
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
        if (proxyPort != null) {
            proxy = ProxyBuilder.http("http://127.0.0.1:$proxyPort")
        }
        // 显式指定 HarmonyOS 系统 CA（部分 libcurl OHOS 静态构建默认 CA 路径失效，
        // 会导致 HTTPS 全部报 CURLE_PEER_FAILED_VERIFICATION）。
        val caChoice = ohosCurlCaConfig
        caChoice.file?.let { caInfo = it }
        caChoice.directory?.let { caPath = it }
    }
}

private data class OhosCaChoice(val file: String?, val directory: String?)

private val ohosCurlCaConfig: OhosCaChoice by lazy { buildOhosCaConfig() }

@OptIn(ExperimentalForeignApi::class)
private fun canReadPath(path: String): Boolean = memScoped {
    access(path.cstr.ptr, R_OK) == 0
}

private fun buildOhosCaConfig(): OhosCaChoice {
    val bundles = listOf(
        "/etc/ssl/certs/cacert.pem",
        "/system/etc/ssl/certs/cacert.pem",
    )
    val directories = listOf(
        "/etc/security/certificates",
        "/system/etc/security/certificates",
    )
    bundles.firstOrNull(::canReadPath)?.let { bundlePath ->
        val systemCerts = runCatching {
            FileSystem.SYSTEM.read(bundlePath.toPath()) { readByteArray() }
        }.getOrNull()
        if (systemCerts != null && systemCerts.isNotEmpty()) {
            // icard.nuist.edu.cn 只下发叶证书，缺少 Xcc Trust OV SSL CA 中间证书；
            // 将公开中间证书/根证书追加到系统 CA bundle 的私有副本中，保持严格校验。
            val combined = buildList {
                add(systemCerts)
                add("\n".encodeToByteArray())
                add(OHOS_EXTRA_CA_PEM.encodeToByteArray())
                add("\n".encodeToByteArray())
            }.let { parts ->
                val total = parts.sumOf { it.size }
                val out = ByteArray(total)
                var offset = 0
                for (part in parts) {
                    part.copyInto(out, offset)
                    offset += part.size
                }
                out
            }
            writeCaBundleFile(combined)?.let { return OhosCaChoice(file = it, directory = null) }
        }
    }
    // 系统 bundle 不可读时，使用 ArkTS 启动时从 rawfile 复制到缓存的全量公共 CA bundle（含系统忽略的中间证书）。
    val bundledPath = defaultPlatformCacheDir() / "ca" / "bundled-cacert.pem"
    if (FileSystem.SYSTEM.exists(bundledPath)) {
        val bundledCerts = runCatching {
            FileSystem.SYSTEM.read(bundledPath) { readByteArray() }
        }.getOrNull()
        if (bundledCerts != null && bundledCerts.isNotEmpty()) {
            val combined = buildList {
                add(bundledCerts)
                add("\n".encodeToByteArray())
                add(OHOS_EXTRA_CA_PEM.encodeToByteArray())
                add("\n".encodeToByteArray())
            }.let { parts ->
                val total = parts.sumOf { it.size }
                val out = ByteArray(total)
                var offset = 0
                for (part in parts) {
                    part.copyInto(out, offset)
                    offset += part.size
                }
                out
            }
            writeCaBundleFile(combined)?.let { return OhosCaChoice(file = it, directory = null) }
        }
    }
    // 若系统 bundle 不可读但系统证书目录可读：libcurl/OpenSSL 同时加载 CAINFO 与 CAPATH。
    directories.firstOrNull(::canReadPath)?.let { dirPath ->
        writeCaBundleFile(OHOS_EXTRA_CA_PEM.encodeToByteArray())?.let {
            return OhosCaChoice(file = it, directory = dirPath)
        }
    }
    return OhosCaChoice(file = null, directory = null)
}

private fun writeCaBundleFile(bytes: ByteArray): String? = runCatching {
    val target = defaultPlatformCacheDir() / "ca" / "cacert.pem"
    FileSystem.SYSTEM.createDirectories(target.parent!!)
    FileSystem.SYSTEM.write(target) { write(bytes) }
    target.toString()
}.getOrNull()
