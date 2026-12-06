package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switchpreference.SwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.navigation.LocalTabReselectFlow
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.settings.data.StartScreen
import com.wild0408.nanxinshiguang.core.platform.oem.OemSettingsNavigator
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.core.platform.oem.RomType
import com.wild0408.nanxinshiguang.core.ui.components.MainTabScaffold
import com.wild0408.nanxinshiguang.core.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.widget.WidgetPinHelper
import com.wild0408.nanxinshiguang.widget.WidgetPinResult

@Composable
fun SettingsScreen(
    contentBackdrop: LayerBackdrop,
    onNavigate: (Destination) -> Unit,
    viewModel: SettingsViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val badgeUpdate by viewModel.badgeUpdate.collectAsStateWithLifecycle()
    val settings = uiState.appSettings
    val config = uiState.courseConfig
    val context = LocalContext.current
    val romInfo = remember { RomDetector.current() }
    var showWidgetPinSheet by remember { mutableStateOf(false) }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    MainTabScaffold(
        title = stringResource(R.string.nav_settings),
        contentBackdrop = contentBackdrop,
    ) { contentPadding, scrollBehavior, _ ->
        val listState = rememberLazyListState()
        val tabReselectFlow = LocalTabReselectFlow.current
        LaunchedEffect(tabReselectFlow, scrollBehavior, listState) {
            tabReselectFlow.collect { tab ->
                if (tab == Destination.Settings) {
                    scrollBehavior.state.heightOffset = 0f
                    listState.animateScrollToItem(0)
                }
            }
        }
        com.wild0408.nanxinshiguang.core.ui.components.AdaptiveContentContainer {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = contentPadding.calculateTopPadding() + 8.dp,
                    bottom = contentPadding.calculateBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            // 1. 课表与显示（高频入口优先）
            item(key = "schedule_group") {
                SmallTitle(text = stringResource(R.string.title_course_schedule_settings))
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.item_course_table_conversion),
                        summary = if (settings.dailyAutoSyncSchedule) "已开启每日自动更新" else "教务一键导入、JSON/ICS 与日历同步",
                        onClick = { onNavigate(Destination.CourseTableConversion) },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.item_style_settings),
                        summary = "壁纸背景、卡片圆角与网格外观",
                        onClick = { onNavigate(Destination.StyleSettings) },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.item_manage_course_tables),
                        onClick = { onNavigate(Destination.ManageCourseTables) },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.item_course_management),
                        onClick = { onNavigate(Destination.CourseManagementList) },
                    )
                    SwitchPreference(
                        checked = config?.showWeekends ?: false,
                        onCheckedChange = viewModel::onShowWeekendsChanged,
                        title = stringResource(R.string.item_show_weekends),
                    )
                    SwitchPreference(
                        checked = settings.showNonCurrentWeekCourses,
                        onCheckedChange = viewModel::onShowNonCurrentWeekChanged,
                        title = stringResource(R.string.item_show_non_current_week),
                    )
                    SwitchPreference(
                        checked = settings.showExamsInSchedule,
                        onCheckedChange = viewModel::onShowExamsInScheduleChanged,
                        title = stringResource(R.string.item_show_exams_in_schedule),
                        summary = stringResource(R.string.item_show_exams_in_schedule_summary),
                    )
                }
            }

            // 2. 提醒与数据
            item(key = "tools_group") {
                SmallTitle(text = stringResource(R.string.title_tools_and_data))
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.item_course_reminder),
                        onClick = { onNavigate(Destination.NotificationSettings) },
                    )
                    ArrowPreference(
                        title = "系统适配诊断",
                        summary = "查看通知、闹钟、电池、日历与小组件能力",
                        onClick = { onNavigate(Destination.SystemDiagnostics) },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.item_backup_and_restore),
                        onClick = { onNavigate(Destination.BackupAndRestore) },
                    )
                }
            }

            // 3. 外观与通用
            item(key = "appearance_group") {
                SmallTitle(text = stringResource(R.string.title_appearance_settings))
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = stringResource(R.string.item_theme_settings),
                        summary = stringResource(settings.themeMode.labelRes),
                        onClick = { onNavigate(Destination.ThemeSettings) },
                    )
                    if (!romInfo.isContainerEnvironment) {
                        ArrowPreference(
                            title = "添加桌面小组件",
                            summary = "一键固定课表、宿舍电费或校园公告卡片到桌面",
                            onClick = { showWidgetPinSheet = true },
                        )
                    }
                    OverlayDropdownMenu(
                        title = stringResource(R.string.item_start_screen),
                        entry = DropdownEntry(
                            items = StartScreen.entries.map { screen ->
                                DropdownItem(
                                    text = stringResource(screen.labelRes),
                                    selected = settings.startScreen == screen,
                                    onClick = { viewModel.onStartScreenChanged(screen) },
                                )
                            },
                        ),
                    )
                    ArrowPreference(
                        title = stringResource(R.string.item_more_options),
                        summary = badgeUpdate?.let { "发现新版本 ${it.versionName}" },
                        endActions = {
                            badgeUpdate?.let { found ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(end = 6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFF3B30)),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(NexioTheme.colorScheme.primary.copy(alpha = 0.12f))
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    ) {
                                        NexioText(
                                            text = found.versionName,
                                            style = NexioTheme.textStyles.footnote2,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NexioTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        },
                        onClick = { onNavigate(Destination.MoreOptions) },
                    )
                }
            }
            }
        }
    }

    BlurBottomSheet(
        show = showWidgetPinSheet,
        title = "添加桌面小组件",
        dimBackground = true,
        onDismissRequest = { showWidgetPinSheet = false },
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = { showWidgetPinSheet = false },
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = stringResource(R.string.action_close),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val pinSupported = remember(context) { WidgetPinHelper.isPinSupported(context) }
        val isMiuiFamily = romInfo.type == RomType.HYPER_OS || romInfo.type == RomType.MIUI
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .overScrollVertical()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NexioText(
                text = when {
                    !pinSupported -> "当前桌面未开放一键固定接口，请返回桌面双指捏合或长按空白处，在「小组件 / 卡片」中搜索「南信拾光」添加。"
                    isMiuiFamily -> "澎湃 OS / MIUI 需开启「桌面快捷方式」权限后才能一键固定；若桌面无响应，请双指捏合桌面 → 添加小部件 → 底部「安卓小部件」中选择「南信拾光」。"
                    else -> "轻触任意卡片即可请求 ${romInfo.type.displayName} 桌面一键固定，圆角将自动适配系统卡片风格。"
                },
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )

            WidgetPinHelper.allWidgets.forEach { spec ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressSpringClickable(
                                pressedScale = 0.98f,
                                hapticOnClick = true,
                                onClick = {
                                    when (WidgetPinHelper.requestPin(context, spec.providerClass)) {
                                        WidgetPinResult.REQUESTED -> {
                                            showWidgetPinSheet = false
                                            ToastManager.show(
                                                if (isMiuiFamily) {
                                                    "已发起添加请求；若澎湃桌面未弹窗，请在桌面双指捏合 → 安卓小部件中添加"
                                                } else {
                                                    "已向系统桌面发起添加请求"
                                                },
                                            )
                                        }
                                        WidgetPinResult.NEEDS_MIUI_SHORTCUT_PERMISSION -> {
                                            ToastManager.show("请先开启「桌面快捷方式」权限后再试")
                                            OemSettingsNavigator.openOemAppPermissionSettings(context, romInfo)
                                        }
                                        WidgetPinResult.UNSUPPORTED_LAUNCHER -> {
                                            ToastManager.show("当前桌面不支持直接添加，请长按桌面手动选择「南信拾光」小组件")
                                        }
                                    }
                                },
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            NexioText(
                                text = spec.title,
                                style = NexioTheme.textStyles.body1,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioText(
                                text = spec.subtitle,
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(NexioTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            NexioText(
                                text = "添加",
                                style = NexioTheme.textStyles.footnote1,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}
