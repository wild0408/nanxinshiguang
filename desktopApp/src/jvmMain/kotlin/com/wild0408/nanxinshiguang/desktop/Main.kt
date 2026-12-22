package com.wild0408.nanxinshiguang.desktop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitch
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.theme.NanxinBaseTheme
import com.wild0408.nanxinshiguang.feature.express.data.ExpressSmsParser
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherSnapshot
import com.wild0408.nanxinshiguang.feature.servicehub.data.createCampusWeatherApi
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.app_name
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

fun main() = application {
    AppLog.install(debugEnabled = true) { level, tag, message, throwable ->
        println("[$level][$tag] $message")
        throwable?.printStackTrace()
    }

    var toastBanner by remember { mutableStateOf<String?>(null) }
    val desktopHost = remember {
        DesktopPlatformUiHost(onToast = { toastBanner = it })
    }
    LaunchedEffect(desktopHost) {
        ToastManager.install { toastBanner = it }
    }

    Window(
        onCloseRequest = ::exitApplication,
        title = "南信拾光 · Compose Multiplatform 桌面验收台",
        state = rememberWindowState(width = 430.dp, height = 840.dp),
    ) {
        var darkTheme by remember { mutableStateOf(false) }
        CompositionLocalProvider(LocalPlatformUiHost provides desktopHost) {
            NanxinBaseTheme(
                darkTheme = darkTheme,
                materialLevel = NexioMaterialLevel.Soft,
            ) {
                DesktopPreviewContent(
                    darkTheme = darkTheme,
                    onToggleDark = { darkTheme = it },
                    toastBanner = toastBanner,
                )
            }
        }
    }
}

@Composable
private fun DesktopPreviewContent(
    darkTheme: Boolean,
    onToggleDark: (Boolean) -> Unit,
    toastBanner: String?,
) {
    val scope = rememberCoroutineScope()
    val weatherApi = remember { createCampusWeatherApi() }
    var weather by remember { mutableStateOf<CampusWeatherSnapshot?>(null) }
    var weatherStatus by remember { mutableStateOf("点击拉取南信大实时天气（:shared Ktor CIO）") }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showConfirm by remember { mutableStateOf(false) }

    val sampleParcel = remember {
        ExpressSmsParser.parse(
            "【圆通快递】尾号3861包裹已到南信大气象谷驿站，凭213-1-7599取件",
        ).firstOrNull()
    }

    DocumentPageScaffold(
        title = stringResource(Res.string.app_name),
        onBack = { ToastManager.show("桌面预览宿主已就绪") },
    ) { paddingValues, scrollBehavior, _ ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = paddingValues.calculateTopPadding() + 12.dp,
                bottom = paddingValues.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        NexioText(
                            text = ":ui-shared + :shared 跨平台验收",
                            style = NexioTheme.textStyles.title3,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NexioText(text = "深色模式（NexioTheme）")
                            NexioSwitch(checked = darkTheme, onCheckedChange = onToggleDark)
                        }
                        NexioSegmentedControl(
                            options = listOf(
                                NexioSegmentedOption("总览"),
                                NexioSegmentedOption("快递解析"),
                                NexioSegmentedOption("实时天气"),
                            ),
                            selectedIndex = selectedTab,
                            onSelect = { selectedTab = it },
                        )
                        toastBanner?.let { msg ->
                            NexioText(
                                text = "Toast：$msg",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NexioText(
                            text = "共享快递解析（:shared ExpressSmsParser）",
                            style = NexioTheme.textStyles.headline1,
                        )
                        NexioText(
                            text = if (sampleParcel != null) {
                                "${sampleParcel.carrier} · ${sampleParcel.station} · 取件码 ${sampleParcel.pickupCode}"
                            } else {
                                "未匹配"
                            },
                            style = NexioTheme.textStyles.body2,
                        )
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NexioText(
                            text = "南信大实时天气（:shared CampusWeatherApi）",
                            style = NexioTheme.textStyles.headline1,
                        )
                        NexioText(
                            text = weather?.let {
                                "${it.temperatureC}°C · 体感 ${it.apparentTempC}°C · 湿度 ${it.humidityPercent}%"
                            } ?: weatherStatus,
                            style = NexioTheme.textStyles.body2,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NexioTextButton(
                                text = "拉取实时天气",
                                primary = true,
                                onClick = {
                                    weatherStatus = "请求中..."
                                    scope.launch {
                                        weather = runCatching { weatherApi.fetchNuistWeather() }.getOrNull()
                                        if (weather == null) weatherStatus = "拉取失败，请检查网络"
                                    }
                                },
                            )
                            NexioTextButton(
                                text = "测试弹窗",
                                onClick = { showConfirm = true },
                            )
                        }
                    }
                }
            }
        }
    }

    NexioConfirmDialog(
        show = showConfirm,
        title = "跨平台 OverlayDialog 验收",
        summary = "该弹窗、按钮与三语文案均来自 :ui-shared，可在 Android / 桌面 / iOS / 鸿蒙共用。",
        onConfirm = { ToastManager.show("确认成功") },
        onDismiss = { showConfirm = false },
    )
}
