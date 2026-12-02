package com.wild0408.nanxinshiguang.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.model.StartScreen
import com.wild0408.nanxinshiguang.ui.components.MainTabScaffold
import com.wild0408.nanxinshiguang.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.main.SettingsViewModel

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

    MainTabScaffold(
        title = stringResource(R.string.nav_settings),
        contentBackdrop = contentBackdrop,
    ) { contentPadding, scrollBehavior, _ ->
        LazyColumn(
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
