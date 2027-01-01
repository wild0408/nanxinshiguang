package com.wild0408.nanxinshiguang.feature.settings.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import io.ktor.client.*
import io.ktor.client.plugins.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.client.call.body
import okio.ByteString.Companion.toByteString
import kotlinx.coroutines.CancellationException
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * WebDAV 协议通信客户端
 * 职责：处理物理文件与目录的传输，支持多级目录级联创建。
 */
class WebDavClient(
    private val config: WebDavConfig
) {

    @OptIn(ExperimentalEncodingApi::class)
    private val basicAuthHeader: String by lazy {
        val encoded = Base64.encode("${config.username}:${config.password}".encodeToByteArray())
        "Basic $encoded"
    }

    private val client by lazy {
        HttpClientFactory.createDirectClient(
            connectTimeoutMs = 15_000L,
            requestTimeoutMs = 30_000L,
            socketTimeoutMs = 30_000L,
        ) {
            defaultRequest {
                header(HttpHeaders.Authorization, basicAuthHeader)
            }
        }
    }

    private val normalizedBaseUrl: String
        get() = if (config.baseUrl.endsWith("/")) config.baseUrl else "${config.baseUrl}/"

    private fun buildFullUrl(relativePath: String): String {
        val root = config.getCleanRootPath()
        val relative = relativePath.trim('/')
        return "$normalizedBaseUrl$root$relative"
    }

    suspend fun ensureRootDirectoryExists(): Boolean {
        val rootDir = config.getCleanRootPath().trim('/')
        return ensureRemoteDirChainExists(rootDir)
    }

    private suspend fun ensureRemoteDirChainExists(relativeDirChain: String): Boolean {
        if (relativeDirChain.isEmpty()) return true

        val pathSegments = relativeDirChain.split('/').filter { it.isNotEmpty() }
        var currentPath = ""

        try {
            for (segment in pathSegments) {
                currentPath = if (currentPath.isEmpty()) segment else "$currentPath/$segment"
                val fullUrl = "$normalizedBaseUrl$currentPath/"

                val response = client.request(fullUrl) {
                    method = HttpMethod("MKCOL")
                }

                val isSuccess = response.status == HttpStatusCode.Created ||
                        response.status == HttpStatusCode.MethodNotAllowed

                if (!isSuccess) return false
            }
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return false
        }
    }

    /**
     * 上传本地文件 (PUT)
     */
    suspend fun uploadFile(localPath: Path, remoteFileName: String): Boolean {
        if (!FileSystem.SYSTEM.exists(localPath)) return false

        return uploadBytes(FileSystem.SYSTEM.read(localPath) { readByteArray() }, remoteFileName)
    }

    suspend fun uploadBytes(bytes: ByteArray, remoteFileName: String): Boolean {
        val rootPrefix = config.getCleanRootPath()
        val fileRelativeDir = remoteFileName.substringBeforeLast('/', "")

        val fullRelativeDirChain = if (fileRelativeDir.isEmpty()) {
            rootPrefix.trim('/')
        } else {
            "${rootPrefix.trim('/')}/${fileRelativeDir.trim('/')}"
        }

        if (!ensureRemoteDirChainExists(fullRelativeDirChain)) return false

        return try {
            val fullUrl = buildFullUrl(remoteFileName)
            val response = client.put(fullUrl) {
                setBody(bytes)
            }
            response.status.isSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 下载远端文件 (GET)
     */
    suspend fun downloadFile(remoteFileName: String, targetLocalPath: Path): Boolean {
        val bytes = downloadBytes(remoteFileName) ?: return false
        return runCatching { FileSystem.SYSTEM.write(targetLocalPath) { write(bytes) } }.isSuccess
    }

    suspend fun downloadBytes(remoteFileName: String): ByteArray? = try {
        val response = client.get(buildFullUrl(remoteFileName))
        if (response.status.isSuccess()) response.body<ByteArray>() else null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    fun close() = client.close()
}
// 新备份按内容寻址，所有模块写入并回读成功后才替换 meta.json。旧清单仍使用固定路径。
fun backupDigest(bytes: ByteArray): String = bytes.toByteString().sha256().hex()

fun backupModulePath(key: String, digest: String?): String {
    require(key == "course" || key == "style") { "未知备份模块" }
    if (digest == null) return "Backup/$key.cbor"
    require(digest.matches(Regex("[0-9a-f]{64}"))) { "备份校验值无效" }
    return "Backup/$key-$digest.cbor"
}

suspend fun WebDavClient.readModule(key: String, digest: String?): ByteArray {
    val bytes = downloadBytes(backupModulePath(key, digest))
    require(bytes != null && bytes.isNotEmpty() && (digest == null || backupDigest(bytes) == digest)) {
        "备份模块缺失或损坏：$key"
    }
    return bytes
}

suspend fun WebDavClient.publishBackup(payloads: Map<String, ByteArray>, manifest: String): Boolean =
    publishModules(payloads, manifest, ::uploadBytes, ::downloadBytes)

internal suspend fun publishModules(
    payloads: Map<String, ByteArray>,
    manifest: String,
    upload: suspend (ByteArray, String) -> Boolean,
    download: suspend (String) -> ByteArray?,
): Boolean {
    if (payloads.isEmpty()) return false
    for ((key, bytes) in payloads) {
        val path = backupModulePath(key, backupDigest(bytes))
        if (bytes.isEmpty() || !upload(bytes, path) || !bytes.contentEquals(download(path))) return false
    }
    return upload(manifest.encodeToByteArray(), "Backup/meta.json")
}
