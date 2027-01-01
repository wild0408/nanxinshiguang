package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveContentContainer
import com.wild0408.nanxinshiguang.core.ui.components.MainTabScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitchPreference
import com.wild0408.nanxinshiguang.core.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.item_about_app
import com.wild0408.nanxinshiguang.uishared.resources.item_add_widget
import com.wild0408.nanxinshiguang.uishared.resources.item_add_widget_summary
import com.wild0408.nanxinshiguang.uishared.resources.item_backup_and_restore
import com.wild0408.nanxinshiguang.uishared.resources.item_course_management
import com.wild0408.nanxinshiguang.uishared.resources.item_course_reminder
import com.wild0408.nanxinshiguang.uishared.resources.item_course_table_conversion
import com.wild0408.nanxinshiguang.uishared.resources.item_language_settings
import com.wild0408.nanxinshiguang.uishared.resources.item_manage_course_tables
import com.wild0408.nanxinshiguang.uishared.resources.item_schedule_tools
import com.wild0408.nanxinshiguang.uishared.resources.item_schedule_tools_summary
import com.wild0408.nanxinshiguang.uishared.resources.item_show_exams_in_schedule
import com.wild0408.nanxinshiguang.uishared.resources.item_show_exams_in_schedule_summary
import com.wild0408.nanxinshiguang.uishared.resources.item_show_non_current_week
import com.wild0408.nanxinshiguang.uishared.resources.item_show_weekends
import com.wild0408.nanxinshiguang.uishared.resources.item_start_screen
import com.wild0408.nanxinshiguang.uishared.resources.item_style_settings_wallpaper
import com.wild0408.nanxinshiguang.uishared.resources.item_theme_settings
import com.wild0408.nanxinshiguang.uishared.resources.nav_course_schedule
import com.wild0408.nanxinshiguang.uishared.resources.nav_settings
import com.wild0408.nanxinshiguang.uishared.resources.nav_today_schedule
import com.wild0408.nanxinshiguang.uishared.resources.theme_dark
import com.wild0408.nanxinshiguang.uishared.resources.theme_follow_system
import com.wild0408.nanxinshiguang.uishared.resources.theme_light
import com.wild0408.nanxinshiguang.uishared.resources.title_about_and_support
import com.wild0408.nanxinshiguang.uishared.resources.title_appearance_and_personalization
import com.wild0408.nanxinshiguang.uishared.resources.title_course_schedule_settings
import com.wild0408.nanxinshiguang.uishared.resources.title_reminders_widgets_data
import com.wild0408.nanxinshiguang.uishared.resources.title_schedule_display_options
import org.jetbrains.compose.resources.stringResource
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

enum class SharedThemeMode {
    FOLLOW_SYSTEM,
    LIGHT,
    DARK,
}

enum class SharedStartScreen {
    COURSE_SCHEDULE,
    TODAY_SCHEDULE,
}

@Composable
internal fun sharedThemeModeLabel(mode: SharedThemeMode): String = when (mode) {
    SharedThemeMode.FOLLOW_SYSTEM -> stringResource(Res.string.theme_follow_system)
    SharedThemeMode.LIGHT -> stringResource(Res.string.theme_light)
    SharedThemeMode.DARK -> stringResource(Res.string.theme_dark)
}

@Composable
internal fun sharedStartScreenLabel(screen: SharedStartScreen): String = when (screen) {
    SharedStartScreen.COURSE_SCHEDULE -> stringResource(Res.string.nav_course_schedule)
    SharedStartScreen.TODAY_SCHEDULE -> stringResource(Res.string.nav_today_schedule)
}

@Immutable
data class SettingsContentUiState(
    val dailyAutoSyncSchedule: Boolean = true,
    val lastScheduleAutoSyncDate: String = "",
    val showWeekends: Boolean = false,
    val showNonCurrentWeekCourses: Boolean = false,
    val showExamsInSchedule: Boolean = true,
    val themeMode: SharedThemeMode = SharedThemeMode.FOLLOW_SYSTEM,
    val startScreen: SharedStartScreen = SharedStartScreen.COURSE_SCHEDULE,
    val selectedLanguageTag: String = "",
    val showCourseTableConversionEntry: Boolean = true,
    val showManageCourseTablesEntry: Boolean = true,
    val showCourseManagementEntry: Boolean = true,
    val showScheduleToolsEntry: Boolean = true,
    val showBackupEntry: Boolean = true,
    val showReminderEntry: Boolean = true,
    val showWidgetEntry: Boolean = true,
    val showLanguageSelector: Boolean = true,
    val badgeUpdateVersion: String? = null,
)

@Immutable
data class SettingsContentActions(
    val onOpenCourseTableConversion: () -> Unit = {},
    val onOpenManageCourseTables: () -> Unit = {},
    val onOpenCourseManagement: () -> Unit = {},
    val onOpenQuickActions: () -> Unit = {},
    val onShowWeekendsChanged: (Boolean) -> Unit = {},
    val onShowNonCurrentWeekChanged: (Boolean) -> Unit = {},
    val onShowExamsInScheduleChanged: (Boolean) -> Unit = {},
    val onDailyAutoSyncChanged: (Boolean) -> Unit = {},
    val onOpenThemeSettings: () -> Unit = {},
    val onOpenStyleSettings: () -> Unit = {},
    val onStartScreenChanged: (SharedStartScreen) -> Unit = {},
    val onLanguageTagChanged: (String) -> Unit = {},
    val onOpenNotificationSettings: () -> Unit = {},
    val onOpenWidgetGallery: () -> Unit = {},
    val onOpenBackupAndRestore: () -> Unit = {},
    val onOpenMoreOptions: () -> Unit = {},
    val onOpenSemesterReport: (() -> Unit)? = null,
)

/**
 * 跨平台设置中心主 Tab 内容。
 *
 * 通过 [headerCard] 与 [endAction] 插槽将统一门户护照卡、扫码快捷入口与平台宿主解耦，
 * 使 Android / Desktop / iOS / HarmonyOS 共用完整设置结构。
 */
@Composable
fun SettingsContent(
    uiState: SettingsContentUiState,
    contentBackdrop: LayerBackdrop,
    actions: SettingsContentActions,
    reselectCounter: Int = 0,
    extraBackdropKey: Any? = null,
    endAction: (@Composable (backdropAlpha: Float, shadowAlpha: Float, backdrop: GlassBackdrop) -> Unit)? = null,
    headerCard: (@Composable () -> Unit)? = null,
) {
    val languageOptions = remember {
        listOf(
            "" to "跟随系统",
            "zh-CN" to "简体中文",
            "zh-TW" to "繁體中文",
            "en" to "English",
        )
    }

    val surfaceColor = NexioTheme.colorScheme.surface
    val listState = rememberLazyListState()
    val backdropRecordKey = remember(surfaceColor.value, uiState, extraBackdropKey) {
        listOf(surfaceColor.value, uiState, extraBackdropKey)
    }
    val listScrollRecordPredicate = remember(listState) {
        var lastIdx = Int.MIN_VALUE
        var lastOff = Int.MIN_VALUE
        {
            val idx = listState.firstVisibleItemIndex
            val off = listState.firstVisibleItemScrollOffset
            (idx != lastIdx || off != lastOff).also {
                lastIdx = idx
                lastOff = off
            }
        }
    }

    MainTabScaffold(
        title = stringResource(Res.string.nav_settings),
        contentBackdrop = contentBackdrop,
        backdropRecordKey = backdropRecordKey,
        extraMustRecord = listScrollRecordPredicate,
        endAction = endAction,
    ) { contentPadding, scrollBehavior, _ ->
        LaunchedEffect(reselectCounter) {
            if (reselectCounter > 0) {
                scrollBehavior.state.heightOffset = 0f
                listState.animateScrollToItem(0)
            }
        }
        AdaptiveContentContainer {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEdge(listState, scrollBehavior, overscroll = false)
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
                if (headerCard != null) {
                    item(key = "portal_passport") {
                        headerCard()
                    }
                }

                actions.onOpenSemesterReport?.let { openReport ->
                    item(key = "semester_report_entry") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressSpringClickable(onClick = openReport),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(ContinuousRoundedRectangle(11.dp))
                                            .background(NexioTheme.colorScheme.onSurface)
                                            .padding(horizontal = 8.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        verticalAlignment = Alignment.Bottom,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(8.dp)
                                                .clip(ContinuousCapsule)
                                                .background(NexioTheme.colorScheme.surface.copy(alpha = 0.55f)),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(17.dp)
                                                .clip(ContinuousCapsule)
                                                .background(NexioTheme.colorScheme.primary),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(12.dp)
                                                .clip(ContinuousCapsule)
                                                .background(NexioTheme.colorScheme.surface.copy(alpha = 0.85f)),
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        NexioText(
                                            text = "学期报告",
                                            style = NexioTheme.textStyles.title4,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NexioTheme.colorScheme.onSurface,
                                        )
                                        NexioText(
                                            text = "TERM REPORT",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(ContinuousCapsule)
                                        .background(NexioTheme.colorScheme.primary.copy(alpha = 0.14f))
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    NexioText(
                                        text = "查看",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                // 课表管理、工具与显示选项
                item(key = "schedule_group") {
                    SmallTitle(text = stringResource(Res.string.title_course_schedule_settings))
                    Card(modifier = Modifier.fillMaxWidth()) {
                        if (uiState.showCourseTableConversionEntry) {
                            ArrowPreference(
                                title = stringResource(Res.string.item_course_table_conversion),
                                summary = "教务一键导入、JSON/ICS 与日历同步",
                                onClick = actions.onOpenCourseTableConversion,
                            )
                        }
                        if (uiState.showManageCourseTablesEntry) {
                            ArrowPreference(
                                title = stringResource(Res.string.item_manage_course_tables),
                                onClick = actions.onOpenManageCourseTables,
                            )
                        }
                        if (uiState.showCourseManagementEntry) {
                            ArrowPreference(
                                title = stringResource(Res.string.item_course_management),
                                onClick = actions.onOpenCourseManagement,
                            )
                        }
                        if (uiState.showScheduleToolsEntry) {
                            ArrowPreference(
                                title = stringResource(Res.string.item_schedule_tools),
                                summary = stringResource(Res.string.item_schedule_tools_summary),
                                onClick = actions.onOpenQuickActions,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    SmallTitle(text = stringResource(Res.string.title_schedule_display_options))
                    Card(modifier = Modifier.fillMaxWidth()) {
                        NexioSwitchPreference(
                            checked = uiState.showWeekends,
                            onCheckedChange = actions.onShowWeekendsChanged,
                            title = stringResource(Res.string.item_show_weekends),
                        )
                        NexioSwitchPreference(
                            checked = uiState.showNonCurrentWeekCourses,
                            onCheckedChange = actions.onShowNonCurrentWeekChanged,
                            title = stringResource(Res.string.item_show_non_current_week),
                        )
                        NexioSwitchPreference(
                            checked = uiState.showExamsInSchedule,
                            onCheckedChange = actions.onShowExamsInScheduleChanged,
                            title = stringResource(Res.string.item_show_exams_in_schedule),
                            summary = stringResource(Res.string.item_show_exams_in_schedule_summary),
                        )
                    }
                }

                // 外观与个性化
                item(key = "appearance_group") {
                    SmallTitle(text = stringResource(Res.string.title_appearance_and_personalization))
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = stringResource(Res.string.item_theme_settings),
                            summary = sharedThemeModeLabel(uiState.themeMode),
                            onClick = actions.onOpenThemeSettings,
                        )
                        ArrowPreference(
                            title = stringResource(Res.string.item_style_settings_wallpaper),
                            summary = "壁纸背景、卡片圆角与网格外观",
                            onClick = actions.onOpenStyleSettings,
                        )
                        OverlayDropdownMenu(
                            title = stringResource(Res.string.item_start_screen),
                            entry = DropdownEntry(
                                items = SharedStartScreen.entries.map { screen ->
                                    DropdownItem(
                                        text = sharedStartScreenLabel(screen),
                                        selected = uiState.startScreen == screen,
                                        onClick = { actions.onStartScreenChanged(screen) },
                                    )
                                },
                            ),
                        )
                        if (uiState.showLanguageSelector) {
                            OverlayDropdownMenu(
                                title = stringResource(Res.string.item_language_settings),
                                entry = DropdownEntry(
                                    items = languageOptions.map { (tag, label) ->
                                        val isSelected = if (tag.isEmpty()) {
                                            uiState.selectedLanguageTag.isBlank()
                                        } else {
                                            uiState.selectedLanguageTag.equals(tag, ignoreCase = true)
                                        }
                                        DropdownItem(
                                            text = label,
                                            selected = isSelected,
                                            onClick = { actions.onLanguageTagChanged(tag) },
                                        )
                                    },
                                ),
                            )
                        }
                    }
                }

                // 提醒、小组件与数据
                if (uiState.showReminderEntry || uiState.showWidgetEntry || uiState.showBackupEntry) {
                    item(key = "reminders_and_data_group") {
                        SmallTitle(text = stringResource(Res.string.title_reminders_widgets_data))
                        Card(modifier = Modifier.fillMaxWidth()) {
                            if (uiState.showReminderEntry) {
                                ArrowPreference(
                                    title = stringResource(Res.string.item_course_reminder),
                                    onClick = actions.onOpenNotificationSettings,
                                )
                            }
                            NexioSwitchPreference(
                                checked = uiState.dailyAutoSyncSchedule,
                                onCheckedChange = actions.onDailyAutoSyncChanged,
                                title = "每日自动同步与变动提醒",
                                summary = buildString {
                                    append("每日更新教务课表、考试与成绩，变动时推送提醒。Android 仅更新已通过引导或手动教务同步绑定的课表")
                                    if (uiState.lastScheduleAutoSyncDate.isNotBlank()) {
                                        append("（上次课表同步：")
                                        append(uiState.lastScheduleAutoSyncDate)
                                        append("）")
                                    }
                                },
                            )
                            if (uiState.showWidgetEntry) {
                                ArrowPreference(
                                    title = stringResource(Res.string.item_add_widget),
                                    summary = stringResource(Res.string.item_add_widget_summary),
                                    onClick = actions.onOpenWidgetGallery,
                                )
                            }
                            if (uiState.showBackupEntry) {
                                ArrowPreference(
                                    title = stringResource(Res.string.item_backup_and_restore),
                                    onClick = actions.onOpenBackupAndRestore,
                                )
                            }
                        }
                    }
                }

                // 关于与支持
                item(key = "about_group") {
                    SmallTitle(text = stringResource(Res.string.title_about_and_support))
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = stringResource(Res.string.item_about_app),
                            summary = uiState.badgeUpdateVersion?.let { "发现新版本 $it" },
                            endActions = {
                                uiState.badgeUpdateVersion?.let { ver ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(end = 6.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(ContinuousCapsule)
                                                .background(Color(0xFFFF3B30)),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(ContinuousRoundedRectangle(8.dp))
                                                .background(NexioTheme.colorScheme.primary.copy(alpha = 0.12f))
                                                .padding(horizontal = 7.dp, vertical = 2.dp),
                                        ) {
                                            NexioText(
                                                text = ver,
                                                style = NexioTheme.textStyles.footnote2,
                                                fontWeight = FontWeight.SemiBold,
                                                color = NexioTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            },
                            onClick = actions.onOpenMoreOptions,
                        )
                    }
                }
            }
        }
    }
}
