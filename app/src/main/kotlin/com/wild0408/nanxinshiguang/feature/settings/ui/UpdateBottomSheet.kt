package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.scrolledge.scrollEdge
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
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateChannelSpec
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateDownloadState
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateStatus
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton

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
            val scrollState = rememberScrollState()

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
                        .overScrollVertical(edge = LocalScrollEdgeState.current)
                        .scrollEdge(scrollState, overscroll = false)
                        .verticalScroll(scrollState)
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
                    NexioIcon(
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
            targetState = downloadState,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            contentKey = { it::class },
            label = "floatingIslandActions",
        ) { dlState ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (dlState) {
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
