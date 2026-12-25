package com.wild0408.nanxinshiguang.feature.bulletin.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinAttachment
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinBlock
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.core.ui.components.CampusTunnelConnectingHintCard
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import org.koin.compose.viewmodel.koinViewModel
import com.wild0408.nanxinshiguang.feature.bulletin.ui.image.BulletinImageFocusOverlay
import com.wild0408.nanxinshiguang.feature.bulletin.ui.image.ImageFocusBounds
import java.io.File
import kotlinx.coroutines.delay

@Composable
fun BulletinDetailScreen(
    item: BulletinItem,
    onBack: () -> Unit,
    viewModel: BulletinDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var previewImageFile by remember { mutableStateOf<File?>(null) }
    var focusedImageFile by remember { mutableStateOf<File?>(null) }
    var focusedImageBounds by remember { mutableStateOf<ImageFocusBounds?>(null) }
    var imageFocusVisible by remember { mutableStateOf(false) }
    var attachmentPreview by remember { mutableStateOf<AttachmentPreview?>(null) }
    val focusBlur by animateDpAsState(
        targetValue = if (imageFocusVisible) 18.dp else 0.dp,
        label = "公告图片背景模糊",
    )

    fun openFocusedImage(file: File, bounds: ImageFocusBounds?) {
        focusedImageFile = file
        focusedImageBounds = bounds
        imageFocusVisible = true
    }

    fun dismissFocusedImage() {
        imageFocusVisible = false
    }

    LaunchedEffect(imageFocusVisible) {
        if (!imageFocusVisible) {
            delay(420)
            focusedImageFile = null
            focusedImageBounds = null
        }
    }

    LaunchedEffect(item.url) {
        previewImageFile = null
        focusedImageFile = null
        focusedImageBounds = null
        imageFocusVisible = false
        viewModel.load(item)
    }

    LaunchedEffect(uiState.downloadError) {
        uiState.downloadError?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearDownloadError()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        DocumentPageScaffold(
            underlayBlur = focusBlur,
            overlayContent = { backdrop ->
                BulletinImageFocusOverlay(
                    file = focusedImageFile,
                    visible = imageFocusVisible,
                    sourceBounds = focusedImageBounds,
                    backdrop = backdrop,
                    onDismiss = ::dismissFocusedImage,
                )
            },
            title = "公告详情",
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = { viewModel.load(item, force = true) },
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = "刷新",
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, scrollBehavior, _ ->
        val detail = uiState.detail
        val displayTitle = detail?.title?.takeIf { it.isNotBlank() } ?: item.title
        val displayPublisher = detail?.publisher?.takeIf { it.isNotBlank() } ?: item.publisher
        val displayDate = detail?.publishDate?.takeIf { it.isNotBlank() } ?: item.publishDate
        val displayCategory = detail?.categoryLabel?.takeIf { it.isNotBlank() } ?: item.categoryLabel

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
                                text = displayTitle,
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
                            val meta = listOfNotNull(
                                displayPublisher.takeIf { it.isNotBlank() },
                                displayDate.takeIf { it.isNotBlank() },
                            ).joinToString(" · ")
                            NexioText(
                                text = meta,
                                fontSize = 12.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ActionChipButton(
                                label = "原网页打开",
                                modifier = Modifier.weight(1f),
                                onClick = { openInBrowser(context, detail?.url ?: item.url) },
                            )
                            ActionChipButton(
                                label = "分享公告",
                                modifier = Modifier.weight(1f),
                                onClick = { shareBulletinLink(context, displayTitle, detail?.url ?: item.url) },
                            )
                        }
                    }
                }
            }

            // 2. 加载中 / 错误 / 校内网受限 / 正文内容
            when {
                uiState.isLoading && detail == null -> {
                    if (vpnState is CampusVpnGateway.State.Connecting) {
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
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(NexioTheme.colorScheme.secondaryContainer),
                                    )
                                }
                            }
                        }
                    }
                }

                uiState.errorMessage != null && detail == null -> {
                    item(key = "detail_error") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                NexioText(
                                    text = uiState.errorMessage ?: "加载失败",
                                    fontSize = 14.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                NexioTextButton(
                                    text = "重新加载",
                                    onClick = { viewModel.load(item, force = true) },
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
                                    onClick = { openInBrowser(context, detail.url) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                detail != null -> {
                    if (detail.hasComplexTable) {
                        item(key = "table_hint") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { openInBrowser(context, detail.url) }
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

                                                is BulletinBlock.EmbeddedPage -> {
                                                    AndroidView(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 360.dp, max = 900.dp)
                                                            .clip(ContinuousRoundedRectangle(12.dp)),
                                                        factory = { ctx ->
                                                            WebView(ctx).apply {
                                                                settings.javaScriptEnabled = true
                                                                settings.domStorageEnabled = true
                                                                settings.loadsImagesAutomatically = true
                                                                webViewClient = WebViewClient()
                                                                loadUrl(block.url)
                                                            }
                                                        },
                                                        update = { webView ->
                                                            if (webView.url != block.url) webView.loadUrl(block.url)
                                                        },
                                                    )
                                                }

                                                is BulletinBlock.Image -> {
                                                    val localFile = uiState.imageFiles[block.url]
                                                    val failed = block.url in uiState.failedImageUrls
                                                    when {
                                                        localFile != null -> {
                                                            var imageBounds by remember(block.url) {
                                                                mutableStateOf<ImageFocusBounds?>(null)
                                                            }
                                                            val isFocusedSource =
                                                                imageFocusVisible && focusedImageFile == localFile
                                                            AsyncImage(
                                                                model = localFile,
                                                                contentDescription = block.alt.ifBlank { "公告图片" },
                                                                contentScale = ContentScale.FillWidth,
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clip(ContinuousRoundedRectangle(12.dp))
                                                                    .background(NexioTheme.colorScheme.secondaryContainer)
                                                                    .onGloballyPositioned { coordinates ->
                                                                        val position = coordinates.positionInRoot()
                                                                        imageBounds = ImageFocusBounds(
                                                                            left = position.x,
                                                                            top = position.y,
                                                                            width = coordinates.size.width.toFloat(),
                                                                            height = coordinates.size.height.toFloat(),
                                                                        )
                                                                    }
                                                                    .alpha(if (isFocusedSource) 0f else 1f)
                                                                    .combinedClickable(
                                                                        onClick = { previewImageFile = localFile },
                                                                        onLongClick = {
                                                                            previewImageFile = null
                                                                            openFocusedImage(localFile, imageBounds)
                                                                        },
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
                                                                    .clickable { openInBrowser(context, detail.url) }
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
                                            val isDownloading = uiState.downloadingUrl == attachment.url
                                            AttachmentRow(
                                                attachment = attachment,
                                                isDownloading = isDownloading,
                                                onOpen = {
                                                    attachmentPreview = AttachmentPreview(attachment, null)
                                                    viewModel.downloadAttachment(attachment) { file ->
                                                        attachmentPreview = AttachmentPreview(attachment, file)
                                                    }
                                                },
                                                onShare = {
                                                    viewModel.downloadAttachment(attachment) { file ->
                                                        shareLocalAttachment(context, file, attachment.name)
                                                    }
                                                },
                                            )
                                            if (index < detail.attachments.lastIndex) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp)
                                                        .height(0.5.dp)
                                                        .background(
                                                            NexioTheme.colorScheme.outline.copy(alpha = 0.2f),
                                                        ),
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

    // 与其他页面（LibraryScreen / BulletinScreen）一致：弹窗置于 DocumentPageScaffold 之外的页面根作用域，
    // 使用根层 backdrop 采样，不与页面自身 layerBackdrop 形成采样环。
    AttachmentPreviewSheet(
        preview = attachmentPreview,
        onDismiss = { attachmentPreview = null },
        onOpenExternal = { file ->
            val ext = attachmentPreview?.attachment?.extension.orEmpty()
            openLocalAttachment(context, file, ext)
        },
        onShare = { file ->
            val title = attachmentPreview?.attachment?.name.orEmpty()
            shareLocalAttachment(context, file, title)
        },
    )

    previewImageFile?.let { imgFile ->
        Dialog(
            onDismissRequest = { previewImageFile = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { previewImageFile = null }
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = imgFile,
                    contentDescription = "公告大图",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    }
}

@Composable
private fun ActionChipButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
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
private fun AttachmentRow(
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
                text = attachment.extension.uppercase().take(4),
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
                .clip(RoundedCornerShape(8.dp))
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

private fun openInBrowser(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "未找到可用的浏览器应用", Toast.LENGTH_SHORT).show()
    }
}

private fun shareBulletinLink(context: Context, title: String, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, "$title\n$url")
    }
    context.startActivity(Intent.createChooser(intent, "分享公告"))
}

private fun openLocalAttachment(context: Context, file: File, ext: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase()) ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "打开附件"))
    }.onFailure {
        Toast.makeText(context, "未找到可打开该附件的应用", Toast.LENGTH_SHORT).show()
    }
}

private fun shareLocalAttachment(context: Context, file: File, title: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享附件"))
    }.onFailure {
        Toast.makeText(context, "分享附件失败", Toast.LENGTH_SHORT).show()
    }
}
