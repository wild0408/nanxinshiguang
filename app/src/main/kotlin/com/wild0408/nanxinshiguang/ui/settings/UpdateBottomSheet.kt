package com.wild0408.nanxinshiguang.ui.settings

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.card.CardDefaults
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.BuildConfig
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.tool.InstallLaunchResult
import com.wild0408.nanxinshiguang.tool.UpdateApkInstaller
import com.wild0408.nanxinshiguang.tool.UpdateApkVerifier
import com.wild0408.nanxinshiguang.tool.UpdateChannelSpec
import com.wild0408.nanxinshiguang.tool.UpdateDownloadState
import com.wild0408.nanxinshiguang.tool.UpdateStatus
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.components.ToastManager
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import java.io.File
import java.util.Locale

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UpdateFoundBottomSheet(
    show: Boolean,
    update: UpdateStatus.Found?,
    downloadState: UpdateDownloadState,
    statusBarTop: Dp,
    navBarBottom: Dp,
    onDismiss: () -> Unit,
    onStartDownload: (forceRedownload: Boolean) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopyText: (label: String, text: String, toast: String) -> Unit,
    onIgnoreVersion: ((String) -> Unit)? = null,
) {
    val updateSpec = update?.let { UpdateChannelSpec.forSource(it.source) }

    BlurBottomSheet(
        show = show && update != null,
        title = "软件更新",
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
                    contentDescription = stringResource(R.string.action_close),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        if (update != null && updateSpec != null) {
            val isExpanded = LocalBlurBottomSheetContentExpanded.current
            val density = LocalDensity.current
            val scrollBackdrop = rememberLayerBackdrop()
            var floatingIslandHeightPx by remember { mutableIntStateOf(0) }
            val floatingIslandHeightDp = with(density) {
                if (floatingIslandHeightPx > 0) floatingIslandHeightPx.toDp() else 108.dp
            }
            // BlurBottomSheet 内容区相对屏幕底部存在 statusBarTop 偏移，统一保留 statusBarTop + navBarBottom + 18.dp 安全区
            val bottomSafeClearance = statusBarTop + navBarBottom + 18.dp
            val parsedChangelog = remember(update.changelog, update.versionName) {
                parseChangelogBlocks(update.changelog, update.versionName)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isExpanded) Modifier.fillMaxHeight() else Modifier),
            ) {
                // Layer 1：全高滚动主体（内容平滑穿过悬浮玻璃岛下方，产生实时玻璃模糊折射）
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .layerBackdrop(scrollBackdrop)
                        .overScrollVertical()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 78.dp,
                            bottom = floatingIslandHeightDp + bottomSafeClearance + 22.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    UpdateVersionHeroCard(
                        update = update,
                        updateSpec = updateSpec,
                        releaseDate = parsedChangelog.releaseDate,
                        downloadState = downloadState,
                    )

                    // 主内容卡片平滑切换：浏览态展示「更新内容详情卡」，点击下载后淡出切换为「下载与校验进度主卡」
                    AnimatedContent(
                        targetState = downloadState is UpdateDownloadState.Idle,
                        transitionSpec = {
                            (fadeIn(tween(260, delayMillis = 60)) + scaleIn(tween(260, delayMillis = 60), initialScale = 0.97f))
                                .togetherWith(fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.97f))
                                .using(SizeTransform(clip = false))
                        },
                        label = "changelogToProgressTransition",
                    ) { showChangelogCard ->
                        if (showChangelogCard) {
                            StructuredChangelogCard(blocks = parsedChangelog.blocks)
                        } else {
                            UpdateProgressAndVerifyCard(
                                update = update,
                                updateSpec = updateSpec,
                                downloadState = downloadState,
                                changelogBlocks = parsedChangelog.blocks,
                                onCopyText = onCopyText,
                            )
                        }
                    }
                }

                // Layer 2：底部柔和渐隐托底
                val scrimBase = NexioTheme.colorScheme.background
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(floatingIslandHeightDp + bottomSafeClearance + 24.dp)
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.45f to scrimBase.copy(alpha = 0.40f),
                                1.0f to scrimBase.copy(alpha = 0.84f),
                            ),
                        ),
                )

                // Layer 3：极简悬浮液态玻璃操作岛（留足底部安全区，仅聚焦当前主操作）
                FloatingUpdateActionIsland(
                    backdrop = scrollBackdrop,
                    update = update,
                    updateSpec = updateSpec,
                    downloadState = downloadState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = bottomSafeClearance,
                        )
                        .onSizeChanged { floatingIslandHeightPx = it.height },
                    onStartDownload = onStartDownload,
                    onCancelDownload = onCancelDownload,
                    onInstallApk = onInstallApk,
                    onOpenUrl = { url ->
                        onDismiss()
                        onOpenUrl(url)
                    },
                    onCopyText = onCopyText,
                    onIgnoreVersion = onIgnoreVersion,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdateVersionHeroCard(
    update: UpdateStatus.Found,
    updateSpec: UpdateChannelSpec,
    releaseDate: String?,
    downloadState: UpdateDownloadState,
) {
    val primary = NexioTheme.colorScheme.primary
    val isReady = downloadState is UpdateDownloadState.ReadyToInstall
    val isDownloading = downloadState is UpdateDownloadState.Downloading
    val headline = when (downloadState) {
        is UpdateDownloadState.Downloading -> "正在获取新版本"
        is UpdateDownloadState.Verifying -> "正在校验安装包"
        is UpdateDownloadState.ReadyToInstall -> "新版本已就绪"
        is UpdateDownloadState.Failed -> "更新未完成"
        is UpdateDownloadState.Idle -> "发现新版本"
    }
    val heroIconRes = when {
        isReady -> R.drawable.check_circle_24px
        isDownloading -> R.drawable.download_24px
        else -> R.drawable.update_24px
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(primary.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(heroIconRes),
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NexioText(
                            text = headline,
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(primary.copy(alpha = 0.13f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            NexioText(
                                text = update.versionName,
                                style = NexioTheme.textStyles.footnote1,
                                fontWeight = FontWeight.SemiBold,
                                color = primary,
                            )
                        }
                    }

                    val subtitle = buildString {
                        append("v${BuildConfig.VERSION_NAME} → ${update.versionName}")
                        if (!releaseDate.isNullOrBlank()) {
                            append("  ·  ")
                            append(releaseDate)
                        }
                    }
                    NexioText(
                        text = subtitle,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UpdateMetaBadge(
                    text = "${updateSpec.displayName} 渠道",
                    highlight = true,
                )
                update.matchedAbi?.let { abi ->
                    UpdateMetaBadge(text = abi)
                }
                update.assetSizeBytes?.let { bytes ->
                    UpdateMetaBadge(text = formatApkSize(bytes))
                }
                if (update.expectedSha256 != null) {
                    UpdateMetaBadge(text = "含 SHA-256")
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
private fun UpdateProgressAndVerifyCard(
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
                    targetState = downloadState::class,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                    label = "progressCardInnerState",
                ) {
                    when (val dlState = downloadState) {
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
                                                .clip(RoundedCornerShape(10.dp))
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
                                        .clip(CircleShape)
                                        .background(NexioTheme.colorScheme.surfaceContainerHigh),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(
                                                if (dlState.progress != null) animatedProgress.coerceIn(0.03f, 1f) else 0.35f,
                                            )
                                            .fillMaxHeight()
                                            .clip(CircleShape)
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
                                            .clip(CircleShape)
                                            .background(primary.copy(alpha = 0.13f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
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
                                    com.wild0408.nanxinshiguang.platform.oem.RomDetector.current().apkInstallNotice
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
                                        .clip(RoundedCornerShape(14.dp))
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
                                    Icon(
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
                                        .clip(RoundedCornerShape(14.dp))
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
                        .clip(CircleShape)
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
                        .clip(CircleShape)
                        .background(if (index < activeStep) primary.copy(alpha = 0.55f) else track),
                )
            }
        }
    }
}

@Composable
private fun StructuredChangelogCard(blocks: List<ChangelogBlock>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NexioText(
                text = "更新内容",
                style = NexioTheme.textStyles.footnote1,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )

            if (blocks.isEmpty()) {
                NexioText(
                    text = "包含体验优化与问题修复。",
                    style = NexioTheme.textStyles.body2,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                ChangelogBlockList(blocks = blocks)
            }
        }
    }
}

@Composable
private fun ChangelogBlockList(blocks: List<ChangelogBlock>) {
    blocks.forEachIndexed { index, block ->
        when (block) {
            is ChangelogBlock.Section -> {
                if (index > 0) Spacer(modifier = Modifier.height(4.dp))
                NexioText(
                    text = block.title,
                    style = NexioTheme.textStyles.body2,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }

            is ChangelogBlock.Bullet -> {
                ChangelogBulletRow(
                    text = block.text,
                    indented = block.indented,
                )
            }

            is ChangelogBlock.Paragraph -> {
                NexioText(
                    text = block.text,
                    style = NexioTheme.textStyles.body2,
                    lineHeight = 20.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun ChangelogBulletRow(
    text: String,
    indented: Boolean,
) {
    val onSurface = NexioTheme.colorScheme.onSurface
    val summaryColor = NexioTheme.colorScheme.onSurfaceVariantSummary
    val primary = NexioTheme.colorScheme.primary

    val annotated = remember(text, onSurface, summaryColor) {
        val colonIdx = text.indexOf('：').takeIf { it in 2..28 }
            ?: text.indexOf(": ").takeIf { it in 2..28 }
        buildAnnotatedString {
            if (colonIdx != null) {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = onSurface)) {
                    append(text.substring(0, colonIdx + 1))
                }
                withStyle(SpanStyle(color = summaryColor)) {
                    append(text.substring(colonIdx + 1))
                }
            } else {
                withStyle(SpanStyle(color = summaryColor)) {
                    append(text)
                }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (indented) 14.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(if (indented) 4.dp else 5.dp)
                .clip(CircleShape)
                .background(if (indented) summaryColor.copy(alpha = 0.55f) else primary.copy(alpha = 0.85f)),
        )
        NexioText(
            text = annotated,
            style = NexioTheme.textStyles.body2,
            lineHeight = 20.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * 底部极简悬浮液态玻璃操作岛：
 * 进度与校验详情由上方主卡承载，底岛始终保持纤薄轻盈，仅放当前阶段的核心动作按钮。
 */
@Composable
private fun FloatingUpdateActionIsland(
    backdrop: GlassBackdrop,
    update: UpdateStatus.Found,
    updateSpec: UpdateChannelSpec,
    downloadState: UpdateDownloadState,
    modifier: Modifier = Modifier,
    onStartDownload: (forceRedownload: Boolean) -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopyText: (label: String, text: String, toast: String) -> Unit,
    onIgnoreVersion: ((String) -> Unit)? = null,
) {
    val isDark = NexioTheme.isDark
    val islandCornerRadius = CardDefaults.CornerRadius
    val islandShape = remember(islandCornerRadius) { ContinuousRoundedRectangle(islandCornerRadius) }
    val islandShapeBlock: () -> Shape = remember(islandShape) { { islandShape } }
    val layerBlock: GraphicsLayerScope.() -> Unit = remember { { alpha = 1f } }
    val noSurface: DrawScope.() -> Unit = remember { {} }

    val glassBlur = NexioMaterial.glassBlurDp()
    val glassEffectsOn = NexioMaterial.glassEffectsEnabled()
    val glassStyle = NexioMaterial.chromeGlassStyle(
        isDark = isDark,
        fill = ThemeFill,
    )
    val glassEffects: GlassEffectScope.() -> Unit = remember(
        glassBlur,
        glassEffectsOn,
        glassStyle,
        islandCornerRadius,
    ) {
        {
            if (glassEffectsOn) {
                blur(glassBlur.dp.toPx())
                runtimeShaderEffect(
                    key = "UpdateFloatingIsland",
                    shaderString = SOFT_GLASS_LIVE_SHADER,
                    uniformShaderName = "content",
                ) {
                    // 显式传入与容器一致的 radiusPx；缺省时 SoftGlass 会按 min(w,h)/2 按全胶囊/椭圆渲染折射边界
                    applySoftGlass(
                        style = glassStyle,
                        width = size.width,
                        height = size.height,
                        radiusPx = islandCornerRadius.toPx(),
                    )
                }
            }
        }
    }

    val borderBrush = remember(isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.22f else 0.78f),
                Color.White.copy(alpha = if (isDark) 0.06f else 0.22f),
            ),
        )
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (isDark) 18.dp else 14.dp,
                shape = islandShape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.50f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.20f),
            )
            .clip(islandShape)
            .then(
                if (NexioMaterial.isNone()) {
                    Modifier
                        .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f))
                        .border(
                            width = 0.6.dp,
                            color = NexioTheme.colorScheme.outline.copy(alpha = 0.18f),
                            shape = islandShape,
                        )
                } else {
                    Modifier
                        .drawBackdrop(
                            backdrop = backdrop,
                            shadow = null,
                            shape = islandShapeBlock,
                            effects = glassEffects,
                            layerBlock = layerBlock,
                            onDrawSurface = noSurface,
                        )
                        .background(
                            NexioTheme.colorScheme.surfaceContainer.copy(
                                alpha = if (isDark) 0.34f else 0.42f,
                            ),
                        )
                        .border(
                            width = 0.75.dp,
                            brush = borderBrush,
                            shape = islandShape,
                        )
                },
            ),
    ) {
        AnimatedContent(
            targetState = downloadState::class,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "floatingIslandActions",
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (val dlState = downloadState) {
                    is UpdateDownloadState.Downloading -> {
                        NexioTextButton(
                            text = "取消下载",
                            primary = false,
                            onClick = onCancelDownload,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is UpdateDownloadState.Verifying -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = "校验完成后将自动拉起系统安装器…",
                                style = NexioTheme.textStyles.footnote1,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }

                    is UpdateDownloadState.ReadyToInstall -> {
                        NexioTextButton(
                            text = "一键安装 ${dlState.versionName}",
                            primary = true,
                            onClick = { onInstallApk(dlState.apkFilePath) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        DockSecondaryActionRow(
                            actions = listOf(
                                "重新下载" to { onStartDownload(true) },
                                "发布页" to { onOpenUrl(update.releasePageUrl) },
                            ),
                        )
                    }

                    is UpdateDownloadState.Failed -> {
                        NexioTextButton(
                            text = "重试下载",
                            primary = true,
                            onClick = { onStartDownload(false) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        DockSecondaryActionRow(
                            actions = buildList {
                                if (update.isDirectDownload && update.targetUrl.isNotBlank()) {
                                    add("浏览器下载" to { onOpenUrl(update.targetUrl) })
                                }
                                add("发布页" to { onOpenUrl(update.releasePageUrl) })
                            },
                        )
                    }

                    is UpdateDownloadState.Idle -> {
                        if (update.isDirectDownload) {
                            val sizeSuffix = update.assetSizeBytes?.let { " · ${formatApkSize(it)}" }.orEmpty()
                            NexioTextButton(
                                text = "下载并安装 ${update.versionName}$sizeSuffix",
                                primary = true,
                                onClick = { onStartDownload(false) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            DockSecondaryActionRow(
                                actions = buildList {
                                    add("浏览器下载" to {
                                        if (update.targetUrl.isNotBlank()) onOpenUrl(update.targetUrl)
                                    })
                                    add("复制直链" to {
                                        onCopyText("update_url", update.targetUrl, "已复制安装包下载链接")
                                    })
                                    if (onIgnoreVersion != null) {
                                        add("忽略此版本" to { onIgnoreVersion(update.versionName) })
                                    } else {
                                        add("发布页" to { onOpenUrl(update.releasePageUrl) })
                                    }
                                },
                            )
                        } else {
                            NexioTextButton(
                                text = "前往 ${updateSpec.displayName} 发布页",
                                primary = true,
                                onClick = {
                                    if (update.targetUrl.isNotBlank()) onOpenUrl(update.targetUrl)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (onIgnoreVersion != null) {
                                DockSecondaryActionRow(
                                    actions = listOf(
                                        "忽略此版本" to { onIgnoreVersion(update.versionName) },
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

@Composable
private fun DockSecondaryActionRow(
    actions: List<Pair<String, () -> Unit>>,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEachIndexed { index, (label, onClick) ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .size(width = 1.dp, height = 10.dp)
                        .background(NexioTheme.colorScheme.outline.copy(alpha = 0.25f)),
                )
            }
            DockTextAction(
                text = label,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                onClick = onClick,
            )
        }
    }
}

@Composable
private fun DockTextAction(
    text: String,
    color: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .pressSpringClickable(
                pressedScale = 0.94f,
                hapticOnClick = true,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = color,
        )
    }
}

@Composable
private fun UpdateMetaBadge(
    text: String,
    highlight: Boolean = false,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (highlight) NexioTheme.colorScheme.primary.copy(alpha = 0.12f)
                else NexioTheme.colorScheme.surfaceContainer,
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote2,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
            color = if (highlight) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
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
                    .clip(RoundedCornerShape(14.dp))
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
                        Icon(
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
                        .clip(RoundedCornerShape(3.dp))
                        .background(NexioTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(
                                if (downloadState.progress != null) animatedProgress.coerceIn(0.03f, 1f) else 0.35f,
                            )
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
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
                    .clip(RoundedCornerShape(14.dp))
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
                Icon(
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
                        .clip(RoundedCornerShape(10.dp))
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
                    .clip(RoundedCornerShape(14.dp))
                    .background(primary.copy(alpha = 0.09f))
                    .pressSpringClickable(pressedScale = 0.98f, hapticOnClick = true, onClick = onOpenSheet)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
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
                        .clip(RoundedCornerShape(10.dp))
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
                    .clip(RoundedCornerShape(14.dp))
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
                        .clip(RoundedCornerShape(10.dp))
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

private data class ParsedChangelog(
    val releaseDate: String?,
    val blocks: List<ChangelogBlock>,
)

private sealed class ChangelogBlock {
    data class Section(val title: String) : ChangelogBlock()
    data class Bullet(val text: String, val indented: Boolean) : ChangelogBlock()
    data class Paragraph(val text: String) : ChangelogBlock()
}

private val RELEASE_DATE_REGEX = Regex("""(\d{4}-\d{2}-\d{2})""")
private val SECTION_EMOJI_PREFIXES = listOf("✨", "🐛", "🎨", "🔧", "📌", "⚡", "🚀", "🔒", "📝", "🎉")

private fun parseChangelogBlocks(raw: String, versionName: String): ParsedChangelog {
    val lines = raw.lineSequence().toList()
    var releaseDate: String? = null
    val blocks = mutableListOf<ChangelogBlock>()
    val cleanVersion = versionName.removePrefix("v").removePrefix("V")

    lines.forEachIndexed { index, originalLine ->
        val trimmed = originalLine.trim()
        if (trimmed.isEmpty()) return@forEachIndexed

        if (index == 0 && (trimmed.contains(cleanVersion, ignoreCase = true) || trimmed.startsWith("v", ignoreCase = true))) {
            releaseDate = RELEASE_DATE_REGEX.find(trimmed)?.groupValues?.get(1)
            if (releaseDate != null || trimmed.length <= 32) {
                return@forEachIndexed
            }
        }

        val leadingSpaces = originalLine.takeWhile { it == ' ' || it == '\t' }.length
        when {
            trimmed.startsWith("• ") -> {
                blocks += ChangelogBlock.Bullet(
                    text = trimmed.removePrefix("• ").trim(),
                    indented = leadingSpaces >= 2,
                )
            }
            SECTION_EMOJI_PREFIXES.any { trimmed.startsWith(it) } ||
                (trimmed.length <= 20 && !trimmed.endsWith("。") && !trimmed.contains("：") && !trimmed.contains(":")) -> {
                blocks += ChangelogBlock.Section(trimmed)
            }
            else -> {
                blocks += ChangelogBlock.Paragraph(trimmed)
            }
        }
    }

    return ParsedChangelog(releaseDate = releaseDate, blocks = blocks)
}

internal fun formatApkSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        val kb = bytes / 1024.0
        String.format(Locale.US, "%.0f KB", kb)
    }
}
