package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.navigation.LocalTabReselectFlow
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveContentContainer
import com.wild0408.nanxinshiguang.core.ui.components.MainTabScaffold
import com.wild0408.nanxinshiguang.core.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalPassportCard
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalQrScanBottomSheet
import com.wild0408.nanxinshiguang.feature.settings.data.StartScreen

@Composable
fun SettingsScreen(
    contentBackdrop: LayerBackdrop,
    onNavigate: (Destination) -> Unit,
    viewModel: SettingsViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val badgeUpdate by viewModel.badgeUpdate.collectAsStateWithLifecycle()
    val portalState by viewModel.portalBindingState.collectAsStateWithLifecycle()
    val portalProfile by viewModel.portalProfile.collectAsStateWithLifecycle()
    val networkState by viewModel.networkState.collectAsStateWithLifecycle()
    val networkProbing by viewModel.networkProbing.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    val settings = uiState.appSettings
    val config = uiState.courseConfig
    val portalBound = portalState is PortalBindingState.Bound
    val romInfo = remember { RomDetector.current() }
    var showQrScanSheet by remember { mutableStateOf(false) }

    val languageOptions = remember {
        listOf(
            "" to "跟随系统",
            "zh-CN" to "简体中文",
            "zh-TW" to "繁體中文",
            "en" to "English",
        )
    }
    var selectedLanguageTag by remember {
        mutableStateOf(AppCompatDelegate.getApplicationLocales().toLanguageTags())
    }

    val surfaceColor = NexioTheme.colorScheme.surface
    val listState = rememberLazyListState()
    val backdropRecordKey = remember(
        surfaceColor.value,
        uiState,
        portalState,
        portalProfile,
        networkState,
        networkProbing,
        vpnState,
        badgeUpdate,
        selectedLanguageTag,
    ) {
        listOf(
            surfaceColor.value,
            uiState,
            portalState,
            portalProfile,
            networkState,
            networkProbing,
            vpnState,
            badgeUpdate,
            selectedLanguageTag,
        )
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

    Box(modifier = Modifier.fillMaxSize()) {
        MainTabScaffold(
            title = stringResource(R.string.nav_settings),
            contentBackdrop = contentBackdrop,
            backdropRecordKey = backdropRecordKey,
            extraMustRecord = listScrollRecordPredicate,
            endAction = if (portalBound) {
                { backdropAlpha, shadowAlpha, backdrop ->
                    IconButton(
                        onClick = { showQrScanSheet = true },
                        backdrop = backdrop,
                        icon = ImageVector.vectorResource(R.drawable.qr_code_scanner_24px),
                        contentDescription = stringResource(R.string.service_qr_scan_a11y),
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                }
            } else {
                null
            },
        ) { contentPadding, scrollBehavior, _ ->
            val tabReselectFlow = LocalTabReselectFlow.current
            LaunchedEffect(tabReselectFlow, scrollBehavior, listState) {
                tabReselectFlow.collect { tab ->
                    if (tab == Destination.Settings) {
                        scrollBehavior.state.heightOffset = 0f
                        listState.animateScrollToItem(0)
                    }
                }
            }
            AdaptiveContentContainer {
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
                    // 1. 统一门户身份护照卡
                    item(key = "portal_passport") {
                        PortalPassportCard(
                            portalState = portalState,
                            profile = portalProfile,
                            networkState = networkState,
                            networkProbing = networkProbing,
                            vpnState = vpnState,
                            onOpenPortalAccount = {
                                onNavigate(
                                    if (portalBound) Destination.PortalAccount else Destination.PortalBind,
                                )
                            },
                            onRefreshNetworkProbe = { viewModel.refreshNetworkProbe(force = true) },
                        )
                    }

                    // 2. 课表管理、工具与显示选项
                    item(key = "schedule_group") {
                        SmallTitle(text = stringResource(R.string.title_course_schedule_settings))
                        Card(modifier = Modifier.fillMaxWidth()) {
                            ArrowPreference(
                                title = stringResource(R.string.item_course_table_conversion),
                                summary = if (settings.dailyAutoSyncSchedule) "已开启每日自动更新" else "教务一键导入、JSON/ICS 与日历同步",
                                onClick = { onNavigate(Destination.CourseTableConversion) },
                            )
                            ArrowPreference(
                                title = stringResource(R.string.item_manage_course_tables),
                                onClick = { onNavigate(Destination.ManageCourseTables) },
                            )
                            ArrowPreference(
                                title = stringResource(R.string.item_course_management),
                                onClick = { onNavigate(Destination.CourseManagementList) },
                            )
                            ArrowPreference(
                                title = stringResource(R.string.item_schedule_tools),
                                summary = stringResource(R.string.item_schedule_tools_summary),
                                onClick = { onNavigate(Destination.QuickActions) },
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        SmallTitle(text = stringResource(R.string.title_schedule_display_options))
                        Card(modifier = Modifier.fillMaxWidth()) {
                            NexioSwitchPreference(
                                checked = config?.showWeekends ?: false,
                                onCheckedChange = viewModel::onShowWeekendsChanged,
                                title = stringResource(R.string.item_show_weekends),
                            )
                            NexioSwitchPreference(
                                checked = settings.showNonCurrentWeekCourses,
                                onCheckedChange = viewModel::onShowNonCurrentWeekChanged,
                                title = stringResource(R.string.item_show_non_current_week),
                            )
                            NexioSwitchPreference(
                                checked = settings.showExamsInSchedule,
                                onCheckedChange = viewModel::onShowExamsInScheduleChanged,
                                title = stringResource(R.string.item_show_exams_in_schedule),
                                summary = stringResource(R.string.item_show_exams_in_schedule_summary),
                            )
                        }
                    }

                    // 3. 外观与个性化
                    item(key = "appearance_group") {
                        SmallTitle(text = stringResource(R.string.title_appearance_and_personalization))
                        Card(modifier = Modifier.fillMaxWidth()) {
                            ArrowPreference(
                                title = stringResource(R.string.item_theme_settings),
                                summary = stringResource(settings.themeMode.labelRes),
                                onClick = { onNavigate(Destination.ThemeSettings) },
                            )
                            ArrowPreference(
                                title = stringResource(R.string.item_style_settings_wallpaper),
                                summary = "壁纸背景、卡片圆角与网格外观",
                                onClick = { onNavigate(Destination.StyleSettings) },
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
                            OverlayDropdownMenu(
                                title = stringResource(R.string.item_language_settings),
                                entry = DropdownEntry(
                                    items = languageOptions.map { (tag, label) ->
                                        val isSelected = if (tag.isEmpty()) {
                                            selectedLanguageTag.isBlank()
                                        } else {
                                            selectedLanguageTag.equals(tag, ignoreCase = true)
                                        }
                                        DropdownItem(
                                            text = label,
                                            selected = isSelected,
                                            onClick = {
                                                selectedLanguageTag = tag
                                                val locales = if (tag.isEmpty()) {
                                                    LocaleListCompat.getEmptyLocaleList()
                                                } else {
                                                    LocaleListCompat.forLanguageTags(tag)
                                                }
                                                AppCompatDelegate.setApplicationLocales(locales)
                                            },
                                        )
                                    },
                                ),
                            )
                        }
                    }

                    // 4. 提醒、小组件与数据
                    item(key = "reminders_and_data_group") {
                        SmallTitle(text = stringResource(R.string.title_reminders_widgets_data))
                        Card(modifier = Modifier.fillMaxWidth()) {
                            ArrowPreference(
                                title = stringResource(R.string.item_course_reminder),
                                onClick = { onNavigate(Destination.NotificationSettings) },
                            )
                            if (!romInfo.isContainerEnvironment) {
                                ArrowPreference(
                                    title = stringResource(R.string.item_add_widget),
                                    summary = stringResource(R.string.item_add_widget_summary),
                                    onClick = { onNavigate(Destination.WidgetGallery) },
                                )
                            }
                            ArrowPreference(
                                title = stringResource(R.string.item_backup_and_restore),
                                onClick = { onNavigate(Destination.BackupAndRestore) },
                            )
                        }
                    }

                    // 5. 关于与支持
                    item(key = "about_group") {
                        SmallTitle(text = stringResource(R.string.title_about_and_support))
                        Card(modifier = Modifier.fillMaxWidth()) {
                            ArrowPreference(
                                title = stringResource(R.string.item_about_app),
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

        PortalQrScanBottomSheet(
            show = showQrScanSheet,
            onDismiss = { showQrScanSheet = false },
        )
    }
}
