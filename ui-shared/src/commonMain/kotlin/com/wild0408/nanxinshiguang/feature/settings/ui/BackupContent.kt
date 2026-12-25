package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.foundation.background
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
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioPasswordTextField
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.item_backup_and_restore
import org.jetbrains.compose.resources.stringResource
import com.haooz.softglass.shape.ContinuousCapsule

private val BackupConnectedGreen = Color(0xFF2E9E5B)

sealed interface BackupTestStatus {
    data object Idle : BackupTestStatus
    data object Success : BackupTestStatus
    data class Error(val message: String) : BackupTestStatus
}

@Immutable
data class BackupContentUiState(
    val baseUrl: String = "",
    val username: String = "",
    val rootPath: String = "ShiguangSchedule",
    val hasSavedPassword: Boolean = false,
    val isTesting: Boolean = false,
    val isBusy: Boolean = false,
    val testStatus: BackupTestStatus = BackupTestStatus.Idle,
)

@Immutable
data class BackupContentActions(
    val onTestConnection: (baseUrl: String, username: String, password: String, rootPath: String) -> Unit = { _, _, _, _ -> },
    val onDisconnect: () -> Unit = {},
    val onBackupToWebDav: () -> Unit = {},
    val onRestoreFromWebDav: () -> Unit = {},
)

@Composable
fun BackupContent(
    uiState: BackupContentUiState,
    actions: BackupContentActions,
    onBack: () -> Unit,
) {
    var baseUrl by remember(uiState.baseUrl) { mutableStateOf(uiState.baseUrl) }
    var username by remember(uiState.username) { mutableStateOf(uiState.username) }
    var password by remember { mutableStateOf("") }
    var rootPath by remember(uiState.rootPath) { mutableStateOf(uiState.rootPath) }
    var showRestoreConfirm by remember { mutableStateOf(false) }

    val isConfigured = uiState.baseUrl.isNotBlank() && uiState.hasSavedPassword

    DocumentPageScaffold(
        title = stringResource(Res.string.item_backup_and_restore),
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
                bottom = paddingValues.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "webdav_status") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(ContinuousCapsule)
                                .background(
                                    if (isConfigured) BackupConnectedGreen
                                    else NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.45f),
                                ),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            NexioText(
                                text = if (isConfigured) "WebDAV 云端已配置" else "尚未配置 WebDAV",
                                style = NexioTheme.textStyles.body1,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioText(
                                text = if (isConfigured) {
                                    "${uiState.username.ifBlank { "已保存凭据" }} · ${uiState.rootPath.ifBlank { "ShiguangSchedule" }}"
                                } else {
                                    "填写坚果云或其他 WebDAV 服务信息即可跨设备同步"
                                },
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            item(key = "webdav_config") {
                SmallTitle(text = "WebDAV 云端配置")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = "服务器地址（如 https://dav.jianguoyun.com/dav/）",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextField(
                            value = username,
                            onValueChange = { username = it },
                            label = "用户名",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        NexioPasswordTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = if (uiState.hasSavedPassword) "密码（已保存，留空不修改）" else "应用密码",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextField(
                            value = rootPath,
                            onValueChange = { rootPath = it },
                            label = "备份目录（默认 ShiguangSchedule）",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        when (val res = uiState.testStatus) {
                            BackupTestStatus.Success -> NexioText(
                                text = "连接与操作成功",
                                style = NexioTheme.textStyles.footnote1,
                                color = BackupConnectedGreen,
                                fontWeight = FontWeight.Medium,
                            )
                            is BackupTestStatus.Error -> NexioText(
                                text = res.message,
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.error,
                            )
                            BackupTestStatus.Idle -> Unit
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NexioTextButton(
                                text = if (uiState.isTesting) "测试中..." else "保存并测试",
                                onClick = {
                                    actions.onTestConnection(
                                        baseUrl.trim(),
                                        username.trim(),
                                        password,
                                        rootPath.trim().ifBlank { "ShiguangSchedule" },
                                    )
                                },
                                enabled = !uiState.isTesting && !uiState.isBusy,
                                primary = true,
                                modifier = Modifier.weight(1f),
                            )
                            if (uiState.hasSavedPassword) {
                                NexioTextButton(
                                    text = "断开连接",
                                    onClick = actions.onDisconnect,
                                    enabled = !uiState.isBusy,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "webdav_ops") {
                SmallTitle(text = "云端同步")
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "立即备份到 WebDAV",
                        summary = if (uiState.isBusy) "处理中..." else "打包并上传当前全部课表与配置",
                        enabled = !uiState.isBusy && uiState.baseUrl.isNotBlank(),
                        onClick = actions.onBackupToWebDav,
                    )
                    ArrowPreference(
                        title = "从 WebDAV 恢复",
                        summary = "下载云端备份并覆盖本地课表与配置",
                        enabled = !uiState.isBusy && uiState.baseUrl.isNotBlank(),
                        onClick = { showRestoreConfirm = true },
                    )
                }
            }
        }
    }

    NexioConfirmDialog(
        show = showRestoreConfirm,
        title = "确认从云端恢复",
        summary = "将下载 WebDAV 上的备份并覆盖当前本地的全部课表与配置，是否继续？",
        onConfirm = actions.onRestoreFromWebDav,
        onDismiss = { showRestoreConfirm = false },
    )
}
