package com.wild0408.nanxinshiguang.feature.bulletin.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.CampusTunnelConnectingHintCard
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.PlatformEmbeddedWebView
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinAttachment
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinBlock
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import kotlinx.coroutines.delay

/**
 * 共享信息公告详情页（iOS / 桌面 / 鸿蒙宿主共用），布局与交互对齐 Android `BulletinDetailScreen`：
 * - 顶部 `DocumentPageScaffold` 返回 / 标题 / 刷新；
 * - 标题与元信息卡（可长按选择复制）、原网页打开、分享公告；
 * - 加载骨架 / 错误重试 / 校内网受限提示 / 复杂表格提示；
 * - 正文 blocks（标题 / 段落 / 网络图片 / 内嵌页）与附件卡片列表；
 * - 图片加载完成后点击全屏查看大图，长按进入聚焦预览（弹簧过渡、背景模糊、保存图片），失败时点击回到原网页；
 * - 正文底部附官方来源说明。
 */
@Composable
fun BulletinDetailContent(
    uiState: BulletinDetailScreenState,
    actions: BulletinDetailActions,
    item: BulletinItem? = null,
    images: Map<String, ImageBitmap> = emptyMap(),
    imageBytes: Map<String, ByteArray> = emptyMap(),
    failedImageUrls: Set<String> = emptySet(),
    isVpnConnecting: Boolean = false,
    onSaveImageBytes: ((fileName: String, bytes: ByteArray, onResult: (Boolean) -> Unit) -> Unit)? = null,
) {
    val detail = uiState.detail
    val platformHost = LocalPlatformUiHost.current
    var previewImageUrl by remember(item?.url, detail?.url) { mutableStateOf<String?>(null) }
    var focusedImageUrl by remember(item?.url, detail?.url) { mutableStateOf<String?>(null) }
    var focusedImageBounds by remember(item?.url, detail?.url) { mutableStateOf<ImageFocusBounds?>(null) }
    var imageFocusVisible by remember(item?.url, detail?.url) { mutableStateOf(false) }
    val focusBlur by animateDpAsState(
        targetValue = if (imageFocusVisible) 18.dp else 0.dp,
        label = "公告图片背景模糊",
    )
    val displayTitle = detail?.title?.takeIf { it.isNotBlank() } ?: item?.title.orEmpty()
    val displayPublisher = detail?.publisher?.takeIf { it.isNotBlank() } ?: item?.publisher.orEmpty()
    val displayDate = detail?.publishDate?.takeIf { it.isNotBlank() } ?: item?.publishDate.orEmpty()
    val displayCategory = detail?.categoryLabel?.takeIf { it.isNotBlank() } ?: item?.categoryLabel.orEmpty()
    val displayUrl = detail?.url?.takeIf { it.isNotBlank() } ?: item?.url.orEmpty()

    LaunchedEffect(imageFocusVisible) {
        if (!imageFocusVisible) {
            delay(420)
            focusedImageUrl = null
            focusedImageBounds = null
        }
    }

    DocumentPageScaffold(
        title = "公告详情",
        onBack = actions.onBack,
        underlayBlur = focusBlur,
        overlayContent = { backdrop ->
            val simplePreviewUrl = previewImageUrl
            if (simplePreviewUrl != null && images[simplePreviewUrl] != null) {
                BulletinImagePreviewOverlay(
                    image = images[simplePreviewUrl],
                    onDismiss = { previewImageUrl = null },
                )
            } else {
                val currentUrl = focusedImageUrl
                val currentBytes = currentUrl?.let { imageBytes[it] }
                BulletinImageFocusOverlay(
                    image = currentUrl?.let { images[it] },
                    imageKey = currentUrl,
                    visible = imageFocusVisible,
                    sourceBounds = focusedImageBounds,
                    backdrop = backdrop,
                    canSave = currentUrl != null &&
                        currentBytes != null &&
                        (onSaveImageBytes != null || platformHost.capabilities.supportsImageSave),
                    onSave = { onResult ->
                        val url = currentUrl
                        val bytes = currentBytes
                        if (url == null || bytes == null) {
                            onResult(false)
                        } else {
                            val fileName = bulletinImageExportFileName(
                                url = url,
                                bytes = bytes,
                                timestamp = currentTimeMillis(),
                            )
                            if (onSaveImageBytes != null) {
                                onSaveImageBytes(fileName, bytes, onResult)
                            } else {
                                val started = platformHost.saveFileBytes(fileName, bytes) { ok ->
                                    onResult(ok)
                                }
                                if (!started) onResult(false)
                            }
                        }
                    },
                    onDismiss = { imageFocusVisible = false },
                )
            }
        },
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = actions.onRefresh,
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = "刷新",
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, scrollBehavior, _ ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = paddingValues.calculateTopPadding() + 8.dp,
                bottom = paddingValues.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. 头部标题与元信息卡片
            item(key = "detail_header") {
                val primary = NexioTheme.colorScheme.primary
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SelectionContainer {
                            NexioText(
                                text = displayTitle.ifBlank { "信息公告" },
                                fontSize = 18.sp,
                                lineHeight = 26.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (displayCategory.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(ContinuousRoundedRectangle(6.dp))
                                        .background(primary.copy(alpha = 0.12f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    NexioText(
                                        text = displayCategory,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = primary,
                                    )
                                }
                            }
                            val meta = listOf(displayPublisher, displayDate)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (meta.isNotBlank()) {
                                NexioText(
                                    text = meta,
                                    fontSize = 12.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BulletinActionChipButton(
                                label = "原网页打开",
                                modifier = Modifier.weight(1f),
                                onClick = { if (displayUrl.isNotBlank()) actions.onOpenUrl(displayUrl) },
                            )
                            BulletinActionChipButton(
                                label = "分享公告",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (displayUrl.isNotBlank()) {
                                        actions.onShareArticle(displayTitle.ifBlank { "信息公告" }, displayUrl)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // 2. 加载中 / 错误 / 校内网受限 / 正文内容
            when {
                uiState.isLoading && detail == null -> {
                    if (isVpnConnecting) {
                        item(key = "detail_vpn_connecting") {
                            CampusTunnelConnectingHintCard()
                        }
                    }
                    item(key = "detail_loading") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                repeat(5) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(if (idx == 4) 0.6f else 1f)
                                            .height(14.dp)
                                            .clip(ContinuousRoundedRectangle(6.dp))
                                            .background(NexioTheme.colorScheme.secondaryContainer),
                                    )
                                }
                            }
                        }
                    }
                }

                uiState.errorMessage != null && detail == null -> {
                    item(key = "detail_error") {
                        // 对齐 Android BulletinDetailScreen：仅展示简短错误与重新加载按钮。
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                NexioText(
                                    text = uiState.errorMessage.ifBlank { "公告详情加载失败" },
                                    fontSize = 14.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                NexioTextButton(
                                    text = "重新加载",
                                    onClick = actions.onRefresh,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                detail?.isCampusRestricted == true -> {
                    item(key = "detail_restricted") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NexioText(
                                    text = "该公告仅限校内网 / VPN 访问",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = "当前网络环境无法直接获取正文内容。连接校园网或 VPN 后可刷新查看，或直接点击下方按钮在浏览器中打开原网页。",
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                NexioTextButton(
                                    text = "在浏览器中打开",
                                    onClick = { if (detail.url.isNotBlank()) actions.onOpenUrl(detail.url) },
                                    primary = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                detail != null -> {
                    if (detail.hasComplexTable) {
                        item(key = "detail_table_hint") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { if (displayUrl.isNotBlank()) actions.onOpenUrl(displayUrl) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    NexioText(
                                        text = "正文包含表格，若排版较宽可查看原网页",
                                        fontSize = 12.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    NexioText(
                                        text = "原网页",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    if (detail.blocks.isNotEmpty()) {
                        item(key = "detail_body") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                SelectionContainer {
                                    Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    detail.blocks.forEach { block ->
                                        when (block) {
                                            is BulletinBlock.Heading -> {
                                                NexioText(
                                                    text = block.text,
                                                    fontSize = if (block.level <= 2) 16.sp else 15.sp,
                                                    lineHeight = 23.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = NexioTheme.colorScheme.onSurface,
                                                )
                                            }

                                            is BulletinBlock.Paragraph -> {
                                                NexioText(
                                                    text = block.text,
                                                    fontSize = 14.sp,
                                                    lineHeight = 23.sp,
                                                    color = NexioTheme.colorScheme.onSurface,
                                                )
                                            }

                                            is BulletinBlock.EmbeddedPage -> BulletinEmbeddedPageCard(
                                                url = block.url,
                                                onOpen = { if (block.url.isNotBlank()) actions.onOpenUrl(block.url) },
                                            )

                                            is BulletinBlock.Image -> BulletinBodyImage(
                                                block = block,
                                                bitmap = images[block.url],
                                                failed = block.url in failedImageUrls,
                                                focused = focusedImageUrl == block.url,
                                                onPreview = {
                                                    previewImageUrl = block.url
                                                },
                                                onLongPress = { bounds ->
                                                    previewImageUrl = null
                                                    focusedImageUrl = block.url
                                                    focusedImageBounds = bounds
                                                    imageFocusVisible = true
                                                },
                                                onOpenOriginal = { if (displayUrl.isNotBlank()) actions.onOpenUrl(displayUrl) },
                                            )
                                        }
                                    }
                                }
                                }
                            }
                        }
                    }

                    if (detail.attachments.isNotEmpty()) {
                        item(key = "detail_attachments") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmallTitle(text = "相关附件（${detail.attachments.size}）")
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        detail.attachments.forEachIndexed { index, attachment ->
                                            BulletinAttachmentRow(
                                                attachment = attachment,
                                                isDownloading = uiState.downloadingAttachmentUrl == attachment.url,
                                                onOpen = { actions.onOpenAttachment(attachment) },
                                                onShare = { actions.onShareAttachment(attachment) },
                                            )
                                            if (index < detail.attachments.lastIndex) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp)
                                                        .height(0.5.dp)
                                                        .background(NexioTheme.colorScheme.outline.copy(alpha = 0.2f)),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                }
            }
        }
    }
}

@Composable
private fun BulletinActionChipButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(ContinuousRoundedRectangle(10.dp))
            .background(NexioTheme.colorScheme.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun BulletinBodyImage(
    block: BulletinBlock.Image,
    bitmap: ImageBitmap?,
    failed: Boolean,
    focused: Boolean,
    onPreview: () -> Unit,
    onLongPress: (ImageFocusBounds?) -> Unit,
    onOpenOriginal: () -> Unit,
) {
    var bounds by remember(block.url) { mutableStateOf<ImageFocusBounds?>(null) }
    when {
        bitmap != null -> {
            Image(
                bitmap = bitmap,
                contentDescription = block.alt.ifBlank { "公告图片" },
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ContinuousRoundedRectangle(12.dp))
                    .background(NexioTheme.colorScheme.secondaryContainer)
                    .onGloballyPositioned { coordinates ->
                        val position = coordinates.positionInRoot()
                        bounds = ImageFocusBounds(
                            left = position.x,
                            top = position.y,
                            width = coordinates.size.width.toFloat(),
                            height = coordinates.size.height.toFloat(),
                        )
                    }
                    .alpha(if (focused) 0f else 1f)
                    .combinedClickable(
                        onClick = { onPreview() },
                        onLongClick = { onLongPress(bounds) },
                        onLongClickLabel = "聚焦图片并保存",
                    ),
            )
        }

        failed -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ContinuousRoundedRectangle(12.dp))
                    .background(NexioTheme.colorScheme.secondaryContainer)
                    .clickable(onClick = onOpenOriginal)
                    .padding(vertical = 18.dp, horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = "图片加载失败，点击查看原网页",
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }

        else -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(ContinuousRoundedRectangle(12.dp))
                    .background(NexioTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = "图片加载中...",
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun BulletinEmbeddedPageCard(
    url: String,
    onOpen: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(12.dp))
            .background(NexioTheme.colorScheme.secondaryContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NexioText(
                    text = "内嵌页面",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = url,
                    fontSize = 11.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NexioText(
                text = "浏览器打开",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.primary,
            )
        }
        PlatformEmbeddedWebView(
            url = url,
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
        )
    }
}

@Composable
private fun BulletinAttachmentRow(
    attachment: BulletinAttachment,
    isDownloading: Boolean,
    onOpen: () -> Unit,
    onShare: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isDownloading, onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .clip(ContinuousRoundedRectangle(8.dp))
                .background(primary.copy(alpha = 0.12f))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = attachment.extension.uppercase().take(4).ifBlank { "FILE" },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = primary,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            NexioText(
                text = attachment.name,
                fontSize = 14.sp,
                color = NexioTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            NexioText(
                text = if (isDownloading) "正在下载..." else "点击查看",
                fontSize = 11.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Box(
            modifier = Modifier
                .clip(ContinuousRoundedRectangle(8.dp))
                .background(NexioTheme.colorScheme.secondaryContainer)
                .clickable(enabled = !isDownloading, onClick = onShare)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            NexioText(
                text = "分享",
                fontSize = 12.sp,
                color = NexioTheme.colorScheme.onSurface,
            )
        }
    }
}
