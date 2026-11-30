package com.wild0408.nanxinshiguang.ui.service

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Share
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.data.bulletin.BulletinAttachment
import java.io.File

data class AttachmentPreview(
    val attachment: BulletinAttachment,
    val file: File?,
)

/**
 * 附件预览弹窗。
 *
 * 严格对齐 LibraryScreen / AddEditCourseScreen 的官方用法：
 * - `LocalSheetContentBackdrop` 仅可在 `startAction` / `endAction`（顶栏）内取用；
 *   它记录的是 sheet 内容图层，若在内容体内再用它画玻璃按钮，会形成渲染节点自环，
 *   RenderThread 在 prepareTreeImpl 里无限递归导致 SIGSEGV。
 * - 因此关闭按钮在左上 startAction，分享按钮在右上 endAction，标题由 sheet 自身居中显示。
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
            AnimatedContent(
                targetState = current.file,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                label = "attachment_preview_content",
            ) { file ->
                if (file == null) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(300.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(16.dp))
                            NexioText(
                                text = "正在加载附件",
                                fontSize = 14.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(4.dp))
                            NexioText(
                                text = current.attachment.name,
                                fontSize = 12.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                } else {
                    AttachmentLoadedContent(current.attachment, file) { onOpenExternal(file) }
                }
            }
        }
    }
}

@Composable
private fun AttachmentLoadedContent(
    attachment: BulletinAttachment,
    file: File,
    onOpenExternal: () -> Unit,
) {
    val ext = attachment.extension.lowercase()
    when {
        ext in setOf("txt", "csv", "json", "md") -> NexioText(
            text = runCatching { file.readText() }.getOrDefault("无法读取文件内容"),
            fontSize = 13.sp,
            lineHeight = 20.sp,
            modifier = Modifier.fillMaxWidth().heightIn(min = 280.dp, max = 720.dp),
        )

        ext in setOf("jpg", "jpeg", "png", "gif", "webp") -> AsyncImage(
            model = file,
            contentDescription = attachment.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().heightIn(min = 280.dp, max = 720.dp),
        )

        else -> Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NexioText(text = attachment.name, fontSize = 15.sp)
                NexioText(
                    text = "该格式使用系统应用打开",
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                NexioText(
                    text = "打开附件",
                    fontSize = 13.sp,
                    color = NexioTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = onOpenExternal).padding(12.dp),
                )
            }
        }
    }
}
