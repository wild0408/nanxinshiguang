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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformNotificationPermission
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.item_course_reminder
import org.jetbrains.compose.resources.stringResource

/**
 * 跨平台通知权限与本地测试通知页（供 iOS / HarmonyOS / Desktop 共享根入口使用）。
 */
@Composable
fun SharedNotificationSettingsContent(
    platformLabel: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val host = LocalPlatformUiHost.current
    var permission by remember { mutableStateOf(PlatformNotificationPermission.NOT_DETERMINED) }
    var refreshTick by remember { mutableStateOf(0) }

    LaunchedEffect(host, refreshTick) {
        host.checkNotificationPermission { status ->
            permission = status
        }
    }

    fun requestOrOpenSettings() {
        when (permission) {
            PlatformNotificationPermission.GRANTED -> {
                host.openNotificationSettings()
            }
            PlatformNotificationPermission.DENIED -> {
                host.openNotificationSettings()
                ToastManager.show("请在系统通知设置中开启「南信拾光」通知权限")
            }
            PlatformNotificationPermission.NOT_DETERMINED -> {
                host.requestNotificationPermission { granted ->
                    permission = if (granted) {
                        PlatformNotificationPermission.GRANTED
                    } else {
                        PlatformNotificationPermission.DENIED
                    }
                    if (granted) {
                        ToastManager.show("已授予系统通知权限")
                    } else {
                        ToastManager.show("未授予通知权限，可点击前往系统设置开启")
                    }
                }
            }
            PlatformNotificationPermission.UNSUPPORTED -> {
                ToastManager.show("当前平台暂不支持系统通知")
            }
        }
    }

    fun sendTestNotification() {
        if (permission != PlatformNotificationPermission.GRANTED) {
            requestOrOpenSettings()
            return
        }
        val ok = host.sendLocalNotification(
            title = "测试通知 · 南信拾光",
            body = "高等数学 A · 明德楼 N101（系统通知通道工作正常）",
        )
        ToastManager.show(
            if (ok) "测试通知已发送" else "测试通知发送失败，请检查系统通知设置",
        )
    }

    DocumentPageScaffold(
        title = stringResource(Res.string.item_course_reminder),
        onBack = onBack,
        floatingActionButton = { backdrop ->
            TextButton(
                text = "测试通知",
                onClick = { sendTestNotification() },
                backdrop = backdrop,
                modifier = Modifier.width(180.dp),
            )
        },
        fabAlignment = Alignment.BottomCenter,
        fabPadding = PaddingValues(bottom = 32.dp),
        modifier = modifier,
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
                bottom = paddingValues.calculateBottomPadding() + 100.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "permission_status") {
                SmallTitle(text = "系统通知权限（$platformLabel）")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            NexioText(
                                text = "应用通知权限",
                                style = NexioTheme.textStyles.body1,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioText(
                                text = when (permission) {
                                    PlatformNotificationPermission.GRANTED -> "已授权，可正常接收系统通知"
                                    PlatformNotificationPermission.NOT_DETERMINED -> "尚未请求，点击右侧立即授权"
                                    PlatformNotificationPermission.DENIED -> "系统通知未开启，请前往系统设置允许"
                                    PlatformNotificationPermission.UNSUPPORTED -> "当前运行环境不支持系统通知"
                                },
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        val pillBg = if (permission == PlatformNotificationPermission.GRANTED) {
                            NexioTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            NexioTheme.colorScheme.primary
                        }
                        val pillFg = if (permission == PlatformNotificationPermission.GRANTED) {
                            NexioTheme.colorScheme.primary
                        } else {
                            NexioTheme.colorScheme.onPrimary
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(pillBg)
                                .pressSpringClickable(
                                    pressedScale = 0.96f,
                                    hapticOnClick = true,
                                    onClick = { requestOrOpenSettings() },
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            NexioText(
                                text = when (permission) {
                                    PlatformNotificationPermission.GRANTED -> "已开启"
                                    PlatformNotificationPermission.NOT_DETERMINED -> "去授权"
                                    PlatformNotificationPermission.DENIED -> "去设置"
                                    PlatformNotificationPermission.UNSUPPORTED -> "不支持"
                                },
                                style = NexioTheme.textStyles.footnote1,
                                fontWeight = FontWeight.SemiBold,
                                color = pillFg,
                            )
                        }
                    }
                    ArrowPreference(
                        title = "刷新权限状态",
                        summary = "从系统设置返回后点击此处重新检测",
                        onClick = { refreshTick++ },
                    )
                    ArrowPreference(
                        title = "打开系统通知设置",
                        summary = "调整横幅样式、声音、角标与锁屏显示",
                        onClick = { host.openNotificationSettings() },
                    )
                }
            }

            item(key = "platform_tips") {
                SmallTitle(text = "后台提醒说明")
                Card(modifier = Modifier.fillMaxWidth()) {
                    NexioText(
                        text = "当前端（$platformLabel）已接入系统原生通知权限与本地通知测试。如需完全脱离应用进程也能准时触发上课提醒，推荐前往「课表转换」导出 ICS 文件导入系统日历。",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}
