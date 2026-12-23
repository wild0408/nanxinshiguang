package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformCapabilities
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.content_copy_24px
import com.wild0408.nanxinshiguang.uishared.resources.item_system_diagnostics
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

private const val DEFAULT_DIAGNOSTICS_FOOTNOTE =
    "厂商专属能力不可用时，应用会继续使用系统标准通知、日历与桌面组件能力。"

/**
 * 单条系统能力诊断项，字段语义与 Android 端 `SystemDiagnosticsScreen` 保持一致：
 * `onClick` 为空时渲染为只读状态行（带健康/异常配色），不为空时渲染为可跳转设置的入口行。
 */
@Immutable
data class SystemDiagnosticsItem(
    val id: String,
    val label: String,
    val value: String,
    val healthy: Boolean = true,
    val onClick: (() -> Unit)? = null,
)

/**
 * 共享系统诊断页状态。所有平台/宿主信息均由调用方在共享根或各端桥接层采集后注入，
 * 页面本身不依赖任何 Android API。
 */
@Immutable
data class SystemDiagnosticsUiState(
    val environmentTitle: String,
    val environmentSubtitle: String,
    val environmentDetails: List<String> = emptyList(),
    val items: List<SystemDiagnosticsItem> = emptyList(),
    val diagnosticsText: String = "",
    val detailEntryTitle: String? = null,
    val detailEntrySummary: String? = null,
    val footnote: String = DEFAULT_DIAGNOSTICS_FOOTNOTE,
)

/**
 * 跨平台诊断状态构造器：把 [PlatformCapabilities] 与宿主基础信息映射为可直接交给
 * [SystemDiagnosticsContent] 的 UI 状态，供共享根以最少接线接入 iOS / Desktop / Android。
 */
object SharedSystemDiagnostics {
    fun createState(
        versionName: String,
        versionCode: Int,
        platformLabel: String,
        dataDirectory: String? = null,
        capabilities: PlatformCapabilities = PlatformCapabilities(),
        environmentDetails: List<String> = emptyList(),
        extraItems: List<SystemDiagnosticsItem> = emptyList(),
        diagnosticsText: String? = null,
        detailEntryTitle: String? = null,
        detailEntrySummary: String? = null,
        footnote: String = DEFAULT_DIAGNOSTICS_FOOTNOTE,
    ): SystemDiagnosticsUiState {
        val capabilityItems = listOf(
            capabilityItem(
                id = "cap_sms_express_sync",
                label = "短信快递同步",
                supported = capabilities.supportsSmsExpressSync,
            ),
            capabilityItem(
                id = "cap_notification_express_listener",
                label = "通知栏快递监听",
                supported = capabilities.supportsNotificationExpressListener,
            ),
            capabilityItem(
                id = "cap_home_screen_widgets",
                label = "桌面课表小组件",
                supported = capabilities.supportsHomeScreenWidgets,
            ),
            capabilityItem(
                id = "cap_quick_settings_tiles",
                label = "快捷设置磁贴",
                supported = capabilities.supportsQuickSettingsTiles,
            ),
            capabilityItem(
                id = "cap_camera_qr_scanner",
                label = "相机二维码扫描",
                supported = capabilities.supportsCameraQrScanner,
            ),
            capabilityItem(
                id = "cap_alipay_app_pay",
                label = "支付宝 App 支付",
                supported = capabilities.supportsAlipayAppPay,
            ),
            capabilityItem(
                id = "cap_in_app_apk_update",
                label = "应用内安装更新",
                supported = capabilities.supportsInAppApkUpdate,
            ),
            capabilityItem(
                id = "cap_system_share",
                label = "系统分享",
                supported = capabilities.supportsSystemShare,
            ),
            capabilityItem(
                id = "cap_key_file_transfer",
                label = "加密密钥文件导入导出",
                supported = capabilities.supportsKeyFileTransfer,
            ),
        )
        val mergedItems = capabilityItems + extraItems
        val mergedEnvironmentDetails = buildList {
            if (!dataDirectory.isNullOrBlank()) {
                add("数据目录：$dataDirectory")
            }
            addAll(environmentDetails)
        }
        val resolvedDiagnosticsText = diagnosticsText ?: buildString {
            appendLine("应用：南信拾光 v$versionName ($versionCode)")
            appendLine("平台：$platformLabel")
            if (!dataDirectory.isNullOrBlank()) {
                appendLine("数据目录：$dataDirectory")
            }
            mergedItems.forEach { item ->
                appendLine("${item.label}：${item.value}")
            }
        }.trimEnd()

        return SystemDiagnosticsUiState(
            environmentTitle = platformLabel,
            environmentSubtitle = "南信拾光 v$versionName ($versionCode)",
            environmentDetails = mergedEnvironmentDetails,
            items = mergedItems,
            diagnosticsText = resolvedDiagnosticsText,
            detailEntryTitle = detailEntryTitle,
            detailEntrySummary = detailEntrySummary,
            footnote = footnote,
        )
    }

    private fun capabilityItem(
        id: String,
        label: String,
        supported: Boolean,
    ): SystemDiagnosticsItem = SystemDiagnosticsItem(
        id = id,
        label = label,
        value = if (supported) "可用" else "当前平台不可用",
        healthy = supported,
    )
}

/**
 * 共享系统适配诊断页（对齐 Android `SystemDiagnosticsScreen`）：
 * - 顶部返回由 [DocumentPageScaffold] 提供；
 * - 顶栏复制按钮与页内「复制诊断信息」默认走 [LocalPlatformUiHost] 的剪贴板桥接，
 *   可通过 [onCopyDiagnostics] 覆盖为宿主自定义实现；
 * - 环境卡片、能力状态列表与可选详情入口均由 [state] 驱动。
 */
@Composable
fun SystemDiagnosticsContent(
    state: SystemDiagnosticsUiState,
    onBack: () -> Unit,
    onOpenDetail: (() -> Unit)? = null,
    onCopyDiagnostics: (() -> Unit)? = null,
    title: String? = null,
    copyTitle: String = "复制诊断信息",
    copySummary: String = "一键复制版本、平台与能力状态便于反馈定位",
    copyToast: String = "已复制诊断信息",
) {
    val platformHost = LocalPlatformUiHost.current
    val canCopy = state.diagnosticsText.isNotBlank()
    val resolvedTitle = title ?: stringResource(Res.string.item_system_diagnostics)

    fun copyDiagnostics() {
        if (onCopyDiagnostics != null) {
            onCopyDiagnostics()
        } else {
            platformHost.copyText(
                label = "diagnostics",
                text = state.diagnosticsText,
                sensitive = true,
            )
            ToastManager.show(copyToast)
        }
    }

    DocumentPageScaffold(
        title = resolvedTitle,
        onBack = onBack,
        endAction = if (canCopy) {
            { backdropAlpha, shadowAlpha, backdrop ->
                IconButton(
                    onClick = { copyDiagnostics() },
                    backdrop = backdrop,
                    icon = vectorResource(Res.drawable.content_copy_24px),
                    contentDescription = copyTitle,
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
            item(key = "environment") {
                SmallTitle(text = "设备环境")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        NexioText(
                            text = state.environmentTitle,
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = state.environmentSubtitle,
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        state.environmentDetails.forEach { detail ->
                            NexioText(
                                text = detail,
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }

            item(key = "capabilities") {
                SmallTitle(text = "能力状态")
                Card(modifier = Modifier.fillMaxWidth()) {
                    if (state.items.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            NexioText(
                                text = "暂无可用的诊断项",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    } else {
                        state.items.forEach { item ->
                            val itemOnClick = item.onClick
                            if (itemOnClick != null) {
                                ArrowPreference(
                                    title = item.label,
                                    summary = item.value,
                                    onClick = itemOnClick,
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    NexioText(
                                        text = item.label,
                                        style = NexioTheme.textStyles.body2,
                                        fontWeight = FontWeight.Medium,
                                        color = NexioTheme.colorScheme.onSurface,
                                    )
                                    NexioText(
                                        text = item.value,
                                        style = NexioTheme.textStyles.footnote1,
                                        color = if (item.healthy) {
                                            NexioTheme.colorScheme.primary
                                        } else {
                                            NexioTheme.colorScheme.error
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "details") {
                val detailOnClick = onOpenDetail
                val detailTitle = state.detailEntryTitle
                val showDetail = detailOnClick != null && !detailTitle.isNullOrBlank()
                if (showDetail || canCopy) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        if (detailOnClick != null && !detailTitle.isNullOrBlank()) {
                            ArrowPreference(
                                title = detailTitle,
                                summary = state.detailEntrySummary.orEmpty(),
                                onClick = detailOnClick,
                            )
                        }
                        if (canCopy) {
                            ArrowPreference(
                                title = copyTitle,
                                summary = copySummary,
                                onClick = { copyDiagnostics() },
                            )
                        }
                    }
                }
                if (state.footnote.isNotBlank()) {
                    NexioText(
                        text = state.footnote,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}
