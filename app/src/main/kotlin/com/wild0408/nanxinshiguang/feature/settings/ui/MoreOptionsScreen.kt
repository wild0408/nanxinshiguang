package com.wild0408.nanxinshiguang.feature.settings.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.haooz.nexioui.smalltitle.SmallTitle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topbarmaterial.LocalTopBarMaterial
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.BuildConfig
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.core.platform.oem.SystemShareAndClipboard
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveContentContainer
import com.wild0408.nanxinshiguang.core.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.components.rememberAdaptiveWindowMetrics
import com.wild0408.nanxinshiguang.core.ui.components.rememberScrollRecordPredicate
import com.wild0408.nanxinshiguang.core.ui.components.rememberTopSystemBarInset
import com.wild0408.nanxinshiguang.core.ui.components.withTabularNumbers
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateChannelSpec
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateDownloadState
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateSource
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateStatus
import kotlinx.coroutines.delay

private const val REPO_URL = "https://github.com/wild0408/nanxinshiguang"
private const val GITEE_REPO_URL = "https://gitee.com/anonymous-001/nanxinshiguang"
private const val ISSUES_URL = "https://github.com/wild0408/nanxinshiguang/issues"
private const val UPSTREAM_URL = "https://github.com/ShiGuangSchedule/shiguangschedule"
private const val NEXIOUI_URL = "https://github.com/HaoZai000/NexioUI"

private class IconAnchorRef(
    var centerInRoot: Offset? = null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoreOptionsScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: SettingsViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val updateStatus by viewModel.updateStatus.collectAsStateWithLifecycle()
    val downloadState by viewModel.updateDownloadState.collectAsStateWithLifecycle()
    val easterEggInsights by viewModel.easterEggInsights.collectAsStateWithLifecycle()
    val updateSource = uiState.appSettings.updateSource
    val channelSpec = remember(updateSource) { UpdateChannelSpec.forSource(updateSource) }
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val triggerApkInstall = rememberApkInstallerTrigger()

    var showUpdateSheet by remember { mutableStateOf(false) }
    var showRepoDialog by remember { mutableStateOf(false) }
    var pendingManualOpen by remember { mutableStateOf(false) }
    var autoInstallOnReady by remember { mutableStateOf(false) }
    var iconTapCount by remember { mutableIntStateOf(0) }
    var lastIconTapMs by remember { mutableLongStateOf(0L) }
    var showEasterEgg by remember { mutableStateOf(false) }
    val iconAnchorRef = remember { IconAnchorRef() }
    var easterEggAnchorCenter by remember { mutableStateOf<Offset?>(null) }

    LaunchedEffect(iconTapCount) {
        if (iconTapCount > 0) {
            delay(1700L)
            iconTapCount = 0
        }
    }

    fun onAppIconTap() {
        val now = System.currentTimeMillis()
        val nextCount = if (now - lastIconTapMs > 1600L) 1 else iconTapCount + 1
        lastIconTapMs = now
        when {
            nextCount >= 7 -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                iconTapCount = 0
                easterEggAnchorCenter = iconAnchorRef.centerInRoot
                viewModel.loadEasterEggInsights()
                showEasterEgg = true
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

    LaunchedEffect(updateStatus) {
        when (val status = updateStatus) {
            is UpdateStatus.Found -> {
                if (pendingManualOpen) {
                    pendingManualOpen = false
                    showUpdateSheet = true
                }
            }
            is UpdateStatus.Latest -> {
                pendingManualOpen = false
                val spec = UpdateChannelSpec.forSource(status.source)
                ToastManager.show("当前已是最新版本（v${BuildConfig.VERSION_NAME} · ${spec.displayName}）")
                viewModel.acknowledgeLatestUpdate()
            }
            is UpdateStatus.Error -> {
                pendingManualOpen = false
                ToastManager.show("${UpdateChannelSpec.forSource(status.source).displayName} 检查更新失败")
            }
            else -> Unit
        }
    }

    LaunchedEffect(downloadState) {
        val ready = downloadState as? UpdateDownloadState.ReadyToInstall
        if (ready != null && autoInstallOnReady) {
            autoInstallOnReady = false
            triggerApkInstall(ready.apkFilePath)
        } else if (downloadState is UpdateDownloadState.Failed) {
            autoInstallOnReady = false
        }
    }

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            ToastManager.show("无法打开链接")
        }
    }

    fun copyText(label: String, text: String, toast: String) {
        SystemShareAndClipboard.copyText(
            context = context,
            label = label,
            text = text,
            sensitive = label == "diagnostics",
        )
        ToastManager.show(toast)
    }

    val appIconBitmap = remember(context) {
        runCatching {
            context.packageManager.getApplicationIcon(context.packageName)
                .toBitmap(width = 256, height = 256)
                .asImageBitmap()
        }.getOrNull()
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
    val statusBarTop = rememberTopSystemBarInset()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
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
                    // Backdrop layer: edge-to-edge surface + ambient aura + foreground scrollable list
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
                                        mustRecord = rememberScrollRecordPredicate(scrollBehavior, pageOverScroll),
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
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                        ) {
                            AdaptiveContentContainer(metrics = windowMetrics) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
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
                                    // 1. 品牌 Hero 舞台（零重组视差缩放与渐隐，胶囊原生可点）
                                    item(key = "hero_stage") {
                                        AboutHeroStage(
                                            appIconBitmap = appIconBitmap,
                                            updateStatus = updateStatus,
                                            iconTapCount = iconTapCount,
                                            onIconTap = ::onAppIconTap,
                                            onIconPositioned = { center ->
                                                iconAnchorRef.centerInRoot = center
                                            },
                                            onCopyVersion = {
                                                copyText(
                                                    label = "version",
                                                    text = "南信拾光 v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                                    toast = "已复制版本号",
                                                )
                                            },
                                            onOpenUpdateSheet = { showUpdateSheet = true },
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

                                    // 2. 软件更新（内嵌实时状态横幅）
                                    item(key = "software_update") {
                                        val isDownloadBusy = downloadState is UpdateDownloadState.Downloading ||
                                            downloadState is UpdateDownloadState.Verifying
                                        val hasBanner = updateStatus is UpdateStatus.Found ||
                                            updateStatus is UpdateStatus.Error ||
                                            downloadState is UpdateDownloadState.Downloading ||
                                            downloadState is UpdateDownloadState.ReadyToInstall

                                        SmallTitle(text = "软件更新")
                                        Card(modifier = Modifier.fillMaxWidth()) {
                                            AnimatedVisibility(
                                                visible = hasBanner,
                                                enter = fadeIn(tween(180)) + expandVertically(),
                                                exit = fadeOut(tween(120)) + shrinkVertically(),
                                            ) {
                                                Column {
                                                    UpdateInlineStatusBanner(
                                                        updateStatus = updateStatus,
                                                        downloadState = downloadState,
                                                        onOpenSheet = { showUpdateSheet = true },
                                                        onInstallApk = { triggerApkInstall(it) },
                                                        onOpenFallbackUrl = { openExternalUrl(it) },
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 16.dp)
                                                            .height(0.5.dp)
                                                            .background(NexioTheme.colorScheme.outline.copy(alpha = 0.16f)),
                                                    )
                                                }
                                            }

                                            NexioSwitchPreference(
                                                checked = uiState.appSettings.autoCheckUpdateEnabled,
                                                onCheckedChange = viewModel::onAutoCheckUpdateEnabledChanged,
                                                title = stringResource(R.string.item_auto_check_update),
                                                summary = "启动时每 24 小时静默检查新版本并提示",
                                            )
                                            OverlayDropdownMenu(
                                                title = stringResource(R.string.item_update_source),
                                                summary = when (updateSource) {
                                                    UpdateSource.GITEE -> "国内直连稳定（推荐）"
                                                    UpdateSource.GITHUB -> "GitHub 官方发布源"
                                                },
                                                enabled = updateStatus !is UpdateStatus.Checking && !isDownloadBusy,
                                                entry = DropdownEntry(
                                                    items = UpdateSource.entries.map { source ->
                                                        DropdownItem(
                                                            text = stringResource(source.labelRes),
                                                            selected = updateSource == source,
                                                            onClick = { viewModel.onUpdateSourceChanged(source) },
                                                        )
                                                    },
                                                ),
                                            )
                                            ArrowPreference(
                                                title = stringResource(R.string.action_check_update),
                                                summary = when {
                                                    updateStatus is UpdateStatus.Checking -> "正在通过 ${channelSpec.displayName} 检查更新…"
                                                    downloadState is UpdateDownloadState.Verifying -> "正在校验安装包 SHA-256…"
                                                    updateStatus is UpdateStatus.Found -> "已发现 ${(updateStatus as UpdateStatus.Found).versionName} · 轻触打开更新面板"
                                                    else -> "当前 v${BuildConfig.VERSION_NAME} · 通过 ${channelSpec.displayName} 检查"
                                                },
                                                enabled = updateStatus !is UpdateStatus.Checking,
                                                onClick = {
                                                    if (updateStatus is UpdateStatus.Found) {
                                                        showUpdateSheet = true
                                                    } else {
                                                        pendingManualOpen = true
                                                        viewModel.checkForUpdate(currentVersionName = BuildConfig.VERSION_NAME)
                                                    }
                                                },
                                            )
                                        }
                                    }

                                    // 3. 探索与支持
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
                                                onClick = { openExternalUrl(ISSUES_URL) },
                                            )
                                            ArrowPreference(
                                                title = "重温欢迎引导",
                                                summary = "体验初次启动的液态玻璃引导流、快捷权限与材质预览",
                                                onClick = {
                                                    onBack()
                                                    viewModel.requestReplayOnboarding()
                                                },
                                            )
                                            ArrowPreference(
                                                title = stringResource(R.string.item_system_diagnostics),
                                                summary = stringResource(R.string.item_system_diagnostics_summary),
                                                onClick = { onNavigate(Destination.SystemDiagnostics) },
                                            )
                                            ArrowPreference(
                                                title = "复制诊断信息",
                                                summary = "一键复制版本、机型与系统信息便于反馈定位",
                                                onClick = {
                                                    val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
                                                    val rom = RomDetector.current()
                                                    val info = buildString {
                                                        appendLine("应用：南信拾光 v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                                                        appendLine("系统：Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${rom.formattedLabel}")
                                                        appendLine("设备：${Build.MANUFACTURER} ${Build.MODEL}")
                                                        if (abi.isNotBlank()) append("ABI：$abi")
                                                    }
                                                    copyText("diagnostics", info, "已复制诊断信息")
                                                },
                                            )
                                        }
                                    }

                                    // 4. 开源与致谢
                                    item(key = "open_source_credits") {
                                        SmallTitle(text = "开源与致谢")
                                        Card(modifier = Modifier.fillMaxWidth()) {
                                            ArrowPreference(
                                                title = "上游项目 · 拾光课程表",
                                                summary = "基于 ShiGuangSchedule 二次开发 · Apache-2.0",
                                                onClick = { openExternalUrl(UPSTREAM_URL) },
                                            )
                                            ArrowPreference(
                                                title = "界面与玻璃渲染 · NexioUI & SoftGlass",
                                                summary = "HaoZai000/NexioUI · Apache-2.0",
                                                onClick = { openExternalUrl(NEXIOUI_URL) },
                                            )
                                            ArrowPreference(
                                                title = stringResource(R.string.item_open_source_licenses),
                                                summary = "查看全部第三方开源组件与许可协议",
                                                onClick = { onNavigate(Destination.OpenSourceLicenses) },
                                            )
                                        }
                                    }

                                    // 5. 隐私与声明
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

                                    // 6. 极简版权脚注
                                    item(key = "footer") {
                                        NexioText(
                                            text = "南信拾光 · AGPL-3.0 · Android ${Build.VERSION.RELEASE}",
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

                    // 透明渐显顶栏：Hero 区域完全通透，滑过 Hero 后平滑显现小标题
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
                                title = stringResource(R.string.item_about_app),
                                largeTitle = stringResource(R.string.item_about_app),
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
                                        contentDescription = stringResource(R.string.a11y_back),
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

                    // 开源仓库镜像选择弹窗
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
                                subtitle = UpdateChannelSpec.GITHUB.repoPath,
                                badge = "官方源",
                                onClick = {
                                    showRepoDialog = false
                                    openExternalUrl(REPO_URL)
                                },
                            )
                            AboutRepoOptionRow(
                                title = "Gitee 国内镜像",
                                subtitle = UpdateChannelSpec.GITEE.repoPath,
                                badge = "国内直连",
                                onClick = {
                                    showRepoDialog = false
                                    openExternalUrl(GITEE_REPO_URL)
                                },
                            )
                        }
                    }

                    // 发现新版本底部弹窗（固定底部操作坞 + 结构化更新日志）
                    val update = updateStatus as? UpdateStatus.Found
                    UpdateFoundBottomSheet(
                        show = showUpdateSheet,
                        update = update,
                        downloadState = downloadState,
                        statusBarTop = statusBarTop,
                        navBarBottom = navBarBottom,
                        onDismiss = { showUpdateSheet = false },
                        onStartDownload = { forceRedownload ->
                            if (update != null) {
                                autoInstallOnReady = true
                                viewModel.startUpdateDownload(update, forceRedownload = forceRedownload)
                            }
                        },
                        onCancelDownload = {
                            autoInstallOnReady = false
                            viewModel.cancelUpdateDownload()
                        },
                        onInstallApk = { triggerApkInstall(it) },
                        onOpenUrl = { openExternalUrl(it) },
                        onCopyText = { label, text, toast -> copyText(label, text, toast) },
                        onIgnoreVersion = { version ->
                            showUpdateSheet = false
                            viewModel.ignoreUpdateVersion(version)
                            ToastManager.show("已忽略 $version")
                        },
                    )

                    if (showEasterEgg) {
                        AboutEasterEggOverlay(
                            insights = easterEggInsights,
                            anchorCenterInRoot = easterEggAnchorCenter,
                            onDismiss = { showEasterEgg = false },
                        )
                    }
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
    updateStatus: UpdateStatus,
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
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Image(
                    painter = painterResource(R.mipmap.ic_launcher),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        NexioText(
            text = stringResource(R.string.app_name),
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
                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                highlight = updateStatus !is UpdateStatus.Found,
                tabularNumbers = true,
                onClick = onCopyVersion,
            )
            (updateStatus as? UpdateStatus.Found)?.let { found ->
                AboutMetaPill(
                    text = "新版本 ${found.versionName} ↑",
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
                    text = stringResource(R.string.about_easter_egg_tap_hint, (7 - iconTapCount).coerceAtLeast(1)),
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
