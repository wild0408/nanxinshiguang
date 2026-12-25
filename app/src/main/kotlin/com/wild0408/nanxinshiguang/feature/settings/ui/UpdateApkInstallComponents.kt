package com.wild0408.nanxinshiguang.feature.settings.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.settings.data.InstallLaunchResult
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateApkInstaller
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateApkVerifier
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateChannelSpec
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateDownloadState
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateStatus
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import java.io.File
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

/**
 * 复用系统安装器拉起与「安装未知应用」权限授权自动续装逻辑（供全局弹窗与更多选项页共用）。
 */
@Composable
internal fun rememberApkInstallerTrigger(): (String) -> Unit {
    val context: Context = LocalContext.current
    var pendingInstallApkPath by remember { mutableStateOf<String?>(null) }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        val apkPath = pendingInstallApkPath ?: return@rememberLauncherForActivityResult
        pendingInstallApkPath = null
        if (UpdateApkInstaller.canRequestPackageInstalls(context)) {
            when (val res = UpdateApkInstaller.launchApkInstaller(context, File(apkPath))) {
                is InstallLaunchResult.Launched -> Unit
                is InstallLaunchResult.NeedsUnknownSourcesPermission -> {
                    ToastManager.show("尚未授予「安装未知应用」权限")
                }
                is InstallLaunchResult.Failed -> {
                    ToastManager.show(res.message)
                }
            }
        } else {
            ToastManager.show("未开启「安装未知应用」权限，请授权后重试")
        }
    }

    return remember(context, unknownSourcesLauncher) {
        { apkPath: String ->
            when (val result = UpdateApkInstaller.launchApkInstaller(context, File(apkPath))) {
                is InstallLaunchResult.Launched -> Unit
                is InstallLaunchResult.NeedsUnknownSourcesPermission -> {
                    pendingInstallApkPath = apkPath
                    ToastManager.show("请开启「允许来自此来源的应用」，返回后将自动继续安装")
                    runCatching {
                        unknownSourcesLauncher.launch(UpdateApkInstaller.createUnknownSourcesSettingsIntent(context))
                    }.onFailure {
                        pendingInstallApkPath = null
                        ToastManager.show("无法打开安装权限设置页，请在系统设置中手动授权")
                    }
                }
                is InstallLaunchResult.Failed -> {
                    ToastManager.show(result.message)
                }
            }
        }
    }
}

/**
 * 下载、安全校验与待安装专属主卡片（由更新详情卡平滑淡出切换而来）。
 * 包含三步流程指示器（下载 -> 校验 -> 安装）、大号进度展示与可展开的日志回看入口。
 */
@Composable
internal fun UpdateProgressAndVerifyCard(
    update: UpdateStatus.Found,
    updateSpec: UpdateChannelSpec,
    downloadState: UpdateDownloadState,
    changelogBlocks: List<ChangelogBlock>,
    onCopyText: (label: String, text: String, toast: String) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val errorColor = NexioTheme.colorScheme.error
    var expandChangelog by remember { mutableStateOf(false) }

    val activeStep = when (downloadState) {
        is UpdateDownloadState.Downloading -> 0
        is UpdateDownloadState.Verifying -> 1
        is UpdateDownloadState.ReadyToInstall -> 2
        is UpdateDownloadState.Failed -> -1
        is UpdateDownloadState.Idle -> 0
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 三步进度流水指示器
                if (activeStep >= 0) {
                    UpdatePipelineSteps(activeStep = activeStep)
                }

                AnimatedContent(
                    targetState = downloadState,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                    contentKey = { it::class },
                    label = "progressCardInnerState",
                ) { dlState ->
                    when (dlState) {
                        is UpdateDownloadState.Downloading -> {
                            val animatedProgress by animateFloatAsState(
                                targetValue = dlState.progress ?: 0f,
                                animationSpec = tween(durationMillis = 160),
                                label = "mainCardDownloadProgress",
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        NexioText(
                                            text = dlState.progress?.let { "${(it * 100).toInt()}%" } ?: "下载中",
                                            style = NexioTheme.textStyles.title2,
                                            fontWeight = FontWeight.Bold,
                                            color = primary,
                                        )
                                        val sizeText = if (dlState.totalBytes > 0L) {
                                            "${formatApkSize(dlState.downloadedBytes)} / ${formatApkSize(dlState.totalBytes)}"
                                        } else {
                                            "已下载 ${formatApkSize(dlState.downloadedBytes)}"
                                        }
                                        NexioText(
                                            text = sizeText,
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }

                                    if (dlState.speedBytesPerSec > 0L) {
                                        Box(
                                            modifier = Modifier
                                                .clip(ContinuousRoundedRectangle(10.dp))
                                                .background(primary.copy(alpha = 0.11f))
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                        ) {
                                            NexioText(
                                                text = "${formatApkSize(dlState.speedBytesPerSec)}/s",
                                                style = NexioTheme.textStyles.footnote1,
                                                fontWeight = FontWeight.SemiBold,
                                                color = primary,
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(ContinuousCapsule)
                                        .background(NexioTheme.colorScheme.surfaceContainerHigh),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(
                                                if (dlState.progress != null) animatedProgress.coerceIn(0.03f, 1f) else 0.35f,
                                            )
                                            .fillMaxHeight()
                                            .clip(ContinuousCapsule)
                                            .background(primary),
                                    )
                                }

                                NexioText(
                                    text = "正在从 ${updateSpec.displayName} 流式下载安装包，支持断点续传；下载完成后将自动执行 SHA-256 完整性校验。",
                                    style = NexioTheme.textStyles.footnote1,
                                    lineHeight = 18.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }

                        is UpdateDownloadState.Verifying -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator()
                                NexioText(
                                    text = "正在校验安装包安全性",
                                    style = NexioTheme.textStyles.body1,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = "正在核对 SHA-256 摘要、应用标识与版本完整性…",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }

                        is UpdateDownloadState.ReadyToInstall -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(ContinuousCapsule)
                                            .background(primary.copy(alpha = 0.13f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NexioIcon(
                                            painter = painterResource(R.drawable.check_circle_24px),
                                            contentDescription = null,
                                            tint = primary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        NexioText(
                                            text = dlState.verificationNote,
                                            style = NexioTheme.textStyles.body1,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NexioTheme.colorScheme.onSurface,
                                        )
                                        NexioText(
                                            text = "安装包大小 ${formatApkSize(dlState.fileSizeBytes)} · 已通过应用标识与防降级校验",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }

                                val installNotice = remember {
                                    com.wild0408.nanxinshiguang.core.platform.oem.RomDetector.current().apkInstallNotice
                                }
                                if (!installNotice.isNullOrBlank()) {
                                    NexioText(
                                        text = installNotice,
                                        style = NexioTheme.textStyles.footnote2,
                                        lineHeight = 17.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ContinuousRoundedRectangle(14.dp))
                                        .background(NexioTheme.colorScheme.surfaceContainer)
                                        .pressSpringClickable(
                                            pressedScale = 0.98f,
                                            hapticOnClick = true,
                                            onClick = {
                                                onCopyText("apk_sha256", dlState.actualSha256, "已复制安装包完整 SHA-256")
                                            },
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        NexioText(
                                            text = "SHA-256 指纹",
                                            style = NexioTheme.textStyles.footnote2,
                                            fontWeight = FontWeight.Medium,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        NexioText(
                                            text = UpdateApkVerifier.shortHash(dlState.actualSha256),
                                            style = NexioTheme.textStyles.footnote1,
                                            fontWeight = FontWeight.Medium,
                                            color = NexioTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    NexioIcon(
                                        painter = painterResource(R.drawable.content_copy_24px),
                                        contentDescription = "复制 SHA-256",
                                        tint = primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }

                        is UpdateDownloadState.Failed -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ContinuousRoundedRectangle(14.dp))
                                        .background(errorColor.copy(alpha = 0.10f))
                                        .padding(14.dp),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        NexioText(
                                            text = "下载或安全校验未通过",
                                            style = NexioTheme.textStyles.body2,
                                            fontWeight = FontWeight.SemiBold,
                                            color = errorColor,
                                        )
                                        NexioText(
                                            text = dlState.message,
                                            style = NexioTheme.textStyles.footnote1,
                                            lineHeight = 18.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                                NexioText(
                                    text = "可点击下方「重试下载」，或改用浏览器下载 / 切换更新渠道。",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }

                        is UpdateDownloadState.Idle -> Unit
                    }
                }
            }
        }

        // 在下载/就绪态下，依然提供可折叠的更新日志回看入口
        if (changelogBlocks.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressSpringClickable(
                                pressedScale = 0.99f,
                                hapticOnClick = true,
                                onClick = { expandChangelog = !expandChangelog },
                            )
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexioText(
                            text = "查看 ${update.versionName} 更新内容",
                            style = NexioTheme.textStyles.body2,
                            fontWeight = FontWeight.Medium,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = if (expandChangelog) "收起" else "展开",
                            style = NexioTheme.textStyles.footnote1,
                            fontWeight = FontWeight.Medium,
                            color = primary,
                        )
                    }
                    AnimatedVisibility(
                        visible = expandChangelog,
                        enter = fadeIn(tween(180)) + expandVertically(),
                        exit = fadeOut(tween(120)) + shrinkVertically(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(NexioTheme.colorScheme.outline.copy(alpha = 0.16f)),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            ChangelogBlockList(blocks = changelogBlocks)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdatePipelineSteps(activeStep: Int) {
    val primary = NexioTheme.colorScheme.primary
    val muted = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.55f)
    val track = NexioTheme.colorScheme.outline.copy(alpha = 0.18f)
    val labels = listOf("下载安装包", "SHA-256 校验", "一键安装")

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            val reached = index <= activeStep
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(ContinuousCapsule)
                        .background(if (reached) primary else NexioTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = "${index + 1}",
                        style = NexioTheme.textStyles.footnote2,
                        fontWeight = FontWeight.SemiBold,
                        color = if (reached) NexioTheme.colorScheme.onPrimary else muted,
                    )
                }
                NexioText(
                    text = label,
                    style = NexioTheme.textStyles.footnote2,
                    fontWeight = if (index == activeStep) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (reached) NexioTheme.colorScheme.onSurface else muted,
                )
            }
            if (index < labels.lastIndex) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .height(1.5.dp)
                        .clip(ContinuousCapsule)
                        .background(if (index < activeStep) primary.copy(alpha = 0.55f) else track),
                )
            }
        }
    }
}

/**
 * 「更多选项」页「软件更新」卡片顶部的实时状态条：
 * 仅在发现新版本、下载中、校验中、待安装或出错时展开，让进度与入口一目了然。
 */
@Composable
internal fun UpdateInlineStatusBanner(
    updateStatus: UpdateStatus,
    downloadState: UpdateDownloadState,
    onOpenSheet: () -> Unit,
    onInstallApk: (String) -> Unit,
    onOpenFallbackUrl: (String) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val errorColor = NexioTheme.colorScheme.error

    when {
        downloadState is UpdateDownloadState.Downloading -> {
            val animatedProgress by animateFloatAsState(
                targetValue = downloadState.progress ?: 0f,
                animationSpec = tween(160),
                label = "inlineDownloadProgress",
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .clip(ContinuousRoundedRectangle(14.dp))
                    .background(primary.copy(alpha = 0.09f))
                    .pressSpringClickable(pressedScale = 0.98f, hapticOnClick = true, onClick = onOpenSheet)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NexioIcon(
                            painter = painterResource(R.drawable.download_24px),
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(16.dp),
                        )
                        NexioText(
                            text = "正在下载 ${downloadState.versionName}",
                            style = NexioTheme.textStyles.body2,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                    }
                    NexioText(
                        text = downloadState.progress?.let { "${(it * 100).toInt()}%" } ?: "查看",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(ContinuousRoundedRectangle(3.dp))
                        .background(NexioTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(
                                if (downloadState.progress != null) animatedProgress.coerceIn(0.03f, 1f) else 0.35f,
                            )
                            .fillMaxHeight()
                            .clip(ContinuousRoundedRectangle(3.dp))
                            .background(primary),
                    )
                }
            }
        }

        downloadState is UpdateDownloadState.ReadyToInstall -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .clip(ContinuousRoundedRectangle(14.dp))
                    .background(primary.copy(alpha = 0.10f))
                    .pressSpringClickable(
                        pressedScale = 0.98f,
                        hapticOnClick = true,
                        onClick = { onInstallApk(downloadState.apkFilePath) },
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioIcon(
                    painter = painterResource(R.drawable.check_circle_24px),
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    NexioText(
                        text = "${downloadState.versionName} 已校验就绪",
                        style = NexioTheme.textStyles.body2,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    NexioText(
                        text = downloadState.verificationNote,
                        style = NexioTheme.textStyles.footnote2,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(10.dp))
                        .background(primary)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    NexioText(
                        text = "安装",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onPrimary,
                    )
                }
            }
        }

        updateStatus is UpdateStatus.Found -> {
            val spec = UpdateChannelSpec.forSource(updateStatus.source)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .clip(ContinuousRoundedRectangle(14.dp))
                    .background(primary.copy(alpha = 0.09f))
                    .pressSpringClickable(pressedScale = 0.98f, hapticOnClick = true, onClick = onOpenSheet)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioIcon(
                    painter = painterResource(R.drawable.update_24px),
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    NexioText(
                        text = "发现新版本 ${updateStatus.versionName}",
                        style = NexioTheme.textStyles.body2,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    val meta = buildString {
                        append("来自 ${spec.displayName}")
                        updateStatus.assetSizeBytes?.let { append(" · ${formatApkSize(it)}") }
                    }
                    NexioText(
                        text = meta,
                        style = NexioTheme.textStyles.footnote2,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(10.dp))
                        .background(primary.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    NexioText(
                        text = "查看更新",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                    )
                }
            }
        }

        updateStatus is UpdateStatus.Error -> {
            val spec = UpdateChannelSpec.forSource(updateStatus.source)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .clip(ContinuousRoundedRectangle(14.dp))
                    .background(errorColor.copy(alpha = 0.09f))
                    .pressSpringClickable(
                        pressedScale = 0.98f,
                        hapticOnClick = true,
                        onClick = { onOpenFallbackUrl(updateStatus.fallbackPageUrl) },
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NexioText(
                        text = "${spec.displayName} 更新检查未成功",
                        style = NexioTheme.textStyles.body2,
                        fontWeight = FontWeight.SemiBold,
                        color = errorColor,
                    )
                    NexioText(
                        text = updateStatus.message,
                        style = NexioTheme.textStyles.footnote2,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(modifier = Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(10.dp))
                        .background(errorColor.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    NexioText(
                        text = "发布页",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = errorColor,
                    )
                }
            }
        }
    }
}
