package com.wild0408.nanxinshiguang.feature.portal.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.platform.oem.ExternalFileImportBus
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialImportResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalLoginResult
import org.koin.compose.viewmodel.koinViewModel

/**
 * Android 统一门户账户管理页薄壳：UI 统一收口至 `:ui-shared` 的 [SharedPortalAccountContent]，
 * 本文件仅负责绑定 Android ViewModel、外部密钥导入总线及原生 CameraX 扫码/WebView 兜底绑定弹层。
 */
@Composable
fun PortalAccountScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: PortalAccountViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val verifying by viewModel.verifying.collectAsStateWithLifecycle()
    val transferring by viewModel.transferring.collectAsStateWithLifecycle()
    val host = LocalPlatformUiHost.current

    var verifyBadge by remember { mutableStateOf(SharedVerifyBadgeState.IDLE) }
    var verifyDetail by remember { mutableStateOf<String?>(null) }
    var showQrScanSheet by remember { mutableStateOf(false) }
    var showPortalBindSheet by remember { mutableStateOf(false) }
    var showImportPasswordDialog by remember { mutableStateOf(false) }
    var pendingImportBytes by remember { mutableStateOf<ByteArray?>(null) }

    val incomingPortalKey by ExternalFileImportBus.pendingPortalKeyBytes.collectAsStateWithLifecycle()
    LaunchedEffect(incomingPortalKey) {
        if (incomingPortalKey != null) {
            val bytes = ExternalFileImportBus.consumePortalKeyBytes()
            if (bytes != null) {
                pendingImportBytes = bytes
                showImportPasswordDialog = true
                ToastManager.show("已接收外部密钥文件，请输入导出密码完成导入")
            }
        }
    }

    fun pickImportKeyFile() {
        val started = host.pickFileBytes { bytes ->
            if (bytes != null) {
                pendingImportBytes = bytes
                showImportPasswordDialog = true
            } else {
                ToastManager.show("导入已取消或文件不可读")
            }
        }
        if (!started) ToastManager.show("无法打开文件选择器")
    }

    SharedPortalAccountContent(
        portalState = state,
        profile = profile,
        verifying = verifying,
        syncingSchedule = false,
        verifyBadge = verifyBadge,
        verifyDetail = verifyDetail,
        supportsKeyFileTransfer = true,
        transferring = transferring,
        showScheduleSyncSection = false,
        onOpenCustomQrScanner = { showQrScanSheet = true },
        onVerifyPasskey = {
            verifyDetail = null
            viewModel.verify { result ->
                when (result) {
                    is PortalLoginResult.Success -> {
                        verifyBadge = SharedVerifyBadgeState.VERIFIED
                        verifyDetail = "免密登录状态正常，已同步最新校园身份资料"
                    }
                    is PortalLoginResult.CredentialInvalid -> {
                        verifyBadge = SharedVerifyBadgeState.INVALID
                        verifyDetail = result.message
                    }
                    is PortalLoginResult.NetworkError -> {
                        verifyBadge = SharedVerifyBadgeState.NETWORK_ERROR
                        verifyDetail = result.message
                    }
                    is PortalLoginResult.LoginError -> {
                        verifyBadge = SharedVerifyBadgeState.INVALID
                        verifyDetail = result.message
                    }
                    is PortalLoginResult.MultiFactorRequired -> {
                        verifyBadge = SharedVerifyBadgeState.INVALID
                        verifyDetail = "新设备登录需要短信验证，请使用「重新绑定」完成一次验证"
                    }
                }
            }
        },
        onOpenBind = { showPortalBindSheet = true },
        onSyncScheduleFromPortal = { onNavigate(Destination.CourseTableConversion) },
        onExportKeyWithPassword = { pwd ->
            viewModel.exportCredential(pwd) { bytes, fileName ->
                if (bytes != null) {
                    val started = host.saveFileBytes(fileName, bytes) { saved ->
                        ToastManager.show(if (saved) "密钥文件已导出" else "导出已取消或写入失败")
                    }
                    if (!started) ToastManager.show("无法打开文件选择器")
                } else {
                    ToastManager.show("导出失败")
                }
            }
        },
        onImportKeyFile = ::pickImportKeyFile,
        onUnbind = {
            viewModel.clear()
            verifyBadge = SharedVerifyBadgeState.IDLE
            verifyDetail = null
            ToastManager.show("已解绑")
        },
        onBack = onBack,
    )

    NexioInputDialog(
        show = showImportPasswordDialog,
        title = "输入导入口令",
        label = "请输入加密密钥文件的口令",
        onConfirm = { pwd ->
            val bytes = pendingImportBytes
            pendingImportBytes = null
            if (bytes != null && pwd.isNotBlank()) {
                viewModel.importCredential(bytes, pwd) { result ->
                    when (result) {
                        is PortalCredentialImportResult.Success -> {
                            verifyBadge = SharedVerifyBadgeState.IDLE
                            verifyDetail = null
                            ToastManager.show("密钥导入成功")
                        }
                        is PortalCredentialImportResult.WrongPassword -> ToastManager.show("口令错误或文件已损坏")
                        is PortalCredentialImportResult.Invalid -> ToastManager.show(result.message)
                    }
                }
            }
        },
        onDismiss = {
            pendingImportBytes = null
            showImportPasswordDialog = false
        },
    )

    PortalBindScreen(
        onBack = { showPortalBindSheet = false },
        onCompleted = { showPortalBindSheet = false },
        presentation = PortalBindPresentation.Sheet,
        show = showPortalBindSheet,
    )

    PortalQrScanBottomSheet(
        show = showQrScanSheet,
        onDismiss = { showQrScanSheet = false },
    )
}
