package com.wild0408.nanxinshiguang.ui.service

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Share
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.data.bulletin.BulletinAttachment
import java.io.File

data class AttachmentPreview(
    val attachment: BulletinAttachment,
    val file: File?,
)

@Composable
fun AttachmentPreviewSheet(
    preview: AttachmentPreview,
    onDismiss: () -> Unit,
    onOpenExternal: (File) -> Unit,
    onShare: (File) -> Unit,
) {
    BlurBottomSheet(
        show = true,
        title = "附件预览",
        dimBackground = false,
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
    ) {
        val backdrop = LocalSheetContentBackdrop.current
        val material = LocalSheetTopBarMaterial.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight() else Modifier)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (preview.file != null && backdrop != null) {
                    IconButton(
                        onClick = { onShare(preview.file) },
                        backdrop = backdrop,
                        icon = NexioIcons.Share,
                        contentDescription = "分享附件",
                        backdropAlpha = material.backdropAlpha,
                        shadowAlpha = material.shadowAlpha,
                    )
                }
            }
            AnimatedContent(
                targetState = preview.file,
                transitionSpec = { fadeIn(androidx.compose.animation.core.tween(220)) togetherWith fadeOut(androidx.compose.animation.core.tween(140)) },
                label = "attachment_preview_content",
            ) { file ->
                if (file == null) {
                    Box(modifier = Modifier.fillMaxWidth().heightIn(min = 280.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            NexioText(text = "正在加载附件", fontSize = 15.sp)
                            Spacer(Modifier.height(8.dp))
                            NexioText(text = preview.attachment.name, fontSize = 12.sp, color = NexioTheme.colorScheme.onSurfaceVariantSummary)
                        }
                    }
                } else {
                    AttachmentLoadedContent(preview.attachment, file, { onOpenExternal(file) })
                }
            }
        }
    }
}

@Composable
private fun AttachmentLoadedContent(attachment: BulletinAttachment, file: File, onOpenExternal: () -> Unit) {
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
        else -> Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NexioText(text = attachment.name, fontSize = 15.sp)
            NexioText(text = "该格式使用系统应用打开", fontSize = 12.sp, color = NexioTheme.colorScheme.onSurfaceVariantSummary)
            NexioText(text = "点击下方按钮打开附件", fontSize = 12.sp, color = NexioTheme.colorScheme.primary, modifier = Modifier.padding(12.dp))
            androidx.compose.foundation.layout.Box(modifier = Modifier.padding(8.dp)) { NexioText(text = "打开附件", modifier = Modifier.padding(8.dp)) }
        }
    }
}
