package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.core.ui.viewmodel.SharedBulletinDetailViewModel
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinAttachment
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinDetail
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinPublicClient
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinDetailActions
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinDetailContent
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinDetailControllerDataSource
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinDetailScreenState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class DecodedBulletinImage(
    val bitmap: ImageBitmap,
    val bytes: ByteArray,
)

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
            isVpnReady = vpnState is CampusVpnGateway.State.Ready,
            fetchDetail = { repo.fetchDetail(it) },
            loadImageBytes = { imageUrl -> repo.loadImageBytes(imageUrl) },
            loadAttachmentBytes = { attachment -> repo.loadAttachmentBytes(attachment) },
        )
    }
}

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
    isVpnReady: Boolean = false,
    fetchDetail: suspend (BulletinItem) -> BulletinDetail,
    loadImageBytes: suspend (String) -> ByteArray,
    loadAttachmentBytes: suspend (BulletinAttachment) -> ByteArray,
) {
    val host = LocalPlatformUiHost.current
    val vm: SharedBulletinDetailViewModel<DecodedBulletinImage, ByteArray> =
        viewModel(key = "bulletin_detail_${headerItem.url}") {
            SharedBulletinDetailViewModel(
                formatError = { err, fallback -> friendlyErrorMessage(err, fallback) },
                dataSource = object : BulletinDetailControllerDataSource<DecodedBulletinImage, ByteArray> {
                    override suspend fun fetchDetail(item: BulletinItem): BulletinDetail = fetchDetail(item)

                    override suspend fun loadImage(imageUrl: String): DecodedBulletinImage {
                        val raw = loadImageBytes(imageUrl)
                        val bitmap = withContext(Dispatchers.Default) { decodeImageBitmap(raw) }
                            ?: throw IllegalStateException("图片解码失败")
                        return DecodedBulletinImage(bitmap = bitmap, bytes = raw)
                    }

                    override suspend fun loadAttachment(attachment: BulletinAttachment): ByteArray =
                        loadAttachmentBytes(attachment)
                },
            )
        }
    val controller = vm.controller
    val detailState by vm.state.collectAsState()

    LaunchedEffect(controller, headerItem.url) {
        controller.load(headerItem)
    }

    LaunchedEffect(isVpnReady, detailState.detail?.isCampusRestricted) {
        if (isVpnReady && detailState.detail?.isCampusRestricted == true && !detailState.isLoading) {
            controller.load(headerItem, force = true)
        }
    }

    val images = remember(detailState.images) { detailState.images.mapValues { it.value.bitmap } }
    val imageBytes = remember(detailState.images) { detailState.images.mapValues { it.value.bytes } }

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
        uiState = BulletinDetailScreenState(
            isLoading = detailState.isLoading,
            detail = detailState.detail,
            errorMessage = detailState.errorMessage,
            downloadingAttachmentUrl = detailState.downloadingUrl,
        ),
        item = headerItem,
        images = images,
        imageBytes = imageBytes,
        failedImageUrls = detailState.failedImageUrls,
        isVpnConnecting = isVpnConnecting,
        actions = BulletinDetailActions(
            onBack = onBack,
            onRefresh = { controller.load(headerItem, force = true) },
            onOpenUrl = { link -> if (link.isNotBlank()) host.openUrl(link) },
            onShareArticle = { title, link ->
                if (link.isNotBlank()) {
                    val shareTitle = title.ifBlank { headerItem.title.ifBlank { "信息公告" } }
                    host.shareText("$shareTitle\n$link", shareTitle)
                }
            },
            onOpenAttachment = { attachment ->
                controller.downloadAttachment(
                    attachment = attachment,
                    onError = { ToastManager.show(it) },
                    onDownloaded = { bytes -> openAttachment(attachment, bytes) },
                )
            },
            onShareAttachment = { attachment ->
                controller.downloadAttachment(
                    attachment = attachment,
                    onError = { ToastManager.show(it) },
                    onDownloaded = { bytes -> shareAttachment(attachment, bytes) },
                )
            },
        ),
    )
}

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
