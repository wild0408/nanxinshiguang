package com.wild0408.nanxinshiguang.ui.service

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Share
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.data.bulletin.BulletinAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class AttachmentPreview(
    val attachment: BulletinAttachment,
    val file: File?,
)

/** 弹窗内容体的三种状态：等待下载 / 解析中 / 就绪。 */
private sealed interface PreviewStage {
    data object Downloading : PreviewStage

    data object Parsing : PreviewStage

    data class Ready(val content: AttachmentContent) : PreviewStage
}

/**
 * 附件预览弹窗。
 *
 * 严格对齐 LibraryScreen / AddEditCourseScreen 的官方用法：
 * - `LocalSheetContentBackdrop` 只在 `startAction` / `endAction`（顶栏）内取用。
 *   若在内容体里读取它去画玻璃按钮，会采样到内容自身图层形成渲染节点自环，
 *   RenderThread 在 prepareTreeImpl 中无限递归导致 SIGSEGV。
 * - 关闭按钮位于左上 startAction，分享按钮位于右上 endAction，标题由弹窗自身居中显示。
 */
@Composable
fun AttachmentPreviewSheet(
    preview: AttachmentPreview?,
    onDismiss: () -> Unit,
    onOpenExternal: (File) -> Unit,
    onShare: (File) -> Unit,
) {
    BlurBottomSheet(
        show = preview != null,
        title = "附件预览",
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = "关闭附件预览",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
        endAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            val file = preview?.file
            if (backdrop != null) {
                IconButton(
                    onClick = { file?.let(onShare) },
                    backdrop = backdrop,
                    icon = NexioIcons.Share,
                    contentDescription = "分享附件",
                    enabled = file != null,
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
        },
    ) {
        val current = preview ?: return@BlurBottomSheet
        val attachment = current.attachment
        val file = current.file
        val stage by produceState<PreviewStage>(
            initialValue = PreviewStage.Downloading,
            key1 = file,
        ) {
            val target = file
            if (target == null) {
                value = PreviewStage.Downloading
                return@produceState
            }
            value = PreviewStage.Parsing
            val content = withContext(Dispatchers.IO) {
                AttachmentContentLoader.load(target, attachment.extension)
            }
            value = PreviewStage.Ready(content)
        }

        val scrollState = rememberScrollState()
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .overScrollVertical()
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))
            AttachmentNameRow(attachment)
            AnimatedContent(
                targetState = stage,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                label = "attachment_preview_content",
            ) { state ->
                when (state) {
                    PreviewStage.Downloading -> LoadingBox(
                        title = "正在下载附件",
                        subtitle = attachment.name,
                    )

                    PreviewStage.Parsing -> LoadingBox(
                        title = "正在解析附件",
                        subtitle = attachment.name,
                    )

                    is PreviewStage.Ready -> {
                        AttachmentContentView(state.content) { file?.let(onOpenExternal) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentNameRow(attachment: BulletinAttachment) {
    val ext = attachment.extension.uppercase()
    NexioText(
        text = attachment.name,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = NexioTheme.colorScheme.onSurface,
    )
    if (ext.isNotBlank() && ext != "FILE") {
        NexioText(
            text = "$ext 附件",
            fontSize = 11.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun LoadingBox(title: String, subtitle: String) {
    Box(
        modifier = Modifier.fillMaxWidth().heightIn(min = 260.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            NexioText(text = title, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            NexioText(
                text = subtitle,
                fontSize = 12.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
