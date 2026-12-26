package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.haooz.nexioui.material.NexioMaterialLevel
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSubscriptionConfig
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleState
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed
import com.wild0408.nanxinshiguang.feature.settings.data.MultiplatformAppPrefs
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupContent
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupContentUiState
import com.wild0408.nanxinshiguang.feature.settings.ui.BackupTestStatus
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseInstanceListContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseInstanceSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseNameListContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseNameSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseTableConversionContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseTableSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.ManageCourseTablesContent
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.MoreOptionsContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.OpenSourceLicensesContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedNotificationSettingsActions
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedNotificationSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedNotificationSettingsState
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedSystemDiagnostics
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.SystemDiagnosticsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsActions
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.ThemeSettingsUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.SYSTEM

/**
 * 跨平台设置、外观、备份、课表管理类二级路由宿主（从 NanxinMultiplatformApp.kt 拆出）。
 */
@Composable
internal fun SharedSettingsRouteHost(
    entry: SharedRoute,
    runtime: MultiplatformRuntime,
    platformHost: PlatformUiHost,
    hostInfo: MultiplatformHostInfo,
    scope: CoroutineScope,
    prefs: MultiplatformAppPrefs,
    themeMode: SharedThemeMode,
    materialLevel: NexioMaterialLevel,
    scheduleStyle: ScheduleGridStyleComposed,
    scheduleState: MultiplatformScheduleState,
    wallpaperBitmap: ImageBitmap?,
    onWallpaperBitmapChanged: (ImageBitmap?) -> Unit,
    bulletinSubscription: BulletinSubscriptionConfig,
    scheduledReminderCount: Int,
    portalBound: Boolean,
    portalSyncingSchedule: Boolean,
    onSyncPortalSchedule: (openPortalOnMissing: Boolean) -> Unit,
    onOpenCourseEditor: (courseId: String?) -> Unit,
    onReplayOnboarding: () -> Unit,
    onPush: (SharedRoute) -> Unit,
    onBack: () -> Unit,
) {
    when (entry) {
        SharedRoute.ThemeSettings -> ThemeSettingsContent(
            uiState = ThemeSettingsUiState(
                themeMode = themeMode,
                materialLevel = materialLevel,
                trueProgressiveBlur = prefs.trueProgressiveBlur,
                showInteractionSection = false,
            ),
            actions = ThemeSettingsActions(
                onThemeModeChanged = { mode ->
                    scope.launch {
                        runtime.prefsRepository.update { it.copy(themeModeName = mode.name) }
                    }
                },
                onMaterialLevelChanged = { level ->
                    scope.launch {
                        runtime.prefsRepository.update { it.copy(materialLevelName = level.name) }
                    }
                },
                onTrueProgressiveBlurChanged = { enabled ->
                    scope.launch {
                        runtime.prefsRepository.update { it.copy(trueProgressiveBlur = enabled) }
                    }
                },
            ),
            onBack = onBack,
        )

        SharedRoute.StyleSettings -> StyleSettingsContent(
            style = scheduleStyle,
            savedWallpaperDim = prefs.wallpaperDimAlpha,
            savedWallpaperBlur = prefs.wallpaperBlurDp,
            wallpaperBitmap = wallpaperBitmap,
            showWallpaperSection = true,
            actions = StyleSettingsContentActions(
                onPickWallpaper = {
                    val started = platformHost.pickFileBytes { bytes ->
                        if (bytes == null) return@pickFileBytes
                        scope.launch {
                            val decoded = withContext(runtime.dispatchers.io) {
                                decodeImageBitmap(bytes)
                            }
                            if (decoded == null) {
                                ToastManager.show("无法解析图片文件，请选择 PNG/JPG/WebP 图片")
                                return@launch
                            }
                            val fileName = "wallpaper_${currentTimeMillis()}.img"
                            val savedOk = withContext(runtime.dispatchers.io) {
                                runCatching {
                                    val dir = runtime.filesDir / "wallpaper"
                                    FileSystem.SYSTEM.createDirectories(dir)
                                    val old = prefs.wallpaperFileName
                                    FileSystem.SYSTEM.write(dir / fileName) { write(bytes) }
                                    if (old.isNotBlank() && old != fileName) {
                                        runCatching { FileSystem.SYSTEM.delete(dir / old) }
                                    }
                                    true
                                }.getOrDefault(false)
                            }
                            if (savedOk) {
                                onWallpaperBitmapChanged(decoded)
                                runtime.prefsRepository.update { it.copy(wallpaperFileName = fileName) }
                                ToastManager.show("已更新课表壁纸")
                            } else {
                                ToastManager.show("壁纸保存失败")
                            }
                        }
                    }
                    if (!started) ToastManager.show("当前平台暂不支持选择图片")
                },
                onRemoveWallpaper = {
                    scope.launch {
                        val old = prefs.wallpaperFileName
                        if (old.isNotBlank()) {
                            withContext(runtime.dispatchers.io) {
                                runCatching { FileSystem.SYSTEM.delete(runtime.filesDir / "wallpaper" / old) }
                            }
                        }
                        onWallpaperBitmapChanged(null)
                        runtime.prefsRepository.update { it.copy(wallpaperFileName = "") }
                    }
                },
                onUpdateWallpaperDimAlpha = { v ->
                    scope.launch { runtime.prefsRepository.update { it.copy(wallpaperDimAlpha = v) } }
                },
                onUpdateWallpaperBlurDp = { v ->
                    scope.launch { runtime.prefsRepository.update { it.copy(wallpaperBlurDp = v) } }
                },
                onUpdateSectionHeight = { v ->
                    scope.launch { runtime.prefsRepository.update { it.copy(sectionHeightDp = v) } }
                },
                onUpdateCornerRadius = { v ->
                    scope.launch { runtime.prefsRepository.update { it.copy(courseCornerRadiusDp = v) } }
                },
                onUpdateAlpha = { v ->
                    scope.launch { runtime.prefsRepository.update { it.copy(courseBlockAlpha = v) } }
                },
                onUpdateFontScale = { v ->
                    scope.launch { runtime.prefsRepository.update { it.copy(fontScale = v) } }
                },
                onUpdateHideGridLines = { v ->
                    scope.launch { runtime.prefsRepository.update { it.copy(hideGridLines = v) } }
                },
                onUpdateHideSectionTime = { v ->
                    scope.launch { runtime.prefsRepository.update { it.copy(hideSectionTime = v) } }
                },
                onUpdateHideDateUnderDay = { v ->
                    scope.launch { runtime.prefsRepository.update { it.copy(hideDateUnderDay = v) } }
                },
                onUpdateHideLocation = { v ->
                    scope.launch { runtime.prefsRepository.update { it.copy(hideLocation = v) } }
                },
                onUpdateHideTeacher = { v ->
                    scope.launch { runtime.prefsRepository.update { it.copy(hideTeacher = v) } }
                },
                onUpdateTextAlignCenterHorizontal = { v ->
                    scope.launch {
                        runtime.prefsRepository.update { it.copy(textAlignCenterHorizontal = v) }
                    }
                },
                onResetStyleSettings = {
                    scope.launch { runtime.prefsRepository.resetStyle() }
                },
            ),
            onBack = onBack,
        )

        SharedRoute.Backup -> {
            val webDavConfig by runtime.webDavBackupService.config.collectAsState()
            var isTesting by remember { mutableStateOf(false) }
            var isBusy by remember { mutableStateOf(false) }
            var testStatus by remember { mutableStateOf<BackupTestStatus>(BackupTestStatus.Idle) }
            LaunchedEffect(runtime) {
                runtime.webDavBackupService.ensureLoaded()
            }
            BackupContent(
                uiState = BackupContentUiState(
                    baseUrl = webDavConfig?.baseUrl.orEmpty(),
                    username = webDavConfig?.username.orEmpty(),
                    rootPath = webDavConfig?.rootPath ?: "ShiguangSchedule",
                    hasSavedPassword = !webDavConfig?.password.isNullOrBlank(),
                    isTesting = isTesting,
                    isBusy = isBusy,
                    testStatus = testStatus,
                ),
                actions = BackupContentActions(
                    onTestConnection = { baseUrl, username, password, rootPath ->
                        if (!isTesting && !isBusy) {
                            scope.launch {
                                isTesting = true
                                testStatus = BackupTestStatus.Idle
                                val result = runtime.webDavBackupService.testAndSave(
                                    baseUrl = baseUrl,
                                    username = username,
                                    password = password,
                                    rootPath = rootPath,
                                )
                                isTesting = false
                                testStatus = result.fold(
                                    onSuccess = {
                                        ToastManager.show("WebDAV 连接成功并已保存")
                                        BackupTestStatus.Success
                                    },
                                    onFailure = { e ->
                                        BackupTestStatus.Error(e.message ?: "连接失败")
                                    },
                                )
                            }
                        }
                    },
                    onDisconnect = {
                        if (!isTesting && !isBusy) {
                            scope.launch {
                                runtime.webDavBackupService.disconnect()
                                testStatus = BackupTestStatus.Idle
                                ToastManager.show("已断开 WebDAV 配置")
                            }
                        }
                    },
                    onBackupToWebDav = {
                        if (!isTesting && !isBusy) {
                            scope.launch {
                                isBusy = true
                                testStatus = BackupTestStatus.Idle
                                val result = runtime.webDavBackupService.backupToWebDav(
                                    appVersionCode = hostInfo.versionCode,
                                    appVersionName = hostInfo.versionName,
                                )
                                isBusy = false
                                testStatus = result.fold(
                                    onSuccess = { count ->
                                        ToastManager.show("已备份 $count 张课表到 WebDAV")
                                        BackupTestStatus.Success
                                    },
                                    onFailure = { e ->
                                        BackupTestStatus.Error(e.message ?: "上传备份失败")
                                    },
                                )
                            }
                        }
                    },
                    onRestoreFromWebDav = {
                        if (!isTesting && !isBusy) {
                            scope.launch {
                                isBusy = true
                                testStatus = BackupTestStatus.Idle
                                val result = runtime.webDavBackupService.restoreFromWebDav()
                                isBusy = false
                                testStatus = result.fold(
                                    onSuccess = { count ->
                                        ToastManager.show("已从 WebDAV 恢复 $count 张课表")
                                        BackupTestStatus.Success
                                    },
                                    onFailure = { e ->
                                        BackupTestStatus.Error(e.message ?: "恢复备份失败")
                                    },
                                )
                            }
                        }
                    },
                ),
                onBack = onBack,
            )
        }

        SharedRoute.NotificationSettings -> SharedNotificationSettingsContent(
            state = SharedNotificationSettingsState(
                platformLabel = hostInfo.platformLabel,
                reminderEnabled = prefs.reminderEnabled,
                remindBeforeMinutes = prefs.remindBeforeMinutes,
                scheduledCount = scheduledReminderCount,
                skippedDatesCount = prefs.skippedDates.size,
                bulletinNotifyEnabled = bulletinSubscription.notifyEnabled && bulletinSubscription.hasRules,
                bulletinRuleCount = bulletinSubscription.categoryIds.size + bulletinSubscription.keywords.size,
            ),
            actions = SharedNotificationSettingsActions(
                onReminderEnabledChanged = { enabled ->
                    scope.launch {
                        runtime.prefsRepository.update { it.copy(reminderEnabled = enabled) }
                    }
                },
                onRemindBeforeMinutesChanged = { mins ->
                    scope.launch {
                        runtime.prefsRepository.update {
                            it.copy(remindBeforeMinutes = mins.coerceIn(1, 120))
                        }
                    }
                },
                onClearSkippedDates = {
                    scope.launch {
                        runtime.prefsRepository.update { it.copy(skippedDates = emptySet()) }
                    }
                },
                onOpenBulletinSubscription = { onPush(SharedRoute.Bulletin) },
                onOpenSystemDiagnostics = { onPush(SharedRoute.SystemDiagnostics) },
                onBack = onBack,
            ),
        )

        SharedRoute.MoreOptions -> MoreOptionsContent(
            state = MoreOptionsContentState(
                versionName = hostInfo.versionName,
                versionCode = hostInfo.versionCode,
                platformFooterLabel = hostInfo.platformLabel,
                diagnosticsText = "南信拾光 · ${hostInfo.platformLabel} v${hostInfo.versionName} (${hostInfo.versionCode})\n数据目录：${runtime.filesDir}",
                showUpdateSection = false,
                showReplayOnboarding = true,
                showSystemDiagnostics = true,
                showOpenSourceLicenses = true,
            ),
            actions = MoreOptionsContentActions(
                onReplayOnboarding = onReplayOnboarding,
                onOpenSystemDiagnostics = { onPush(SharedRoute.SystemDiagnostics) },
                onOpenSourceLicenses = { onPush(SharedRoute.OpenSourceLicenses) },
            ),
            onBack = onBack,
        )

        SharedRoute.SystemDiagnostics -> SystemDiagnosticsContent(
            state = SharedSystemDiagnostics.createState(
                versionName = hostInfo.versionName,
                versionCode = hostInfo.versionCode,
                platformLabel = hostInfo.platformLabel,
                dataDirectory = runtime.filesDir.toString(),
                capabilities = platformHost.capabilities,
                diagnosticsText = "南信拾光 · ${hostInfo.platformLabel} v${hostInfo.versionName} (${hostInfo.versionCode})\n数据目录：${runtime.filesDir}",
            ),
            onBack = onBack,
        )

        SharedRoute.OpenSourceLicenses -> OpenSourceLicensesContent(
            onBack = onBack,
        )

        SharedRoute.ManageCourseTables -> {
            val tables = remember(scheduleState.tables) {
                scheduleState.tables.map { CourseTableSummaryItem(it.id, it.name) }
            }
            ManageCourseTablesContent(
                courseTables = tables,
                currentActiveTableId = scheduleState.activeTableId,
                onSwitchCourseTable = { id ->
                    scope.launch { runtime.scheduleRepository.switchTable(id) }
                },
                onCreateNewCourseTable = { name ->
                    scope.launch { runtime.scheduleRepository.createTable(name) }
                },
                onRenameCourseTable = { id, name ->
                    scope.launch { runtime.scheduleRepository.renameTable(id, name) }
                },
                onDeleteCourseTable = { id ->
                    scope.launch { runtime.scheduleRepository.deleteTable(id) }
                },
                onBack = onBack,
            )
        }

        SharedRoute.CourseTableConversion -> {
            val activeTable = scheduleState.activeTable
            CourseTableConversionContent(
                tableName = activeTable?.name ?: "当前学期课表",
                courseCount = scheduleState.activeCourses.size,
                portalBound = portalBound,
                syncing = portalSyncingSchedule,
                supportsFileTransfer = platformHost.capabilities.supportsKeyFileTransfer,
                onSyncFromPortal = { onSyncPortalSchedule(true) },
                onOpenPortalAccount = { onPush(SharedRoute.PortalAccount) },
                onExportJson = {
                    scope.launch {
                        val json = runtime.scheduleRepository.exportCurrentTableJson()
                        val fileName = "nanxinshiguang-schedule-${currentTimeMillis()}.json"
                        val started = platformHost.saveFileBytes(
                            suggestedFileName = fileName,
                            bytes = json.encodeToByteArray(),
                        ) { ok ->
                            ToastManager.show(if (ok) "课表已导出" else "导出已取消或失败")
                        }
                        if (!started) ToastManager.show("当前平台暂不支持文件导出")
                    }
                },
                onImportJson = {
                    val started = platformHost.pickFileBytes { bytes ->
                        if (bytes != null) {
                            val raw = bytes.decodeToString()
                            scope.launch {
                                runtime.scheduleRepository
                                    .importTableJson(raw, preferredName = "导入的课表")
                                    .onSuccess { table -> ToastManager.show("已导入「${table.name}」") }
                                    .onFailure { err -> ToastManager.show(friendlyErrorMessage(err, "导入课表失败")) }
                            }
                        }
                    }
                    if (!started) ToastManager.show("当前平台暂不支持文件导入")
                },
                onBack = onBack,
            )
        }

        SharedRoute.QuickActions,
        SharedRoute.Tweak,
        SharedRoute.QuickDelete,
        SharedRoute.TimeSlots,
        is SharedRoute.EditSingleTimeSchedule,
        is SharedRoute.EditComboTimeSchedule ->
            ScheduleTools(entry, scheduleState, runtime.scheduleRepository, onPush, onBack)

        SharedRoute.CourseManagement -> {
            val courses = remember(scheduleState.activeCourses) {
                scheduleState.activeCourses
                    .groupBy { it.name }
                    .map { (name, list) -> CourseNameSummaryItem(name, list.size) }
                    .sortedBy { it.name }
            }
            CourseNameListContent(
                courses = courses,
                onAddCourse = { onOpenCourseEditor(null) },
                onOpenCourseDetail = { name -> onPush(SharedRoute.CourseDetail(name)) },
                onBack = onBack,
            )
        }

        is SharedRoute.CourseDetail -> {
            val courseName = entry.courseName
            val instances = remember(courseName, scheduleState.activeCourses) {
                scheduleState.activeCourses
                    .filter { it.name == courseName }
                    .map { c ->
                        CourseInstanceSummaryItem(
                            id = c.id,
                            day = c.day,
                            startSection = c.startSection,
                            endSection = c.endSection,
                            isCustomTime = c.isCustomTime,
                            customStartTime = c.customStartTime,
                            customEndTime = c.customEndTime,
                            teacher = c.teacher,
                            position = c.position,
                            weeks = c.weeks,
                        )
                    }
            }
            var selectionMode by remember(courseName) { mutableStateOf(false) }
            var selectedIds by remember(courseName) { mutableStateOf(emptySet<String>()) }
            CourseInstanceListContent(
                courseName = courseName,
                instances = instances,
                isSelectionMode = selectionMode,
                selectedCourseIds = selectedIds,
                onToggleSelectionMode = {
                    selectionMode = !selectionMode
                    selectedIds = emptySet()
                },
                onToggleCourseSelection = { id ->
                    selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                },
                onDeleteSelected = {
                    val ids = selectedIds
                    scope.launch {
                        ids.forEach { runtime.scheduleRepository.deleteCourseById(it) }
                        selectedIds = emptySet()
                        selectionMode = false
                        ToastManager.show("已删除选中时段")
                    }
                },
                onEditCourse = { courseId -> onOpenCourseEditor(courseId) },
                onBack = onBack,
            )
        }

        else -> Unit
    }
}
