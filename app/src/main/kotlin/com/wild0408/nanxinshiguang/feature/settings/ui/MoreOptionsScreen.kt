package com.wild0408.nanxinshiguang.feature.settings.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.BuildConfig
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.core.platform.oem.SystemShareAndClipboard
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.rememberTopSystemBarInset
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateChannelSpec
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateDownloadState
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateSource
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateStatus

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
    val triggerApkInstall = rememberApkInstallerTrigger()

    var showUpdateSheet by remember { mutableStateOf(false) }
    var pendingManualOpen by remember { mutableStateOf(false) }
    var autoInstallOnReady by remember { mutableStateOf(false) }
    var showEasterEgg by remember { mutableStateOf(false) }
    var easterEggAnchorCenter by remember { mutableStateOf<Offset?>(null) }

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
            context.packageManager.getApplicationIcon(context.applicationInfo)
        }.getOrElse {
            context.packageManager.defaultActivityIcon
        }.toBitmap(width = 256, height = 256).asImageBitmap()
    }

    val diagnosticsText = remember {
        val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        val rom = RomDetector.current()
        buildString {
            appendLine("应用：南信拾光 v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("系统：Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${rom.formattedLabel}")
            appendLine("设备：${Build.MANUFACTURER} ${Build.MODEL}")
            if (abi.isNotBlank()) append("ABI：$abi")
        }
    }

    val isDownloadBusy = downloadState is UpdateDownloadState.Downloading ||
        downloadState is UpdateDownloadState.Verifying
    val hasBanner = updateStatus is UpdateStatus.Found ||
        updateStatus is UpdateStatus.Error ||
        downloadState is UpdateDownloadState.Downloading ||
        downloadState is UpdateDownloadState.ReadyToInstall
    val foundUpdate = updateStatus as? UpdateStatus.Found
    val checkSummary = when {
        updateStatus is UpdateStatus.Checking -> "正在通过 ${channelSpec.displayName} 检查更新…"
        downloadState is UpdateDownloadState.Verifying -> "正在校验安装包 SHA-256…"
        foundUpdate != null -> "已发现 ${foundUpdate.versionName} · 轻触打开更新面板"
        else -> "当前 v${BuildConfig.VERSION_NAME} · 通过 ${channelSpec.displayName} 检查"
    }

    val statusBarTop = rememberTopSystemBarInset()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    MoreOptionsContent(
        state = MoreOptionsContentState(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            platformFooterLabel = "Android ${Build.VERSION.RELEASE}",
            diagnosticsText = diagnosticsText,
            showUpdateSection = true,
            autoCheckUpdateEnabled = uiState.appSettings.autoCheckUpdateEnabled,
            updateSource = when (updateSource) {
                UpdateSource.GITEE -> SharedUpdateSource.GITEE
                UpdateSource.GITHUB -> SharedUpdateSource.GITHUB
            },
            foundUpdateVersionName = foundUpdate?.versionName,
            isCheckingUpdate = updateStatus is UpdateStatus.Checking,
            isDownloadBusy = isDownloadBusy,
            checkUpdateSummary = checkSummary,
            hasUpdateBanner = hasBanner,
            showReplayOnboarding = true,
            showSystemDiagnostics = true,
            showOpenSourceLicenses = true,
            easterEggEnabled = true,
        ),
        actions = MoreOptionsContentActions(
            onAutoCheckUpdateEnabledChanged = viewModel::onAutoCheckUpdateEnabledChanged,
            onUpdateSourceChanged = { src ->
                viewModel.onUpdateSourceChanged(
                    when (src) {
                        SharedUpdateSource.GITEE -> UpdateSource.GITEE
                        SharedUpdateSource.GITHUB -> UpdateSource.GITHUB
                    },
                )
            },
            onCheckOrOpenUpdate = {
                if (updateStatus is UpdateStatus.Found) {
                    showUpdateSheet = true
                } else {
                    pendingManualOpen = true
                    viewModel.checkForUpdate(currentVersionName = BuildConfig.VERSION_NAME)
                }
            },
            onOpenUpdateSheet = { showUpdateSheet = true },
            onReplayOnboarding = {
                onBack()
                viewModel.requestReplayOnboarding()
            },
            onOpenSystemDiagnostics = { onNavigate(Destination.SystemDiagnostics) },
            onOpenSourceLicenses = { onNavigate(Destination.OpenSourceLicenses) },
            onTriggerEasterEgg = { anchor ->
                easterEggAnchorCenter = anchor
                viewModel.loadEasterEggInsights()
                showEasterEgg = true
            },
        ),
        onBack = onBack,
        appIconBitmap = appIconBitmap,
        updateBannerSlot = {
            UpdateInlineStatusBanner(
                updateStatus = updateStatus,
                downloadState = downloadState,
                onOpenSheet = { showUpdateSheet = true },
                onInstallApk = { triggerApkInstall(it) },
                onOpenFallbackUrl = { openExternalUrl(it) },
            )
        },
        extraOverlays = {
            UpdateFoundBottomSheet(
                show = showUpdateSheet,
                update = foundUpdate,
                downloadState = downloadState,
                statusBarTop = statusBarTop,
                navBarBottom = navBarBottom,
                onDismiss = { showUpdateSheet = false },
                onStartDownload = { forceRedownload ->
                    if (foundUpdate != null) {
                        autoInstallOnReady = true
                        viewModel.startUpdateDownload(foundUpdate, forceRedownload = forceRedownload)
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
        },
    )
}
