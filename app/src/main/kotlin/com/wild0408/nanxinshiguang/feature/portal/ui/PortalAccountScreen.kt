package com.wild0408.nanxinshiguang.feature.portal.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialImportResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalLoginResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import org.koin.compose.viewmodel.koinViewModel

private val PasskeyValidGreen = Color(0xFF2E9E5B)

private enum class VerifyBadgeState {
    IDLE,
    VERIFIED,
    INVALID,
    NETWORK_ERROR,
}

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
    val context = LocalContext.current

    var verifyBadge by remember { mutableStateOf(VerifyBadgeState.IDLE) }
    var verifyDetail by remember { mutableStateOf<String?>(null) }
    var showUnbindDialog by remember { mutableStateOf(false) }
    var showQrScanSheet by remember { mutableStateOf(false) }
    var showPortalBindSheet by remember { mutableStateOf(false) }
    var showExportPasswordDialog by remember { mutableStateOf(false) }
    var showImportPasswordDialog by remember { mutableStateOf(false) }
    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingImportBytes by remember { mutableStateOf<ByteArray?>(null) }
    val incomingPortalKey by com.wild0408.nanxinshiguang.core.platform.oem.ExternalFileImportBus
        .pendingPortalKeyBytes
        .collectAsStateWithLifecycle()

    androidx.compose.runtime.LaunchedEffect(incomingPortalKey) {
        if (incomingPortalKey != null) {
            val bytes = com.wild0408.nanxinshiguang.core.platform.oem.ExternalFileImportBus.consumePortalKeyBytes()
            if (bytes != null) {
                pendingImportBytes = bytes
                showImportPasswordDialog = true
                ToastManager.show("已接收外部密钥文件，请输入导出密码完成导入")
            }
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val bytes = pendingExportBytes
        pendingExportBytes = null
        if (uri != null && bytes != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            }.onSuccess {
                ToastManager.show("密钥文件已导出")
            }.onFailure {
                ToastManager.show("写出密钥文件失败")
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null) {
                pendingImportBytes = bytes
                showImportPasswordDialog = true
            } else {
                ToastManager.show("读取密钥文件失败")
            }
        }
    }

    DocumentPageScaffold(
        title = stringResource(R.string.title_portal_account),
        onBack = onBack,
        endAction = if (state is PortalBindingState.Bound) {
            { backdropAlpha, shadowAlpha, backdrop ->
                IconButton(
                    onClick = { showQrScanSheet = true },
                    backdrop = backdrop,
                    icon = ImageVector.vectorResource(R.drawable.qr_code_scanner_24px),
                    contentDescription = "扫码登录电脑端",
                    backdropAlpha = backdropAlpha,
                    shadowAlpha = shadowAlpha,
                )
            }
        } else {
            null
        },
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
                bottom = paddingValues.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. 校园数字身份通行证主卡
            item(key = "passport_card") {
                val primary = NexioTheme.colorScheme.primary
                Card(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    ) {
                        when (val s = state) {
                            PortalBindingState.Loading -> {
                                NexioText(
                                    text = stringResource(R.string.status_loading),
                                    style = NexioTheme.textStyles.body1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }

                            is PortalBindingState.Bound -> {
                                val displayId = s.bundle.studentId.orEmpty()
                                val displayName = profile?.name?.ifBlank { displayId } ?: displayId
                                val avatarChar = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "N"
                                val (badgeText, badgeColor) = when {
                                    verifying -> "验证中..." to primary
                                    verifyBadge == VerifyBadgeState.VERIFIED -> "通行密钥有效" to PasskeyValidGreen
                                    verifyBadge == VerifyBadgeState.INVALID -> "凭证已失效" to NexioTheme.colorScheme.error
                                    verifyBadge == VerifyBadgeState.NETWORK_ERROR -> "网络异常" to Color(0xFFE08A1E)
                                    else -> "免密已就绪" to PasskeyValidGreen
                                }

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(CircleShape)
                                                .background(primary.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            NexioText(
                                                text = avatarChar,
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = primary,
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                NexioText(
                                                    text = displayName,
                                                    style = NexioTheme.textStyles.title3,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = NexioTheme.colorScheme.onSurface,
                                                )
                                                Row(
                                                    modifier = Modifier
                                                        .clip(ContinuousRoundedRectangle(9.dp))
                                                        .background(badgeColor.copy(alpha = 0.14f))
                                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(badgeColor),
                                                    )
                                                    NexioText(
                                                        text = badgeText,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = badgeColor,
                                                    )
                                                }
                                            }
                                            NexioText(
                                                text = "学号 $displayId",
                                                style = NexioTheme.textStyles.body2,
                                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                            profile?.departmentName?.takeIf { it.isNotBlank() }?.let { dept ->
                                                NexioText(
                                                    text = dept,
                                                    style = NexioTheme.textStyles.footnote1,
                                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                                )
                                            }
                                        }
                                    }

                                    verifyDetail?.let { detail ->
                                        NexioText(
                                            text = detail,
                                            style = NexioTheme.textStyles.footnote1,
                                            color = if (verifyBadge == VerifyBadgeState.VERIFIED) PasskeyValidGreen else NexioTheme.colorScheme.error,
                                        )
                                    }

                                    // 卡片内嵌快捷验证条
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        NexioTextButton(
                                            text = if (verifying) "验证中..." else "验证通行密钥",
                                            onClick = {
                                                verifyDetail = null
                                                viewModel.verify { result ->
                                                    when (result) {
                                                        is PortalLoginResult.Success -> {
                                                            verifyBadge = VerifyBadgeState.VERIFIED
                                                            verifyDetail = "免密登录状态正常，已同步最新校园身份资料"
                                                        }
                                                        is PortalLoginResult.CredentialInvalid -> {
                                                            verifyBadge = VerifyBadgeState.INVALID
                                                            verifyDetail = result.message
                                                        }
                                                        is PortalLoginResult.NetworkError -> {
                                                            verifyBadge = VerifyBadgeState.NETWORK_ERROR
                                                            verifyDetail = result.message
                                                        }
                                                        is PortalLoginResult.LoginError -> {
                                                            verifyBadge = VerifyBadgeState.INVALID
                                                            verifyDetail = result.message
                                                        }
                                                        is PortalLoginResult.MultiFactorRequired -> {
                                                            verifyBadge = VerifyBadgeState.INVALID
                                                            verifyDetail = "新设备登录需要短信验证，请使用「重新绑定」完成一次验证"
                                                        }
                                                    }
                                                }
                                            },
                                            enabled = !verifying,
                                            primary = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        NexioTextButton(
                                            text = "重新绑定",
                                            onClick = { showPortalBindSheet = true },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }

                            else -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    NexioText(
                                        text = stringResource(R.string.portal_status_unbound),
                                        style = NexioTheme.textStyles.title3,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.onSurface,
                                    )
                                    NexioText(
                                        text = "绑定南信大统一身份认证通行密钥后，可本机免密码使用教务课表导入、成绩查询、劳动积分与宿舍电费服务。",
                                        style = NexioTheme.textStyles.body2,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        NexioTextButton(
                                            text = "绑定统一门户",
                                            onClick = { showPortalBindSheet = true },
                                            primary = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        NexioTextButton(
                                            text = "导入密钥恢复",
                                            onClick = { importFileLauncher.launch(arrayOf("application/json", "*/*")) },
                                            enabled = !transferring,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. 密钥安全与跨设备迁移
            item(key = "key_security") {
                SmallTitle(text = "密钥安全与跨设备迁移")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        NexioText(
                            text = "通行密钥仅加密存储在当前设备，不保存明文密码，亦不上传任何第三方服务器。",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                        if (state is PortalBindingState.Bound) {
                            ArrowPreference(
                                title = "导出加密密钥文件",
                                summary = if (transferring) "处理中..." else "使用 PBKDF2 + AES-GCM 口令加密导出",
                                enabled = !transferring,
                                onClick = { showExportPasswordDialog = true },
                            )
                        }
                        ArrowPreference(
                            title = "导入加密密钥文件",
                            summary = if (transferring) "处理中..." else "从其他设备导入已导出的通行密钥",
                            enabled = !transferring,
                            onClick = { importFileLauncher.launch(arrayOf("application/json", "*/*")) },
                        )
                    }
                }
            }

            // 3. 独立危险操作区（物理隔离防误触）
            if (state is PortalBindingState.Bound) {
                item(key = "danger_zone") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showUnbindDialog = true }
                                .padding(vertical = 15.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = "解除统一门户绑定",
                                style = NexioTheme.textStyles.body1,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }

    NexioConfirmDialog(
        show = showUnbindDialog,
        title = "解绑统一门户",
        summary = "解绑后将清除本机保存的通行密钥与学业概览缓存。",
        onConfirm = {
            viewModel.clear()
            verifyBadge = VerifyBadgeState.IDLE
            verifyDetail = null
            ToastManager.show("已解绑")
        },
        onDismiss = { showUnbindDialog = false },
    )

    NexioInputDialog(
        show = showExportPasswordDialog,
        title = "设置导出口令",
        label = "请输入加密口令",
        onConfirm = { pwd ->
            if (pwd.isBlank()) {
                ToastManager.show("口令不能为空")
                return@NexioInputDialog
            }
            viewModel.exportCredential(pwd) { bytes, fileName ->
                if (bytes != null) {
                    pendingExportBytes = bytes
                    exportFileLauncher.launch(fileName)
                } else {
                    ToastManager.show("导出失败")
                }
            }
        },
        onDismiss = { showExportPasswordDialog = false },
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
                            verifyBadge = VerifyBadgeState.IDLE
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
