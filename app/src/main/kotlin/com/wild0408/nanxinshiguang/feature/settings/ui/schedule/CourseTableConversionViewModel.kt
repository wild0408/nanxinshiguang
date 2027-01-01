package com.wild0408.nanxinshiguang.feature.settings.ui

import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.platform.CalendarSyncReport
import com.wild0408.nanxinshiguang.core.common.AppStrings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTable
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport
import com.wild0408.nanxinshiguang.feature.portal.data.CourseScheduleResult
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyScheduleAutoSync
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseConversionRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseTableRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleSyncDiff
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

/**
 * 课表导入/导出界面的 ViewModel。
 * 负责处理跨平台课表数据的导入、导出、日历同步等业务逻辑，并通过状态与一次性事件与 UI 交互。
 */
@KoinViewModel
class CourseTableConversionViewModel(
    private val courseConversionRepository: CourseConversionRepository,
    private val courseTableRepository: CourseTableRepository,
    private val appSettingsRepository: AppSettingsRepository,
    private val portalCredentialRepository: PortalCredentialRepository,
    private val portalSession: PortalSession,
) : ViewModel() {

    // UI 状态流：维护界面加载状态及各类对话框的显隐控制
    private val _uiState = MutableStateFlow(ConversionUiState())
    val uiState = _uiState.asStateFlow()

    // UI 事件通道：用于向前端发送一次性副作用事件（如拉起文件选择器、弹出提示消息等）
    private val _events = Channel<ConversionEvent>()
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            combine(
                appSettingsRepository.getAppSettings(),
                courseTableRepository.getAllCourseTables(),
            ) { settings, tables ->
                settings to tables
            }.collect { (settings, tables) ->
                _uiState.value = _uiState.value.copy(
                    dailyAutoSyncSchedule = settings.dailyAutoSyncSchedule,
                    lastScheduleAutoSyncDate = settings.lastScheduleAutoSyncDate,
                    currentCourseTableId = settings.currentCourseTableId,
                    courseTables = tables,
                )
            }
        }
    }

    fun onDailyAutoSyncChanged(enabled: Boolean) {
        viewModelScope.launch {
            appSettingsRepository.setDailyAutoSyncSchedule(enabled)
        }
    }

    /**
     * 点击导入按钮：始终弹出目标课表选择弹窗（支持直接选择已有课表或在弹窗内新建课表）
     */
    fun onImportClick() {
        _uiState.value = _uiState.value.copy(showImportTableDialog = true)
    }

    /**
     * 在导入弹窗内新建课表；若 launchImportImmediately 为 true，创建后立即拉起 JSON 文件选择器。
     */
    fun createCourseTableInImportSheet(name: String, launchImportImmediately: Boolean) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            val newTableId = courseTableRepository.createNewCourseTable(trimmed)
            if (launchImportImmediately) {
                onImportTableSelected(newTableId)
            }
        }
    }

    fun onNuistImportClick() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                portalCredentialRepository.load()
                if (portalCredentialRepository.state.value !is PortalBindingState.Bound) {
                    _events.send(ConversionEvent.ShowMessage(AppStrings.get(R.string.error_portal_not_bound)))
                    return@launch
                }
                val tableId = appSettingsRepository.getAppSettingsOnce().currentCourseTableId
                if (tableId.isBlank()) {
                    _events.send(ConversionEvent.ShowMessage(AppStrings.get(R.string.error_current_table_not_found)))
                    return@launch
                }
                when (val result = portalSession.fetchCurrentCourseSchedule()) {
                    is CourseScheduleResult.Success -> {
                        val diff = requireNotNull(courseConversionRepository.importPortalTable(tableId, result.schedule, automatic = false))
                        appSettingsRepository.updateLastScheduleAutoSyncDate(DailyScheduleAutoSync.todayDateString())
                        if (diff.previousCount > 0 && diff.hasChanges) {
                            _uiState.value = _uiState.value.copy(
                                syncDiffSummary = diff,
                                syncDiffSemesterName = result.semesterName,
                            )
                        }
                        val baseMsg = AppStrings.get(
                            R.string.toast_nuist_import_success,
                            result.semesterName,
                            result.schedule.courses.size,
                        )
                        val suffix = when {
                            diff.previousCount == 0 -> ""
                            !diff.hasChanges -> "（课表无变动）"
                            else -> "（+${diff.addedNames.size} / -${diff.removedNames.size} / 调${diff.updatedNames.size}）"
                        }
                        _events.send(ConversionEvent.ShowMessage(baseMsg + suffix))
                    }
                    is CourseScheduleResult.NotLoggedIn -> {
                        _events.send(ConversionEvent.ShowMessage(result.message))
                    }
                    is CourseScheduleResult.NetworkError -> {
                        _events.send(ConversionEvent.ShowMessage(result.message))
                    }
                    is CourseScheduleResult.Error -> {
                        _events.send(ConversionEvent.ShowMessage(result.message))
                    }
                }
            } catch (e: Exception) {
                _events.send(
                    ConversionEvent.ShowMessage(
                        AppStrings.get(R.string.error_nuist_import_failed, e.message.orEmpty()),
                    ),
                )
            } finally {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    /**
     * 点击导出 JSON 按钮：单课表直接生成并拉起保存框，多课表弹出课表选择弹窗
     */
    fun onExportClick() {
        val state = _uiState.value
        if (state.courseTables.size <= 1) {
            val tableId = state.courseTables.firstOrNull()?.id ?: state.currentCourseTableId
            if (tableId.isNotBlank()) {
                _uiState.value = state.copy(exportType = ExportType.JSON)
                onExportTableSelected(tableId, null)
                return
            }
        }
        _uiState.value = state.copy(
            showExportTableDialog = true,
            exportType = ExportType.JSON
        )
    }

    /**
     * 点击导出 ICS 按钮：显示导出选择对话框并指定类型为 ICS
     */
    fun onExportIcsClick() {
        _uiState.value = _uiState.value.copy(
            showExportTableDialog = true,
            exportType = ExportType.ICS
        )
    }

    /**
     * 关闭所有弹窗对话框
     */
    fun dismissDialog() {
        _uiState.value = _uiState.value.copy(
            showImportTableDialog = false,
            showExportTableDialog = false,
            syncDiffSummary = null,
        )
    }

    fun dismissSyncDiff() {
        _uiState.value = _uiState.value.copy(syncDiffSummary = null)
    }

    /**
     * 当用户在弹窗中选择具体某张课表进行导入时触发
     */
    fun onImportTableSelected(tableId: String) {
        viewModelScope.launch {
            _events.send(ConversionEvent.LaunchImportFilePicker(tableId))
            dismissDialog()
        }
    }

    /**
     * 当用户在弹窗中确认导出课表时触发（根据当前 exportType 区分 JSON 或 ICS）
     */
    fun onExportTableSelected(tableId: String, alarmMinutes: Int?) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                if (_uiState.value.exportType == ExportType.JSON) {
                    val jsonModel = courseConversionRepository.exportCourseTableToJson(tableId)
                    if (jsonModel != null) {
                        val jsonString = CourseImportExport.json.encodeToString(
                            CourseImportExport.CourseTableExportModel.serializer(),
                            jsonModel
                        )
                        _events.send(ConversionEvent.LaunchExportFileCreator(jsonString))
                    } else {
                        val message = AppStrings.get(R.string.error_export_table_not_found)
                        _events.send(ConversionEvent.ShowMessage(message))
                    }
                } else if (_uiState.value.exportType == ExportType.ICS) {
                    val icsContent = courseConversionRepository.exportToIcsString(tableId, alarmMinutes)
                    if (icsContent != null) {
                        _events.send(ConversionEvent.LaunchExportIcsFileCreator(icsContent))
                    } else {
                        val message = AppStrings.get(R.string.error_ics_export_data_failed)
                        _events.send(ConversionEvent.ShowMessage(message))
                    }
                }
            } catch (e: Exception) {
                val errorMessage = e.message ?: ""
                val message = AppStrings.get(R.string.error_export_failed, errorMessage)
                _events.send(ConversionEvent.ShowMessage(message))
            } finally {
                _uiState.value = _uiState.value.copy(isLoading = false)
                dismissDialog()
            }
        }
    }

    fun handleFileImport(tableId: String, bytes: ByteArray) {
        viewModelScope.launch {
            handleJsonTextImportInternal(tableId) { bytes.decodeToString(throwOnInvalidSequence = true) }
        }
    }

    fun handleRawJsonImport(tableId: String, jsonString: String) {
        viewModelScope.launch {
            handleJsonTextImportInternal(tableId) { jsonString }
        }
    }

    private suspend fun handleJsonTextImportInternal(
        tableId: String,
        readJson: () -> String,
    ) {
        _uiState.value = _uiState.value.copy(isLoading = true)
        try {
            val importModel = withContext(Dispatchers.Default) {
                CourseImportExport.json.decodeFromString<CourseImportExport.CourseTableImportModel>(readJson())
            }
            courseConversionRepository.importCourseTableFromJson(tableId, importModel)

            val message = AppStrings.get(R.string.toast_import_success)
            _events.send(ConversionEvent.ShowMessage(message))
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            val message = AppStrings.get(R.string.error_import_failed)
            _events.send(ConversionEvent.ShowMessage(message))
        } finally {
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }

    /**
     * 一键生成当前课表 JSON 并通过系统分享面板发送（兼容小米/OPPO/vivo 互传与华为分享）
     */
    fun onShareCurrentScheduleJson(onReadyToShare: (fileName: String, jsonContent: String) -> Unit) {
        viewModelScope.launch {
            val tableId = _uiState.value.currentCourseTableId.ifBlank {
                _uiState.value.courseTables.firstOrNull()?.id.orEmpty()
            }
            if (tableId.isBlank()) {
                _events.send(ConversionEvent.ShowMessage(AppStrings.get(R.string.error_export_table_not_found)))
                return@launch
            }
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                val jsonModel = courseConversionRepository.exportCourseTableToJson(tableId)
                if (jsonModel != null) {
                    val jsonString = CourseImportExport.json.encodeToString(
                        CourseImportExport.CourseTableExportModel.serializer(),
                        jsonModel,
                    )
                    onReadyToShare("nanxinshiguang_schedule.json", jsonString)
                } else {
                    _events.send(ConversionEvent.ShowMessage(AppStrings.get(R.string.error_export_table_not_found)))
                }
            } catch (e: Exception) {
                _events.send(ConversionEvent.ShowMessage(AppStrings.get(R.string.error_export_failed, e.message.orEmpty())))
            } finally {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }

    /**
     * 点击同步到系统日历按钮触发的逻辑
     */
    fun onSyncToCalendarClick() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                val report = courseConversionRepository.syncCurrentTableToSystemCalendarReport()
                _uiState.value = _uiState.value.copy(calendarSyncReport = report)
                val message = if (report.verified) {
                    val romHint = com.wild0408.nanxinshiguang.core.platform.oem.RomDetector.current().calendarSyncHint
                    "已校验 ${report.inserted} 个日历事件，删除旧事件 ${report.deleted} 个：$romHint"
                } else {
                    "日历写入后回读校验失败，请检查日历权限和账户显示"
                }
                _events.send(ConversionEvent.ShowMessage(message))
            } catch (_: Exception) {
                val message = AppStrings.get(R.string.error_sync_calendar_failed)
                _events.send(ConversionEvent.ShowMessage(message))
            } finally {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
        }
    }
}

/**
 * 课表转换界面的 UI 状态数据类
 */
@Immutable
data class ConversionUiState(
    val isLoading: Boolean = false,
    val showImportTableDialog: Boolean = false,
    val showExportTableDialog: Boolean = false,
    val exportType: ExportType = ExportType.NONE,
    val courseTables: List<CourseTable> = emptyList(),
    val currentCourseTableId: String = "",
    val dailyAutoSyncSchedule: Boolean = false,
    val lastScheduleAutoSyncDate: String = "",
    val syncDiffSummary: ScheduleSyncDiff? = null,
    val syncDiffSemesterName: String = "",
    val calendarSyncReport: CalendarSyncReport? = null,
)

/**
 * 导出类型枚举
 */
enum class ExportType {
    NONE,
    JSON,
    ICS
}

/**
 * 界面一次性副作用事件密封类
 */
sealed class ConversionEvent {
    data class LaunchImportFilePicker(val tableId: String) : ConversionEvent()
    data class LaunchExportFileCreator(val jsonContent: String) : ConversionEvent()
    data class LaunchExportIcsFileCreator(val icsContent: String) : ConversionEvent()
    data class ShowMessage(val message: String) : ConversionEvent()
}
