package com.wild0408.nanxinshiguang.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.BuildConfig
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.model.UpdateSource
import com.wild0408.nanxinshiguang.data.portal.OnboardingBackgroundSyncer
import com.wild0408.nanxinshiguang.tool.UpdateChannelSpec
import org.koin.compose.koinInject
import com.wild0408.nanxinshiguang.tool.UpdateDownloadState
import com.wild0408.nanxinshiguang.tool.UpdateStatus
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.ui.components.ToastManager
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.main.SettingsViewModel

private const val REPO_URL = "https://github.com/wild0408/nanxinshiguang"
private const val GITEE_REPO_URL = "https://gitee.com/anonymous-001/nanxinshiguang"
private const val ISSUES_URL = "https://github.com/wild0408/nanxinshiguang/issues"
private const val UPSTREAM_URL = "https://github.com/ShiGuangSchedule/shiguangschedule"
private const val NEXIOUI_URL = "https://github.com/HaoZai000/NexioUI"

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
    val updateSource = uiState.appSettings.updateSource
    val channelSpec = remember(updateSource) { UpdateChannelSpec.forSource(updateSource) }
    val context = LocalContext.current
    val onboardingSyncer: OnboardingBackgroundSyncer = koinInject()
    val triggerApkInstall = rememberApkInstallerTrigger()
    var tapCount by remember { mutableIntStateOf(0) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var pendingManualOpen by remember { mutableStateOf(false) }
    var autoInstallOnReady by remember { mutableStateOf(false) }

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
        com.wild0408.nanxinshiguang.platform.oem.SystemShareAndClipboard.copyText(
            context = context,
            label = label,
            text = text,
            sensitive = label == "diagnostics",
        )
        ToastManager.show(toast)
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    DocumentPageScaffold(
        title = stringResource(R.string.item_more_options),
        onBack = onBack,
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
                bottom = paddingValues.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. 品牌身份主卡
            item(key = "app_header") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val appIconBitmap = remember(context) {
                            runCatching {
                                context.packageManager.getApplicationIcon(context.packageName)
                                    .toBitmap(width = 256, height = 256)
                                    .asImageBitmap()
                            }.getOrNull()
                        }
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(NexioTheme.colorScheme.surfaceContainer)
                                .pressSpringClickable(
                                    pressedScale = 0.90f,
                                    hapticOnClick = true,
                                    onClick = {
                                        if (uiState.appSettings.developerModeEnabled) return@pressSpringClickable
                                        tapCount++
                                        val remaining = 7 - tapCount
                                        when {
                                            remaining <= 0 -> {
                                                viewModel.onDeveloperModeChanged(true)
                                                ToastManager.show("已开启开发者模式")
                                            }
                                            remaining in 1..3 -> {
                                                ToastManager.show("再轻触 $remaining 次开启开发者模式")
                                            }
                                        }
                                    },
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

                        Spacer(modifier = Modifier.height(14.dp))

                        NexioText(
                            text = stringResource(R.string.app_name),
                            style = NexioTheme.textStyles.title3,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )

                        Spacer(modifier = Modifier.height(5.dp))

                        NexioText(
                            text = "面向南京信息工程大学（NUIST）的课表与校园信息工具",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AboutMetaPill(
                                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                highlight = updateStatus !is UpdateStatus.Found,
                                onClick = {
                                    copyText(
                                        label = "version",
                                        text = "南信拾光 v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                        toast = "已复制版本号",
                                    )
                                },
                            )
                            (updateStatus as? UpdateStatus.Found)?.let { found ->
                                AboutMetaPill(
                                    text = "新版本 ${found.versionName} ↑",
                                    highlight = true,
                                    onClick = { showUpdateSheet = true },
                                )
                            }
                            AboutMetaPill(text = "AGPL-3.0")
                            AboutMetaPill(text = "Android ${Build.VERSION.RELEASE}")
                        }
                    }
                }
            }

            // 2. 软件更新（独立分组，内嵌实时状态横幅）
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

                    SwitchPreference(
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

            // 3. 仓库与反馈
            item(key = "community_and_feedback") {
                SmallTitle(text = "仓库与反馈")
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "Gitee 镜像仓库",
                        summary = UpdateChannelSpec.GITEE.repoPath,
                        onClick = { openExternalUrl(GITEE_REPO_URL) },
                    )
                    ArrowPreference(
                        title = "GitHub 开源仓库",
                        summary = UpdateChannelSpec.GITHUB.repoPath,
                        onClick = { openExternalUrl(REPO_URL) },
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
                            onboardingSyncer.resetForReplay()
                            onBack()
                            viewModel.requestReplayOnboarding()
                        },
                    )
                    ArrowPreference(
                        title = "复制诊断信息",
                        summary = "一键复制版本、机型与系统信息便于反馈定位",
                        onClick = {
                            val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
                            val rom = com.wild0408.nanxinshiguang.platform.oem.RomDetector.current()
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

            // 4. 开源与致谢（AGPL-3.0 & 上游 Apache-2.0 NOTICE）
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

            // 5. 隐私与免责声明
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

            // 6. 开发者选项（渐进披露）
            item(key = "dev_mode") {
                AnimatedVisibility(
                    visible = uiState.appSettings.developerModeEnabled,
                    enter = fadeIn(tween(150)) + expandVertically(
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ),
                    exit = fadeOut(tween(100)) + shrinkVertically(
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallTitle(text = "开发者选项")
                        Card(modifier = Modifier.fillMaxWidth()) {
                            SwitchPreference(
                                checked = uiState.appSettings.developerModeEnabled,
                                onCheckedChange = viewModel::onDeveloperModeChanged,
                                title = "开发者模式",
                            )
                            ArrowPreference(
                                title = stringResource(R.string.item_time_schedule_management),
                                summary = "手动维护课表作息时间方案",
                                onClick = { onNavigate(Destination.TimeScheduleManagement) },
                            )
                            ArrowPreference(
                                title = stringResource(R.string.item_quick_actions),
                                summary = "一键调课与快捷批量删除",
                                onClick = { onNavigate(Destination.QuickActions) },
                            )
                        }
                    }
                }
            }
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
}

@Composable
private fun AboutMetaPill(
    text: String,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val baseModifier = Modifier
        .clip(RoundedCornerShape(10.dp))
        .background(
            if (highlight) NexioTheme.colorScheme.primary.copy(alpha = 0.12f)
            else NexioTheme.colorScheme.surfaceContainer,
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
        modifier = clickableMod.padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.footnote1,
            fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
            color = if (highlight) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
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
