package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinAttachment
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinBlock
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinDetail
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinPublicClient
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinDetailActions
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinDetailContent
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinDetailScreenState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * 共享信息公告详情页（Live 接线层）：对齐 Android `BulletinDetailViewModel`：
 * - 通过 [SharedBulletinRepository] 持久化已读、图片/附件磁盘缓存与并发限流；
 * - 切换公告时重置详情与图片状态；
 * - 附件先下载到本地磁盘缓存，再调用系统应用内预览（QuickLook）或系统分享，失败时回退原网页。
 */
@Composable
fun LiveBulletinDetail(
    services: CampusServices,
    item: BulletinItem,
    onBack: () -> Unit,
) {
    val vpnState by services.vpnState.collectAsState()
    val repo = services.runtime.bulletinRepository
    key(item.url) {
        LiveBulletinDetailStateful(
            headerItem = item,
            onBack = onBack,
            isVpnConnecting = vpnState is CampusVpnGateway.State.Connecting,
            fetchDetail = { repo.fetchDetail(item) },
            loadImageBytes = { imageUrl -> repo.loadImageBytes(imageUrl) },
            loadAttachmentBytes = { attachment -> repo.loadAttachmentBytes(attachment) },
        )
    }
}

/**
 * 按 URL 打开公告详情的通用入口（适用于通知点击、深链等无列表条目场景）。
 * 缺省元信息（标题 / 发布单位 / 日期 / 分类）会在详情页解析时从 HTML 自动补齐。
 */
@Composable
fun LiveBulletinDetail(
    client: BulletinPublicClient,
    url: String,
    onBack: () -> Unit,
    item: BulletinItem? = null,
    fallbackTitle: String = item?.title.orEmpty(),
    fallbackPublisher: String = item?.publisher.orEmpty(),
    fallbackDate: String = item?.publishDate.orEmpty(),
    fallbackCategory: String = item?.categoryLabel.orEmpty(),
    isVpnConnecting: Boolean = false,
) {
    val headerItem = remember(item, url, fallbackTitle, fallbackPublisher, fallbackDate, fallbackCategory) {
        item ?: BulletinItem(
            id = url,
            title = fallbackTitle,
            url = url,
            categoryLabel = fallbackCategory,
            publisher = fallbackPublisher,
            publishDate = fallbackDate,
        )
    }
    key(url) {
        LiveBulletinDetailStateful(
            headerItem = headerItem,
            onBack = onBack,
            isVpnConnecting = isVpnConnecting,
            fetchDetail = {
                client.fetchDetail(
                    url = url,
                    fallbackTitle = fallbackTitle,
                    fallbackPublisher = fallbackPublisher,
                    fallbackDate = fallbackDate,
                    fallbackCategory = fallbackCategory,
                )
            },
            loadImageBytes = { imageUrl ->
                client.fetchImageBytes(imageUrl)
                    ?: throw IllegalStateException("图片加载失败")
            },
            loadAttachmentBytes = { attachment -> client.downloadAttachmentBytes(attachment) },
        )
    }
}

@Composable
private fun LiveBulletinDetailStateful(
    headerItem: BulletinItem,
    onBack: () -> Unit,
    isVpnConnecting: Boolean,
    fetchDetail: suspend () -> BulletinDetail,
    loadImageBytes: suspend (String) -> ByteArray,
    loadAttachmentBytes: suspend (BulletinAttachment) -> ByteArray,
) {
    val host = LocalPlatformUiHost.current
    val scope = rememberCoroutineScope()
    val keyUrl = headerItem.url
    var state by remember(keyUrl) {
        mutableStateOf(BulletinDetailScreenState(isLoading = true))
    }
    var retry by remember(keyUrl) { mutableIntStateOf(0) }
    val images = remember(keyUrl) { mutableStateMapOf<String, ImageBitmap>() }
    val imageBytes = remember(keyUrl) { mutableStateMapOf<String, ByteArray>() }
    var failedImageUrls by remember(keyUrl) { mutableStateOf(emptySet<String>()) }
    val imageSemaphore = remember(keyUrl) { Semaphore(MAX_CONCURRENT_IMAGE_DECODES) }

    suspend fun loadImageSafe(imageUrl: String): ByteArray? = try {
        loadImageBytes(imageUrl)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }

    suspend fun prefetchImages(detail: BulletinDetail) {
        val imageUrls = detail.blocks
            .filterIsInstance<BulletinBlock.Image>()
            .map { it.url }
            .distinct()
        coroutineScope {
            imageUrls.forEach { imageUrl ->
                if (imageUrl in images) return@forEach
                launch {
                    imageSemaphore.withPermit {
                        val rawBytes = loadImageSafe(imageUrl)
                        val bitmap = rawBytes?.let { raw ->
                            try {
                                withContext(Dispatchers.Default) { decodeImageBitmap(raw) }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                        }
                        if (bitmap != null) {
                            imageBytes[imageUrl] = rawBytes
                            images[imageUrl] = bitmap
                            if (imageUrl in failedImageUrls) failedImageUrls = failedImageUrls - imageUrl
                        } else {
                            failedImageUrls = failedImageUrls + imageUrl
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(keyUrl, retry) {
        state = state.copy(isLoading = true, errorMessage = null)
        request { fetchDetail() }
            .onSuccess { detail ->
                state = state.copy(isLoading = false, detail = detail, errorMessage = null)
                prefetchImages(detail)
            }
            .onFailure { error ->
                AppLog.w("LiveBulletinDetail", "load failed: ${error::class.simpleName}: ${error.message}")
                state = state.copy(
                    isLoading = false,
                    errorMessage = friendlyErrorMessage(error, "公告详情加载失败"),
                )
            }
    }

    fun downloadAttachment(
        attachment: BulletinAttachment,
        after: suspend (ByteArray) -> Unit,
    ) {
        if (state.downloadingAttachmentUrl != null) return
        state = state.copy(downloadingAttachmentUrl = attachment.url)
        scope.launch {
            val result = request { loadAttachmentBytes(attachment) }
            state = state.copy(downloadingAttachmentUrl = null)
            result
                .onSuccess { bytes -> after(bytes) }
                .onFailure { error ->
                    ToastManager.show(friendlyErrorMessage(error, "附件下载失败"))
                }
        }
    }

    fun openAttachment(attachment: BulletinAttachment, bytes: ByteArray) {
        val fileName = buildAttachmentFileName(attachment)
        val mimeType = mimeTypeForExtension(attachment.extension)
        val started = host.previewFileBytes(fileName, bytes, mimeType) { ok ->
            if (!ok) ToastManager.show("未找到可打开该附件的应用")
        }
        if (!started) host.openUrl(attachment.url)
    }

    fun shareAttachment(attachment: BulletinAttachment, bytes: ByteArray) {
        val fileName = buildAttachmentFileName(attachment)
        val started = host.saveFileBytes(fileName, bytes) { ok ->
            ToastManager.show(if (ok) "附件已分享" else "分享已取消或失败")
        }
        if (!started) host.shareText("${attachment.name}\n${attachment.url}", attachment.name)
    }

    BulletinDetailContent(
        uiState = state,
        item = headerItem,
        images = images,
        imageBytes = imageBytes,
        failedImageUrls = failedImageUrls,
        isVpnConnecting = isVpnConnecting,
        actions = BulletinDetailActions(
            onBack = onBack,
            onRefresh = { retry++ },
            onOpenUrl = { link -> if (link.isNotBlank()) host.openUrl(link) },
            onShareArticle = { title, link ->
                if (link.isNotBlank()) {
                    val shareTitle = title.ifBlank { headerItem.title.ifBlank { "信息公告" } }
                    host.shareText("$shareTitle\n$link", shareTitle)
                }
            },
            onOpenAttachment = { attachment ->
                downloadAttachment(attachment) { bytes -> openAttachment(attachment, bytes) }
            },
            onShareAttachment = { attachment ->
                downloadAttachment(attachment) { bytes -> shareAttachment(attachment, bytes) }
            },
        ),
    )
}

private const val MAX_CONCURRENT_IMAGE_DECODES = 4

private fun buildAttachmentFileName(attachment: BulletinAttachment): String {
    val raw = attachment.name.trim().ifEmpty { "附件文件" }
    val ext = attachment.extension.lowercase().takeIf { it.isNotBlank() && it != "file" }
    return if (ext != null && !raw.endsWith(".$ext", ignoreCase = true)) "$raw.$ext" else raw
}

private fun mimeTypeForExtension(extension: String): String? = when (extension.lowercase()) {
    "pdf" -> "application/pdf"
    "doc" -> "application/msword"
    "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    "xls" -> "application/vnd.ms-excel"
    "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    "ppt" -> "application/vnd.ms-powerpoint"
    "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    "txt" -> "text/plain"
    "csv" -> "text/csv"
    "zip" -> "application/zip"
    "rar" -> "application/x-rar-compressed"
    "7z" -> "application/x-7z-compressed"
    "jpg", "jpeg" -> "image/jpeg"
    "png" -> "image/png"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    "bmp" -> "image/bmp"
    "svg" -> "image/svg+xml"
    else -> null
}
