package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinBlock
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
 * 共享信息公告详情页（Live 接线层）：从 [CampusServices] 或 [BulletinPublicClient] 拉取详情、
 * 预取并解码正文图片，再交由纯 UI 的 [BulletinDetailContent] 渲染。
 */
@Composable
fun LiveBulletinDetail(
    services: CampusServices,
    item: BulletinItem,
    onBack: () -> Unit,
) {
    val vpnState by services.vpnState.collectAsState()
    LaunchedEffect(services, item.id) { services.markRead(item.id) }
    LiveBulletinDetail(
        client = services.runtime.bulletinClient,
        url = item.url,
        onBack = onBack,
        item = item,
        isVpnConnecting = vpnState is CampusVpnGateway.State.Connecting,
    )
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
    val host = LocalPlatformUiHost.current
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
    var state by remember(client, url) {
        mutableStateOf(BulletinDetailScreenState(isLoading = true))
    }
    var retry by remember(client, url) { mutableIntStateOf(0) }
    val images = remember(client, url) { mutableStateMapOf<String, ImageBitmap>() }
    val imageBytes = remember(client, url) { mutableStateMapOf<String, ByteArray>() }
    var failedImageUrls by remember(client, url) { mutableStateOf(emptySet<String>()) }
    val imageSemaphore = remember(client, url) { Semaphore(4) }

    LaunchedEffect(client, url, retry) {
        state = state.copy(isLoading = true, errorMessage = null)
        failedImageUrls = emptySet()
        request {
            client.fetchDetail(
                url = url,
                fallbackTitle = fallbackTitle,
                fallbackPublisher = fallbackPublisher,
                fallbackDate = fallbackDate,
                fallbackCategory = fallbackCategory,
            )
        }.onSuccess { detail ->
            state = state.copy(isLoading = false, detail = detail, errorMessage = null)
            val imageUrls = detail.blocks
                .filterIsInstance<BulletinBlock.Image>()
                .map { it.url }
                .distinct()
            coroutineScope {
                imageUrls.forEach { imageUrl ->
                    if (imageUrl in images || imageUrl in failedImageUrls) return@forEach
                    launch {
                        imageSemaphore.withPermit {
                            val rawBytes = request { client.fetchImageBytes(imageUrl) }.getOrNull()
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
        }.onFailure { error ->
            AppLog.w("LiveBulletinDetail", "load failed: ${error::class.simpleName}: ${error.message}")
            state = state.copy(
                isLoading = false,
                errorMessage = friendlyErrorMessage(error, "公告详情加载失败"),
            )
        }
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
            onOpenAttachment = { attachment -> if (attachment.url.isNotBlank()) host.openUrl(attachment.url) },
            onShareAttachment = { attachment ->
                if (attachment.url.isNotBlank()) {
                    host.shareText("${attachment.name}\n${attachment.url}", attachment.name)
                }
            },
        ),
    )
}
