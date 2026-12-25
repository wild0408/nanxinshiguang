package com.wild0408.nanxinshiguang.feature.portal.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.feature.portal.data.PORTAL_BACKUP_MIN_PASSWORD_LENGTH
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.qr_code_scanner_24px
import org.jetbrains.compose.resources.vectorResource
import com.haooz.softglass.shape.ContinuousCapsule

private val SharedPasskeyGreen = Color(0xFF2E9E5B)

enum class SharedVerifyBadgeState {
    IDLE,
    VERIFIED,
    INVALID,
    NETWORK_ERROR,
}

/**
 * 跨平台统一门户账户管理页（Desktop / iOS / HarmonyOS 共用）。
 */
@Composable
fun SharedPortalAccountContent(
    portalState: PortalBindingState,
    profile: PortalUserProfile?,
    verifying: Boolean,
    syncingSchedule: Boolean,
    verifyBadge: SharedVerifyBadgeState,
    verifyDetail: String?,
    supportsKeyFileTransfer: Boolean,
    onVerifyPasskey: () -> Unit,
    onOpenBind: () -> Unit,
    onSyncScheduleFromPortal: () -> Unit,
    onExportKeyWithPassword: ((password: String) -> Unit)? = null,
    onImportKeyFile: (() -> Unit)? = null,
    onUnbind: () -> Unit,
    onBack: () -> Unit,
    transferring: Boolean = false,
    showScheduleSyncSection: Boolean = true,
    onOpenCustomQrScanner: (() -> Unit)? = null,
    /**
     * 可选：由宿主注入共享运行时 [KtorPortalSession]（例如 `{ resolvedRuntime.portalSession }`），
     * 以复用同一 CookieJar；未注入时使用基于当前绑定凭据的共享 Ktor 会话兜底完成扫码登录确认。
     */
    portalSessionProvider: (() -> KtorPortalSession?)? = null,
    onQrLoginConfirmed: (() -> Unit)? = null,
) {
    var showUnbindDialog by remember { mutableStateOf(false) }
    var showExportPwdDialog by remember { mutableStateOf(false) }
    var showQrScanSheet by remember { mutableStateOf(false) }
    val platformHost = LocalPlatformUiHost.current
    val supportsQrScan = onOpenCustomQrScanner != null || platformHost.capabilities.supportsCameraQrScanner
    val openQrScanner: () -> Unit = {
        if (onOpenCustomQrScanner != null) onOpenCustomQrScanner() else showQrScanSheet = true
    }
    val boundBundle = (portalState as? PortalBindingState.Bound)?.bundle
    // 仅当宿主未注入共享会话且用户实际发起扫码时才创建兜底会话，避免额外 HttpClient 开销。
    val fallbackQrSession: Lazy<KtorPortalSession>? = remember(boundBundle) {
        boundBundle?.let { bundle ->
            lazy {
                createStandalonePortalQrSession(bundle)
            }
        }
    }

    DocumentPageScaffold(
        title = "统一门户账户",
        onBack = onBack,
        endAction = if (portalState is PortalBindingState.Bound && supportsQrScan) {
            { backdropAlpha, shadowAlpha, backdrop ->
                IconButton(
                    onClick = openQrScanner,
                    backdrop = backdrop,
                    icon = vectorResource(Res.drawable.qr_code_scanner_24px),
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
            item(key = "passport_card") {
                val primary = NexioTheme.colorScheme.primary
                Card(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    ) {
                        when (val s = portalState) {
                            PortalBindingState.Loading -> {
                                NexioText(
                                    text = "正在加载…",
                                    style = NexioTheme.textStyles.body1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }

                            is PortalBindingState.Bound -> {
                                val displayId = s.bundle.studentId.orEmpty().ifBlank { s.bundle.userId }
                                val displayName = profile?.name
                                    ?.trim()
                                    ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                    ?: displayId
                                val avatarChar = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "N"
                                val (badgeText, badgeColor) = when {
                                    verifying -> "验证中…" to primary
                                    verifyBadge == SharedVerifyBadgeState.VERIFIED -> "通行密钥有效" to SharedPasskeyGreen
                                    verifyBadge == SharedVerifyBadgeState.INVALID -> "凭证已失效" to NexioTheme.colorScheme.error
                                    verifyBadge == SharedVerifyBadgeState.NETWORK_ERROR -> "网络异常" to Color(0xFFE08A1E)
                                    else -> "免密已就绪" to SharedPasskeyGreen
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
                                                .clip(ContinuousCapsule)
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
                                                            .clip(ContinuousCapsule)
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
                                                    text = listOfNotNull(
                                                        dept,
                                                        profile.className.takeIf { it.isNotBlank() },
                                                    ).joinToString(" · "),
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
                                            color = if (verifyBadge == SharedVerifyBadgeState.VERIFIED) {
                                                SharedPasskeyGreen
                                            } else {
                                                NexioTheme.colorScheme.error
                                            },
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        NexioTextButton(
                                            text = if (verifying) "验证中…" else "验证通行密钥",
                                            onClick = onVerifyPasskey,
                                            enabled = !verifying,
                                            primary = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        NexioTextButton(
                                            text = "重新绑定",
                                            onClick = onOpenBind,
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
                                        text = "未绑定南信大统一门户",
                                        style = NexioTheme.textStyles.title3,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.onSurface,
                                    )
                                    NexioText(
                                        text = "绑定后免密使用课表导入、成绩查询与宿舍电费服务。",
                                        style = NexioTheme.textStyles.body2,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        NexioTextButton(
                                            text = "原生绑定门户",
                                            onClick = onOpenBind,
                                            primary = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (supportsKeyFileTransfer && onImportKeyFile != null) {
                                            NexioTextButton(
                                                text = "导入密钥文件",
                                                onClick = onImportKeyFile,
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
            }

            if (portalState is PortalBindingState.Bound) {
                if (showScheduleSyncSection) {
                    item(key = "portal_sync_actions") {
                        SmallTitle(text = "校园数据直连同步")
                        Card(modifier = Modifier.fillMaxWidth()) {
                            ArrowPreference(
                                title = if (syncingSchedule) "正在同步当前学期课表…" else "同步教务系统当前学期课表",
                                enabled = !syncingSchedule,
                                onClick = onSyncScheduleFromPortal,
                            )
                        }
                    }
                }

                if (supportsQrScan && onOpenCustomQrScanner == null) {
                    item(key = "portal_qr_login") {
                        SmallTitle(text = "电脑端登录")
                        Card(modifier = Modifier.fillMaxWidth()) {
                            ArrowPreference(
                                title = "扫码登录电脑端",
                                onClick = openQrScanner,
                            )
                        }
                    }
                }
            }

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
                        if (supportsKeyFileTransfer && portalState is PortalBindingState.Bound && onExportKeyWithPassword != null) {
                            ArrowPreference(
                                title = "导出加密密钥文件",
                                summary = if (transferring) "处理中…" else "使用 PBKDF2 + AES-GCM 口令加密导出",
                                enabled = !transferring,
                                onClick = { showExportPwdDialog = true },
                            )
                        }
                        if (supportsKeyFileTransfer && onImportKeyFile != null) {
                            ArrowPreference(
                                title = "导入加密密钥文件",
                                summary = if (transferring) "处理中…" else "从其他设备导入已导出的通行密钥",
                                enabled = !transferring,
                                onClick = onImportKeyFile,
                            )
                        }
                    }
                }
            }

            if (portalState is PortalBindingState.Bound) {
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
            showUnbindDialog = false
            onUnbind()
        },
        onDismiss = { showUnbindDialog = false },
    )

    if (onExportKeyWithPassword != null) {
        NexioInputDialog(
            show = showExportPwdDialog,
            title = "设置导出口令",
            label = "请输入加密口令",
            onConfirm = { pwd ->
                if (pwd.length < PORTAL_BACKUP_MIN_PASSWORD_LENGTH) {
                    ToastManager.show("口令至少需要 $PORTAL_BACKUP_MIN_PASSWORD_LENGTH 个字符")
                } else {
                    showExportPwdDialog = false
                    onExportKeyWithPassword(pwd)
                }
            },
            onDismiss = { showExportPwdDialog = false },
        )
    }

    SharedPortalQrScanSheet(
        show = showQrScanSheet,
        portalState = portalState,
        profile = profile,
        createSession = {
            portalSessionProvider?.invoke() ?: fallbackQrSession?.value
        },
        onDismiss = { showQrScanSheet = false },
        onConfirmed = { onQrLoginConfirmed?.invoke() },
    )
}
