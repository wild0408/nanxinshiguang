package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.overscroll.LocalOverScrollState
import com.haooz.nexioui.overscroll.OverScrollState
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topbarmaterial.LocalTopBarMaterial
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveContentContainer
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitchPreference
import com.wild0408.nanxinshiguang.core.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.components.rememberAdaptiveWindowMetrics
import com.wild0408.nanxinshiguang.core.ui.components.rememberScrollRecordPredicate
import com.wild0408.nanxinshiguang.core.ui.components.withTabularNumbers
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.rememberPlatformTopSystemBarInset
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.a11y_back
import com.wild0408.nanxinshiguang.uishared.resources.about_easter_egg_tap_hint
import com.wild0408.nanxinshiguang.uishared.resources.action_check_update
import com.wild0408.nanxinshiguang.uishared.resources.app_name
import com.wild0408.nanxinshiguang.uishared.resources.item_about_app
import com.wild0408.nanxinshiguang.uishared.resources.item_auto_check_update
import com.wild0408.nanxinshiguang.uishared.resources.item_open_source_licenses
import com.wild0408.nanxinshiguang.uishared.resources.item_system_diagnostics
import com.wild0408.nanxinshiguang.uishared.resources.item_system_diagnostics_summary
import com.wild0408.nanxinshiguang.uishared.resources.item_update_source
import com.wild0408.nanxinshiguang.uishared.resources.update_source_gitee
import com.wild0408.nanxinshiguang.uishared.resources.update_source_github
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private const val SHARED_REPO_URL = "https://github.com/wild0408/nanxinshiguang"
private const val SHARED_GITEE_REPO_URL = "https://gitee.com/anonymous-001/nanxinshiguang"
private const val SHARED_ISSUES_URL = "https://github.com/wild0408/nanxinshiguang/issues"
private const val SHARED_UPSTREAM_URL = "https://github.com/ShiGuangSchedule/shiguangschedule"
private const val SHARED_NEXIOUI_URL = "https://github.com/HaoZai000/NexioUI"

enum class SharedUpdateSource {
    GITEE,
    GITHUB,
}

@Immutable
data class MoreOptionsContentState(
    val versionName: String,
    val versionCode: Int,
    val platformFooterLabel: String,
    val diagnosticsText: String,
    val showUpdateSection: Boolean = true,
    val autoCheckUpdateEnabled: Boolean = true,
    val updateSource: SharedUpdateSource = SharedUpdateSource.GITEE,
    val foundUpdateVersionName: String? = null,
    val isCheckingUpdate: Boolean = false,
    val isDownloadBusy: Boolean = false,
    val checkUpdateSummary: String = "",
    val hasUpdateBanner: Boolean = false,
    val showReplayOnboarding: Boolean = true,
    val showSystemDiagnostics: Boolean = true,
    val showOpenSourceLicenses: Boolean = true,
    val easterEggEnabled: Boolean = false,
)

@Immutable
data class MoreOptionsContentActions(
    val onAutoCheckUpdateEnabledChanged: (Boolean) -> Unit = {},
    val onUpdateSourceChanged: (SharedUpdateSource) -> Unit = {},
    val onCheckOrOpenUpdate: () -> Unit = {},
    val onOpenUpdateSheet: () -> Unit = {},
    val onReplayOnboarding: () -> Unit = {},
    val onOpenSystemDiagnostics: () -> Unit = {},
    val onOpenSourceLicenses: () -> Unit = {},
    val onTriggerEasterEgg: (anchorCenterInRoot: Offset?) -> Unit = {},
)

private class SharedIconAnchorRef(
    var centerInRoot: Offset? = null,
)

/**
 * 跨平台关于与更多选项页面：含环境辉光 Hero 舞台、软件更新区、开源仓库选择弹窗与声明。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoreOptionsContent(
    state: MoreOptionsContentState,
    actions: MoreOptionsContentActions,
    onBack: () -> Unit,
    appIconBitmap: ImageBitmap? = null,
    updateBannerSlot: (@Composable () -> Unit)? = null,
    extraOverlays: (@Composable () -> Unit)? = null,
) {
    val platformHost = LocalPlatformUiHost.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    var showRepoDialog by remember { mutableStateOf(false) }
    var iconTapCount by remember { mutableIntStateOf(0) }
    var lastIconTapMs by remember { mutableLongStateOf(0L) }
    val iconAnchorRef = remember { SharedIconAnchorRef() }

    LaunchedEffect(iconTapCount) {
        if (iconTapCount > 0) {
            delay(1700L)
            iconTapCount = 0
        }
    }

    fun onAppIconTap() {
        if (!state.easterEggEnabled) return
        val now = currentTimeMillis()
        val nextCount = if (now - lastIconTapMs > 1600L) 1 else iconTapCount + 1
        lastIconTapMs = now
        when {
            nextCount >= 7 -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                iconTapCount = 0
                actions.onTriggerEasterEgg(iconAnchorRef.centerInRoot)
            }
            nextCount >= 3 -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                iconTapCount = nextCount
            }
            else -> {
                iconTapCount = nextCount
            }
        }
    }

    fun openExternalUrl(url: String) {
        platformHost.openUrl(url)
    }

    fun copyText(label: String, text: String, toast: String, sensitive: Boolean = false) {
        platformHost.copyText(label = label, text = text, sensitive = sensitive)
        ToastManager.show(toast)
    }

    val windowMetrics = rememberAdaptiveWindowMetrics()
    val scrollBehavior = rememberSharedScrollBehavior()
    LaunchedEffect(scrollBehavior) {
        scrollBehavior.state.heightOffset = scrollBehavior.state.heightOffsetLimit
    }

    val listState = rememberLazyListState()
    val pageOverScroll = remember { OverScrollState() }
    val liquidGlassBackdrop = rememberLayerBackdrop()
    val surfaceColor = NexioTheme.colorScheme.surface
    val statusBarTop = rememberPlatformTopSystemBarInset()
    var measuredBarHeight by remember { mutableStateOf(56.dp) }
    val totalTopInset = statusBarTop + measuredBarHeight

    val heroScrollRangePx = with(density) { 190.dp.toPx() }
    val heroParallaxShiftPx = with(density) { 36.dp.toPx() }
    fun readHeroScrollProgress(): Float {
        if (listState.firstVisibleItemIndex > 0) return 1f
        return (listState.firstVisibleItemScrollOffset / heroScrollRangePx).coerceIn(0f, 1f)
    }

    val showSmallTitle by remember(heroScrollRangePx) {
        derivedStateOf { readHeroScrollProgress() > 0.55f }
    }

    var desktopBounceOffset by remember { mutableFloatStateOf(0f) }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {},
    ) { scaffoldPadding ->
        CompositionLocalProvider(LocalOverScrollState provides pageOverScroll) {
            val material = rememberTopBarMaterialState(scrollBehavior)
            CompositionLocalProvider(
                LocalTopBarMaterial provides material,
                LocalOverlayDialogBackdrop provides if (NexioMaterial.isNone()) null else liquidGlassBackdrop,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (NexioMaterial.isNone()) {
                                    Modifier
                                } else {
                                    Modifier.layerBackdrop(
                                        backdrop = liquidGlassBackdrop,
                                        recordKey = NexioTheme.isDark to surfaceColor,
                                        mustRecord = rememberScrollRecordPredicate(
                                            scrollBehavior = scrollBehavior,
                                            overScrollState = pageOverScroll,
                                            extraOffset = desktopBounceOffset,
                                        ),
                                    )
                                },
                            )
                            .background(surfaceColor),
                    ) {
                        AboutAmbientHalo(
                            primaryColor = NexioTheme.colorScheme.primary,
                            isDark = NexioTheme.isDark,
                            topCenterOffsetY = totalTopInset + 72.dp,
                            scrollProgressProvider = ::readHeroScrollProgress,
                            modifier = Modifier.fillMaxSize(),
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                                .desktopWheelScrollAndBounce(
                                    scrollBehavior = scrollBehavior,
                                    onBounceOffsetChanged = { desktopBounceOffset = it },
                                ),
                        ) {
                            AdaptiveContentContainer(metrics = windowMetrics) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .scrollEdge(listState, scrollBehavior, overscroll = false)
                                        .overScrollVertical()
                                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = totalTopInset + 4.dp,
                                        bottom = scaffoldPadding.calculateBottomPadding() + 32.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    item(key = "hero_stage") {
                                        AboutHeroStage(
                                            appIconBitmap = appIconBitmap,
                                            versionName = state.versionName,
                                            versionCode = state.versionCode,
                                            foundUpdateVersionName = state.foundUpdateVersionName,
                                            iconTapCount = iconTapCount,
                                            onIconTap = ::onAppIconTap,
                                            onIconPositioned = { center ->
                                                iconAnchorRef.centerInRoot = center
                                            },
                                            onCopyVersion = {
                                                copyText(
                                                    label = "version",
                                                    text = "南信拾光 v${state.versionName} (${state.versionCode})",
                                                    toast = "已复制版本号",
                                                )
                                            },
                                            onOpenUpdateSheet = actions.onOpenUpdateSheet,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    val progress = readHeroScrollProgress()
                                                    alpha = (1f - progress * 1.15f).coerceIn(0f, 1f)
                                                    val scale = 1f - progress * 0.08f
                                                    scaleX = scale
                                                    scaleY = scale
                                                    translationY = -progress * heroParallaxShiftPx
                                                },
                                        )
                                    }

                                    if (state.showUpdateSection) {
                                        item(key = "software_update") {
                                            SmallTitle(text = "软件更新")
                                            Card(modifier = Modifier.fillMaxWidth()) {
                                                if (updateBannerSlot != null) {
                                                    AnimatedVisibility(
                                                        visible = state.hasUpdateBanner,
                                                        enter = fadeIn(tween(180)) + expandVertically(),
                                                        exit = fadeOut(tween(120)) + shrinkVertically(),
                                                    ) {
                                                        Column {
                                                            updateBannerSlot()
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(horizontal = 16.dp)
                                                                    .height(0.5.dp)
                                                                    .background(NexioTheme.colorScheme.outline.copy(alpha = 0.16f)),
                                                            )
                                                        }
                                                    }
                                                }

                                                NexioSwitchPreference(
                                                    checked = state.autoCheckUpdateEnabled,
                                                    onCheckedChange = actions.onAutoCheckUpdateEnabledChanged,
                                                    title = stringResource(Res.string.item_auto_check_update),
                                                    summary = "启动时每 24 小时静默检查新版本并提示",
                                                )
                                                OverlayDropdownMenu(
                                                    title = stringResource(Res.string.item_update_source),
                                                    summary = when (state.updateSource) {
                                                        SharedUpdateSource.GITEE -> "国内直连稳定（推荐）"
                                                        SharedUpdateSource.GITHUB -> "GitHub 官方发布源"
                                                    },
                                                    enabled = !state.isCheckingUpdate && !state.isDownloadBusy,
                                                    entry = DropdownEntry(
                                                        items = SharedUpdateSource.entries.map { source ->
                                                            DropdownItem(
                                                                text = when (source) {
                                                                    SharedUpdateSource.GITEE -> stringResource(Res.string.update_source_gitee)
                                                                    SharedUpdateSource.GITHUB -> stringResource(Res.string.update_source_github)
                                                                },
                                                                selected = state.updateSource == source,
                                                                onClick = { actions.onUpdateSourceChanged(source) },
                                                            )
                                                        },
                                                    ),
                                                )
                                                ArrowPreference(
                                                    title = stringResource(Res.string.action_check_update),
                                                    summary = state.checkUpdateSummary,
                                                    enabled = !state.isCheckingUpdate,
                                                    onClick = actions.onCheckOrOpenUpdate,
                                                )
                                            }
                                        }
                                    }

                                    item(key = "explore_and_support") {
                                        SmallTitle(text = "探索与支持")
                                        Card(modifier = Modifier.fillMaxWidth()) {
                                            ArrowPreference(
                                                title = "开源仓库",
                                                summary = "GitHub 官方仓库 · Gitee 国内镜像",
                                                onClick = { showRepoDialog = true },
                                            )
                                            ArrowPreference(
                                                title = "问题反馈与建议",
                                                summary = "前往 GitHub Issues 提交 Bug 或功能建议",
                                                onClick = { openExternalUrl(SHARED_ISSUES_URL) },
                                            )
                                            if (state.showReplayOnboarding) {
                                                ArrowPreference(
                                                    title = "重温欢迎引导",
                                                    summary = "体验初次启动的液态玻璃引导流、快捷权限与材质预览",
                                                    onClick = actions.onReplayOnboarding,
                                                )
                                            }
                                            if (state.showSystemDiagnostics) {
                                                ArrowPreference(
                                                    title = stringResource(Res.string.item_system_diagnostics),
                                                    summary = stringResource(Res.string.item_system_diagnostics_summary),
                                                    onClick = actions.onOpenSystemDiagnostics,
                                                )
                                            }
                                            ArrowPreference(
                                                title = "复制诊断信息",
                                                summary = "一键复制版本、机型与系统信息便于反馈定位",
                                                onClick = {
                                                    copyText(
                                                        label = "diagnostics",
                                                        text = state.diagnosticsText,
                                                        toast = "已复制诊断信息",
                                                        sensitive = true,
                                                    )
                                                },
                                            )
                                        }
                                    }

                                    item(key = "open_source_credits") {
                                        SmallTitle(text = "开源与致谢")
                                        Card(modifier = Modifier.fillMaxWidth()) {
                                            ArrowPreference(
                                                title = "上游项目 · 拾光课程表",
                                                summary = "基于 ShiGuangSchedule 二次开发 · Apache-2.0",
                                                onClick = { openExternalUrl(SHARED_UPSTREAM_URL) },
                                            )
                                            ArrowPreference(
                                                title = "界面与玻璃渲染 · NexioUI & SoftGlass",
                                                summary = "HaoZai000/NexioUI · Apache-2.0",
                                                onClick = { openExternalUrl(SHARED_NEXIOUI_URL) },
                                            )
                                            if (state.showOpenSourceLicenses) {
                                                ArrowPreference(
                                                    title = stringResource(Res.string.item_open_source_licenses),
                                                    summary = "查看全部第三方开源组件与许可协议",
                                                    onClick = actions.onOpenSourceLicenses,
                                                )
                                            }
                                        }
                                    }

                                    item(key = "privacy_and_disclaimer") {
                                        SmallTitle(text = "隐私与声明")
                                        Card(modifier = Modifier.fillMaxWidth()) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                AboutStatementBlock(
                                                    title = "本地优先与隐私保护",
                                                    body = "课表、成绩、电费记录与门户通行密钥仅保存在本机或由你主动触发直连校园服务，不包含第三方统计与隐私上传。",
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(0.5.dp)
                                                        .background(NexioTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                                )
                                                AboutStatementBlock(
                                                    title = "社区非官方声明",
                                                    body = "南信拾光为社区维护的非官方开源项目，与南京信息工程大学（NUIST）及其官方信息系统无隶属或授权关系。",
                                                )
                                            }
                                        }
                                    }

                                    item(key = "footer") {
                                        NexioText(
                                            text = "南信拾光 · AGPL-3.0 · ${state.platformFooterLabel}",
                                            style = NexioTheme.textStyles.footnote2.withTabularNumbers(),
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.72f),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 8.dp, bottom = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                    ) {
                        ProgressiveBlurTopBar(
                            backdrop = liquidGlassBackdrop,
                            tintColor = surfaceColor,
                            noTopStatusBar = statusBarTop <= 0.dp,
                            resampleKey = (NexioTheme.isDark to surfaceColor).hashCode(),
                        ) {
                            CollapsibleTopAppBar(
                                title = stringResource(Res.string.item_about_app),
                                largeTitle = stringResource(Res.string.item_about_app),
                                showLargeTitle = false,
                                showSmallTitle = showSmallTitle,
                                scrollBehavior = scrollBehavior,
                                materialState = material,
                                contentPadding = { h -> measuredBarHeight = h },
                                startAction = { backdropAlpha, shadowAlpha ->
                                    IconButton(
                                        onClick = onBack,
                                        backdrop = liquidGlassBackdrop,
                                        icon = NexioIcons.ChevronBackward,
                                        contentDescription = stringResource(Res.string.a11y_back),
                                        performHapticFeedback = false,
                                        iconSize = 25.dp,
                                        iconOffset = DpOffset(x = (-2).dp, y = 0.dp),
                                        backdropAlpha = backdropAlpha,
                                        shadowAlpha = shadowAlpha,
                                    )
                                },
                            )
                        }
                    }

                    OverlayDialog(
                        show = showRepoDialog,
                        title = "开源仓库",
                        onDismissRequest = { showRepoDialog = false },
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AboutRepoOptionRow(
                                title = "GitHub 官方仓库",
                                subtitle = "wild0408/nanxinshiguang",
                                badge = "官方源",
                                onClick = {
                                    showRepoDialog = false
                                    openExternalUrl(SHARED_REPO_URL)
                                },
                            )
                            AboutRepoOptionRow(
                                title = "Gitee 国内镜像",
                                subtitle = "anonymous-001/nanxinshiguang",
                                badge = "国内直连",
                                onClick = {
                                    showRepoDialog = false
                                    openExternalUrl(SHARED_GITEE_REPO_URL)
                                },
                            )
                        }
                    }

                    extraOverlays?.invoke()
                }
            }
        }
    }
}

@Composable
private fun AboutAmbientHalo(
    primaryColor: Color,
    isDark: Boolean,
    topCenterOffsetY: Dp,
    scrollProgressProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val peakAlpha = if (isDark) 0.24f else 0.18f
    val midAlpha = if (isDark) 0.10f else 0.07f
    val topCenterY = with(LocalDensity.current) { topCenterOffsetY.toPx() }

    Canvas(
        modifier = modifier.graphicsLayer {
            val progress = scrollProgressProvider()
            alpha = (1f - progress * 0.9f).coerceIn(0f, 1f)
            translationY = -progress * 48f
        },
    ) {
        val radius = (size.width * 0.68f).coerceIn(220.dp.toPx(), 380.dp.toPx())
        val center = Offset(x = size.width * 0.5f, y = topCenterY)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to primaryColor.copy(alpha = peakAlpha),
                    0.46f to primaryColor.copy(alpha = midAlpha),
                    1.0f to Color.Transparent,
                ),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AboutHeroStage(
    appIconBitmap: ImageBitmap?,
    versionName: String,
    versionCode: Int,
    foundUpdateVersionName: String?,
    iconTapCount: Int,
    onIconTap: () -> Unit,
    onIconPositioned: (Offset) -> Unit,
    onCopyVersion: () -> Unit,
    onOpenUpdateSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = NexioTheme.isDark
    val iconShape = remember { ContinuousRoundedRectangle(24.dp) }
    val primaryColor = NexioTheme.colorScheme.primary
    val auraActive = iconTapCount in 3..6
    val borderColor = if (auraActive) {
        primaryColor.copy(alpha = if (isDark) 0.56f else 0.42f)
    } else {
        NexioTheme.colorScheme.outline.copy(alpha = if (isDark) 0.28f else 0.16f)
    }
    val iconPulse = remember { Animatable(1f) }
    LaunchedEffect(iconTapCount) {
        if (iconTapCount in 3..6) {
            iconPulse.snapTo(1.09f)
            iconPulse.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    Column(
        modifier = modifier.padding(top = 18.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot()
                    onIconPositioned(
                        Offset(
                            x = pos.x + coords.size.width / 2f,
                            y = pos.y + coords.size.height / 2f,
                        ),
                    )
                }
                .graphicsLayer {
                    val s = iconPulse.value
                    scaleX = s
                    scaleY = s
                }
                .shadow(
                    elevation = when {
                        auraActive -> 20.dp
                        isDark -> 14.dp
                        else -> 10.dp
                    },
                    shape = iconShape,
                    ambientColor = primaryColor.copy(alpha = if (auraActive) 0.48f else 0.24f),
                    spotColor = primaryColor.copy(alpha = if (auraActive) 0.54f else 0.28f),
                )
                .clip(iconShape)
                .background(NexioTheme.colorScheme.surfaceContainer)
                .border(
                    width = if (auraActive) 1.25.dp else 0.75.dp,
                    color = borderColor,
                    shape = iconShape,
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onIconTap,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (appIconBitmap != null) {
                Image(
                    bitmap = appIconBitmap,
                    contentDescription = stringResource(Res.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    primaryColor,
                                    primaryColor.copy(alpha = 0.72f),
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = "拾光",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        NexioText(
            text = stringResource(Res.string.app_name),
            style = NexioTheme.textStyles.title2.copy(
                fontSize = 22.sp,
                letterSpacing = (-0.3).sp,
            ),
            fontWeight = FontWeight.Bold,
            color = NexioTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(6.dp))

        NexioText(
            text = "面向南京信息工程大学（NUIST）的课表与校园信息工具",
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp),
        )

        Spacer(modifier = Modifier.height(16.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AboutMetaPill(
                text = "v$versionName ($versionCode)",
                highlight = foundUpdateVersionName == null,
                tabularNumbers = true,
                onClick = onCopyVersion,
            )
            foundUpdateVersionName?.let { found ->
                AboutMetaPill(
                    text = "新版本 $found ↑",
                    highlight = true,
                    tabularNumbers = true,
                    onClick = onOpenUpdateSheet,
                )
            }
            AboutMetaPill(text = "AGPL-3.0")
        }

        AnimatedVisibility(
            visible = auraActive,
            enter = fadeIn(tween(150)) + expandVertically(),
            exit = fadeOut(tween(150)) + shrinkVertically(),
        ) {
            Box(modifier = Modifier.padding(top = 10.dp)) {
                AboutMetaPill(
                    text = stringResource(Res.string.about_easter_egg_tap_hint, (7 - iconTapCount).coerceAtLeast(1)),
                    highlight = true,
                    tabularNumbers = true,
                )
            }
        }
    }
}

@Composable
private fun AboutMetaPill(
    text: String,
    highlight: Boolean = false,
    tabularNumbers: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val pillShape = remember { ContinuousRoundedRectangle(11.dp) }
    val baseModifier = Modifier
        .clip(pillShape)
        .background(
            if (highlight) NexioTheme.colorScheme.primary.copy(alpha = 0.13f)
            else NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
        )
        .border(
            width = 0.5.dp,
            color = if (highlight) {
                NexioTheme.colorScheme.primary.copy(alpha = 0.24f)
            } else {
                NexioTheme.colorScheme.outline.copy(alpha = 0.14f)
            },
            shape = pillShape,
        )
    val clickableMod = if (onClick != null) {
        baseModifier.pressSpringClickable(
            pressedScale = 0.94f,
            hapticOnClick = true,
            onClick = onClick,
        )
    } else {
        baseModifier
    }
    Box(
        modifier = clickableMod.padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = if (tabularNumbers) {
                NexioTheme.textStyles.footnote1.withTabularNumbers()
            } else {
                NexioTheme.textStyles.footnote1
            },
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
            color = if (highlight) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun AboutRepoOptionRow(
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit,
) {
    val shape = remember { ContinuousRoundedRectangle(14.dp) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(NexioTheme.colorScheme.surfaceContainer)
            .pressSpringClickable(
                pressedScale = 0.97f,
                hapticOnClick = true,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        NexioText(
            text = "$title · $badge",
            style = NexioTheme.textStyles.body2,
            fontWeight = FontWeight.SemiBold,
            color = NexioTheme.colorScheme.onSurface,
        )
        NexioText(
            text = subtitle,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun AboutStatementBlock(
    title: String,
    body: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        NexioText(
            text = title,
            style = NexioTheme.textStyles.body2,
            fontWeight = FontWeight.SemiBold,
            color = NexioTheme.colorScheme.onSurface,
        )
        NexioText(
            text = body,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}
