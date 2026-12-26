package com.wild0408.nanxinshiguang.core.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.common.AppStrings
import com.wild0408.nanxinshiguang.core.storage.db.main.TimeSlot
import com.wild0408.nanxinshiguang.core.sync.WallpaperPreloader
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.grade.ui.AcademicSummaryViewModel
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeCenterContent
import com.wild0408.nanxinshiguang.feature.grade.ui.GradeSyncViewModel
import com.wild0408.nanxinshiguang.feature.grade.ui.InnovationCreditViewModel
import com.wild0408.nanxinshiguang.feature.grade.ui.LaborScoreViewModel
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseTableRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleTimeSlotModel
import com.wild0408.nanxinshiguang.feature.settings.ui.ComboBaseTableOption
import com.wild0408.nanxinshiguang.feature.settings.ui.ComboRuleEntry
import com.wild0408.nanxinshiguang.feature.settings.ui.ComboScheduleEditContent
import com.wild0408.nanxinshiguang.feature.settings.ui.ComboScheduleEditViewModel
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseInstanceListContent
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseInstanceListViewModel
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseInstanceSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.CourseTableSummaryItem
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickDeleteContent
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickDeleteContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickDeleteContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickDeletePreviewItem
import com.wild0408.nanxinshiguang.feature.settings.ui.QuickDeleteViewModel
import com.wild0408.nanxinshiguang.feature.settings.ui.ScheduleType
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedScheduleType
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedTweakMode
import com.wild0408.nanxinshiguang.feature.settings.ui.SingleScheduleEditContent
import com.wild0408.nanxinshiguang.feature.settings.ui.SingleScheduleEditViewModel
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsContent
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.StyleSettingsViewModel
import com.wild0408.nanxinshiguang.feature.settings.ui.TimeScheduleManagementContent
import com.wild0408.nanxinshiguang.feature.settings.ui.TimeScheduleManagementViewModel
import com.wild0408.nanxinshiguang.feature.settings.ui.TimeScheduleOptionItem
import com.wild0408.nanxinshiguang.feature.settings.ui.TweakScheduleContent
import com.wild0408.nanxinshiguang.feature.settings.ui.TweakScheduleContentActions
import com.wild0408.nanxinshiguang.feature.settings.ui.TweakScheduleContentState
import com.wild0408.nanxinshiguang.feature.settings.ui.TweakScheduleViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun GradeCenterScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    details: Boolean = false,
    gradeSyncViewModel: GradeSyncViewModel = koinViewModel(),
    academicSummaryViewModel: AcademicSummaryViewModel = koinViewModel(),
    laborScoreViewModel: LaborScoreViewModel = koinViewModel(),
    innovationCreditViewModel: InnovationCreditViewModel = koinViewModel(),
) {
    val syncState by gradeSyncViewModel.uiState.collectAsStateWithLifecycle()
    val academicState by academicSummaryViewModel.uiState.collectAsStateWithLifecycle()
    val laborState by laborScoreViewModel.uiState.collectAsStateWithLifecycle()
    val innovationState by innovationCreditViewModel.state.collectAsStateWithLifecycle()
    val effectiveUiState by gradeSyncViewModel.gradeCenterState.collectAsStateWithLifecycle()

    GradeCenterContent(
        details = details,
        effectiveUiState = effectiveUiState,
        syncState = syncState,
        academicState = academicState,
        laborState = laborState,
        innovationState = innovationState,
        onRefreshAll = {
            academicSummaryViewModel.refresh()
            gradeSyncViewModel.refresh()
            laborScoreViewModel.refresh()
            innovationCreditViewModel.refresh()
        },
        onRefreshGrades = gradeSyncViewModel::refresh,
        onRefreshLabor = laborScoreViewModel::refresh,
        onOpenPortalAccount = { onNavigate(Destination.PortalAccount) },
        onOpenGradeDetails = { onNavigate(Destination.GradeDetails) },
        onOpenLaborDetails = { onNavigate(Destination.LaborScoreDetails) },
        onOpenInnovationDetails = { onNavigate(Destination.InnovationCreditDetails) },
        onBack = onBack,
    )
}

@Composable
internal fun ComboScheduleEditScreen(
    comboId: String?,
    copyFromId: String?,
    onBack: () -> Unit,
    viewModel: ComboScheduleEditViewModel = koinViewModel(parameters = { parametersOf(comboId, copyFromId) }),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onBack()
    }

    LaunchedEffect(uiState.errorMsg) {
        uiState.errorMsg?.let {
            ToastManager.show(it)
            viewModel.clearError()
        }
    }

    val baseOptions = remember(uiState.availablePublicTables) {
        uiState.availablePublicTables.map { ComboBaseTableOption(id = it.id, name = it.name) }
    }
    val rules = remember(uiState.rules) {
        uiState.rules.map { ComboRuleEntry(id = it.id, targetTimeTableId = it.targetTimeTableId) }
    }

    ComboScheduleEditContent(
        isNew = comboId == null,
        name = uiState.name,
        baseTimeTableId = uiState.baseTimeTableId.orEmpty(),
        availablePublicTables = baseOptions,
        rules = rules,
        onNameChange = viewModel::onNameChange,
        onBaseTableChange = viewModel::onBaseTableChange,
        onAddRule = viewModel::addRule,
        onRemoveRule = viewModel::removeRule,
        onSave = viewModel::save,
        onBack = onBack,
    )
}

@Composable
internal fun TimeScheduleManagementScreen(
    onBack: () -> Unit,
    onEditSingleSchedule: (tableId: String?, isPublic: Boolean, copyFromId: String?) -> Unit,
    onEditComboSchedule: (comboId: String?, copyFromId: String?) -> Unit,
    viewModel: TimeScheduleManagementViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mappedItems = remember(uiState.items) {
        uiState.items.map { item ->
            TimeScheduleOptionItem(
                id = item.id,
                name = item.name,
                type = when (item.type) {
                    ScheduleType.EXCLUSIVE -> SharedScheduleType.EXCLUSIVE
                    ScheduleType.PUBLIC -> SharedScheduleType.PUBLIC
                    ScheduleType.COMBO -> SharedScheduleType.COMBO
                },
                isSelected = item.isSelected,
                isEditable = item.isEditable,
                createdAtFormatted = item.createdAtFormatted,
            )
        }
    }

    TimeScheduleManagementContent(
        items = mappedItems,
        onBindTimeSchedule = { option ->
            val rawType = when (option.type) {
                SharedScheduleType.EXCLUSIVE -> ScheduleType.EXCLUSIVE
                SharedScheduleType.PUBLIC -> ScheduleType.PUBLIC
                SharedScheduleType.COMBO -> ScheduleType.COMBO
            }
            uiState.items.firstOrNull { it.id == option.id && it.type == rawType }?.let { raw ->
                viewModel.bindTimeSchedule(raw)
            }
        },
        onEditSingleSchedule = onEditSingleSchedule,
        onEditComboSchedule = onEditComboSchedule,
        onBack = onBack,
    )
}

@Composable
internal fun CourseInstanceListScreen(
    courseName: String,
    onBack: () -> Unit,
    onNavigate: (Destination) -> Unit,
    viewModel: CourseInstanceListViewModel = koinViewModel(),
) {
    LaunchedEffect(courseName) {
        viewModel.initCourseName(courseName)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val instances by viewModel.courseInstances.collectAsStateWithLifecycle()
    val summaryItems = remember(instances) {
        instances.map { item ->
            val c = item.course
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
                weeks = item.weeks.map { it.weekNumber },
            )
        }
    }

    CourseInstanceListContent(
        courseName = courseName,
        instances = summaryItems,
        isSelectionMode = uiState.isSelectionMode,
        selectedCourseIds = uiState.selectedCourseIds,
        onToggleSelectionMode = viewModel::toggleSelectionMode,
        onToggleCourseSelection = viewModel::toggleCourseSelection,
        onDeleteSelected = viewModel::deleteSelectedCourses,
        onEditCourse = { id -> onNavigate(Destination.AddEditCourse(id)) },
        onBack = onBack,
    )
}

@Composable
internal fun QuickDeleteScreen(
    onBack: () -> Unit,
    viewModel: QuickDeleteViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.errorMessage, uiState.successMessage) {
        uiState.errorMessage?.let {
            ToastManager.show(AppStrings.get(it.resource, *it.args.toTypedArray()))
            viewModel.resetMessages()
        }
        uiState.successMessage?.let {
            ToastManager.show(AppStrings.get(it.resource, *it.args.toTypedArray()))
            viewModel.resetMessages()
        }
    }

    val previews = remember(uiState.affectedCourses) {
        uiState.affectedCourses.map { item ->
            val c = item.courseWithWeeks.course
            QuickDeletePreviewItem(
                key = "${c.id}_${item.targetWeek}",
                courseName = c.name,
                targetWeek = item.targetWeek,
                day = c.day,
                startSection = c.startSection ?: 1,
                endSection = c.endSection ?: 1,
            )
        }
    }

    QuickDeleteContent(
        state = QuickDeleteContentState(
            selectedDays = uiState.selectedDays,
            selectedWeeks = uiState.selectedWeeks,
            affectedCourses = previews,
            isLoading = uiState.isLoading,
        ),
        actions = remember(viewModel) {
            QuickDeleteContentActions(
                onToggleDay = viewModel::toggleDay,
                onSelectAllDays = viewModel::selectAllDays,
                onClearFilters = viewModel::clearWeeksAndDays,
                onToggleWeek = viewModel::toggleWeek,
                onExecuteDelete = viewModel::executeDelete,
            )
        },
        onBack = onBack,
    )
}

@Composable
internal fun SingleScheduleEditScreen(
    tableId: String?,
    isPublic: Boolean,
    copyFromId: String?,
    onBack: () -> Unit,
    viewModel: SingleScheduleEditViewModel = koinViewModel(parameters = { parametersOf(tableId, isPublic, copyFromId) }),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onBack()
    }

    LaunchedEffect(uiState.errorMsg) {
        uiState.errorMsg?.let {
            ToastManager.show(it)
            viewModel.clearError()
        }
    }

    val sharedSlots = remember(uiState.slots) {
        uiState.slots.map { ScheduleTimeSlotModel(it.number, it.startTime, it.endTime) }
    }

    SingleScheduleEditContent(
        isNew = tableId == null,
        name = uiState.name,
        initialSlots = sharedSlots,
        isDataLoaded = uiState.isDataLoaded,
        defaultClassDuration = uiState.defaultClassDuration,
        defaultBreakDuration = uiState.defaultBreakDuration,
        onNameChange = viewModel::onNameChange,
        onSave = { newName, slots ->
            val targetTableId = uiState.slots.firstOrNull()?.timeTableId ?: tableId.orEmpty()
            viewModel.saveWithData(
                newName = newName,
                slots = slots.map {
                    TimeSlot(
                        timeTableId = targetTableId,
                        number = it.number,
                        startTime = it.startTime,
                        endTime = it.endTime,
                    )
                },
                classDuration = uiState.defaultClassDuration,
                breakDuration = uiState.defaultBreakDuration,
            )
        },
        onBack = onBack,
    )
}

@Composable
internal fun TweakScheduleScreen(
    onBack: () -> Unit,
    viewModel: TweakScheduleViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.errorMessage, uiState.successMessage) {
        uiState.errorMessage?.let {
            ToastManager.show(AppStrings.get(it.resource, *it.args.toTypedArray()))
            viewModel.resetMessages()
        }
        uiState.successMessage?.let {
            ToastManager.show(AppStrings.get(it.resource, *it.args.toTypedArray()))
            viewModel.resetMessages()
        }
    }

    val tables = remember(uiState.allCourseTables) {
        uiState.allCourseTables.map { CourseTableSummaryItem(id = it.id, name = it.name) }
    }

    TweakScheduleContent(
        state = TweakScheduleContentState(
            courseTables = tables,
            selectedCourseTableId = uiState.selectedCourseTable?.id,
            tweakMode = when (uiState.tweakMode) {
                CourseTableRepository.TweakMode.MERGE -> SharedTweakMode.MERGE
                CourseTableRepository.TweakMode.OVERWRITE -> SharedTweakMode.OVERWRITE
                CourseTableRepository.TweakMode.EXCHANGE -> SharedTweakMode.EXCHANGE
            },
            fromDate = uiState.fromDate,
            toDate = uiState.toDate,
            fromCourseCount = uiState.fromCourses.size,
            toCourseCount = uiState.toCourses.size,
        ),
        actions = remember(viewModel, uiState.allCourseTables) {
            TweakScheduleContentActions(
                onCourseTableSelected = { id ->
                    uiState.allCourseTables.firstOrNull { it.id == id }?.let(viewModel::onCourseTableSelected)
                },
                onTweakModeChanged = { mode ->
                    viewModel.onTweakModeChanged(
                        when (mode) {
                            SharedTweakMode.MERGE -> CourseTableRepository.TweakMode.MERGE
                            SharedTweakMode.OVERWRITE -> CourseTableRepository.TweakMode.OVERWRITE
                            SharedTweakMode.EXCHANGE -> CourseTableRepository.TweakMode.EXCHANGE
                        },
                    )
                },
                onFromDateSelected = viewModel::onFromDateSelected,
                onToDateSelected = viewModel::onToDateSelected,
                onMoveCourses = viewModel::moveCourses,
            )
        },
        onBack = onBack,
    )
}

@Composable
internal fun StyleSettingsScreen(
    onBack: () -> Unit,
    viewModel: StyleSettingsViewModel = koinViewModel(),
    wallpaperPreloader: WallpaperPreloader = koinInject(),
) {
    val styleState by viewModel.styleState.collectAsStateWithLifecycle()
    val savedWallpaperDim by viewModel.wallpaperDimAlpha.collectAsStateWithLifecycle()
    val savedWallpaperBlur by viewModel.wallpaperBlurDp.collectAsStateWithLifecycle()
    val preloadedWallpaper by wallpaperPreloader.state.collectAsStateWithLifecycle()
    val style = styleState
    val context = LocalContext.current

    val pickWallpaper = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null) {
                viewModel.saveCroppedWallpaper(bytes)
                ToastManager.show("壁纸已应用")
            } else {
                ToastManager.show("读取图片失败")
            }
        }
    }

    val wallpaperAndroidBitmap = if (
        style != null &&
        style.backgroundImagePath.isNotBlank() &&
        preloadedWallpaper.path == style.backgroundImagePath
    ) {
        preloadedWallpaper.bitmap
    } else {
        null
    }
    val wallpaperBitmap = remember(wallpaperAndroidBitmap) { wallpaperAndroidBitmap?.asImageBitmap() }

    StyleSettingsContent(
        style = style,
        savedWallpaperDim = savedWallpaperDim,
        savedWallpaperBlur = savedWallpaperBlur,
        wallpaperBitmap = wallpaperBitmap,
        showWallpaperSection = true,
        actions = remember(viewModel, pickWallpaper) {
            StyleSettingsContentActions(
                onPickWallpaper = { pickWallpaper.launch("image/*") },
                onRemoveWallpaper = viewModel::removeWallpaper,
                onUpdateWallpaperDimAlpha = viewModel::updateWallpaperDimAlpha,
                onUpdateWallpaperBlurDp = viewModel::updateWallpaperBlurDp,
                onUpdateSectionHeight = viewModel::updateSectionHeight,
                onUpdateCornerRadius = viewModel::updateCornerRadius,
                onUpdateAlpha = viewModel::updateAlpha,
                onUpdateFontScale = viewModel::updateCourseBlockFontScale,
                onUpdateHideGridLines = viewModel::updateHideGridLines,
                onUpdateHideSectionTime = viewModel::updateHideSectionTime,
                onUpdateHideDateUnderDay = viewModel::updateHideDateUnderDay,
                onUpdateHideLocation = viewModel::updateHideLocation,
                onUpdateHideTeacher = viewModel::updateHideTeacher,
                onUpdateTextAlignCenterHorizontal = viewModel::updateTextAlignCenterHorizontal,
                onResetStyleSettings = viewModel::resetStyleSettings,
            )
        },
        onBack = onBack,
    )
}
