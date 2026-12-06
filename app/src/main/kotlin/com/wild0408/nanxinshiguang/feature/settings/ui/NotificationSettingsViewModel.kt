package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.schedule.data.ApiDateImporter
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
import com.wild0408.nanxinshiguang.feature.settings.data.AutoControlMode
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.KoinViewModel

/**
 * 通知设置页面弹窗状态
 */
sealed interface NotificationDialogType {
    data object None : NotificationDialogType
    data object EditRemindMinutes : NotificationDialogType
    data object AutoModeSelection : NotificationDialogType
    data object ClearConfirmation : NotificationDialogType
    data object ViewSkippedDates : NotificationDialogType
}

/**
 * 通知设置页面 UI 状态
 *
 * @property reminderEnabled 课程提醒开关
 * @property remindBeforeMinutes 提前提醒分钟数
 * @property skippedDates 跳过的节假日日期集合
 * @property isLoading 是否正在加载或导入数据
 * @property exactAlarmStatus 系统精确闹钟权限允许状态
 * @property dndPermissionStatus 系统勿扰权限允许状态
 * @property autoModeEnabled 自动模式（勿扰/静音）开关
 * @property autoControlMode 自动控制模式类型
 * @property compatWearableSync 穿戴设备兼容同步开关
 * @property activeDialog 当前展示的弹窗类型
 */
@Immutable
data class NotificationSettingsUiState(
    val reminderEnabled: Boolean = false,
    val remindBeforeMinutes: Int = 15,
    val skippedDates: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val exactAlarmStatus: Boolean = false,
    val dndPermissionStatus: Boolean = false,
    val notificationStatus: Boolean = false,
    val promotedNotificationStatus: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val courseChannelDemoted: Boolean = false,
    val autoModeEnabled: Boolean = false,
    val autoControlMode: AutoControlMode = AutoControlMode.DND,
    val compatWearableSync: Boolean = false,
    val highPriorityAlarmEnabled: Boolean = false,
    val bulletinNotifyEnabled: Boolean = false,
    val bulletinRuleCount: Int = 0,
    val activeDialog: NotificationDialogType = NotificationDialogType.None
)

/**
 * 通知设置 ViewModel
 *
 * 负责管理通知设置页面的 UI 状态及与配置存储库的数据持久化交互。
 */
@KoinViewModel
class NotificationSettingsViewModel(
    private val appSettingsRepository: AppSettingsRepository,
    private val bulletinRepository: BulletinRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NotificationSettingsUiState())
    val uiState: StateFlow<NotificationSettingsUiState> = _uiState.asStateFlow()

    init {
        loadSettings()
        observeBulletinSubscription()
    }

    /**
     * 加载本地通知设置配置
     */
    private fun loadSettings() {
        viewModelScope.launch {
            appSettingsRepository.getAppSettings().collect { settings ->
                _uiState.value = _uiState.value.copy(
                    reminderEnabled = settings.reminderEnabled,
                    remindBeforeMinutes = settings.remindBeforeMinutes,
                    skippedDates = settings.skippedDates,
                    autoModeEnabled = settings.autoModeEnabled,
                    autoControlMode = settings.autoControlMode,
                    compatWearableSync = settings.compatWearableSync,
                    highPriorityAlarmEnabled = settings.highPriorityAlarmEnabled,
                )
            }
        }
    }

    private fun observeBulletinSubscription() {
        viewModelScope.launch {
            bulletinRepository.subscription.collect { config ->
                _uiState.value = _uiState.value.copy(
                    bulletinNotifyEnabled = config.notifyEnabled && config.hasRules,
                    bulletinRuleCount = config.categoryIds.size + config.keywords.size,
                )
            }
        }
    }

    /**
     * 显示指定的弹窗
     */
    fun showDialog(type: NotificationDialogType) {
        _uiState.value = _uiState.value.copy(activeDialog = type)
    }

    /**
     * 关闭当前弹窗
     */
    fun dismissDialog() {
        _uiState.value = _uiState.value.copy(activeDialog = NotificationDialogType.None)
    }

    /**
     * 更新精确闹钟权限允许状态
     */
    fun updateExactAlarmStatus(hasPermission: Boolean) {
        _uiState.value = _uiState.value.copy(exactAlarmStatus = hasPermission)
    }

    /**
     * 更新勿扰权限允许状态
     */
    fun updateDndPermissionStatus(hasPermission: Boolean) {
        _uiState.value = _uiState.value.copy(dndPermissionStatus = hasPermission)
    }

    /**
     * 更新通知权限允许状态
     */
    fun updateNotificationStatus(hasPermission: Boolean) {
        _uiState.value = _uiState.value.copy(notificationStatus = hasPermission)
    }

    /**
     * 更新 Android 16+ 实况/实时通知权限允许状态
     */
    fun updatePromotedNotificationStatus(hasPermission: Boolean) {
        _uiState.value = _uiState.value.copy(promotedNotificationStatus = hasPermission)
    }

    /**
     * 更新系统电池优化豁免（后台无限制）状态
     */
    fun updateBatteryOptimizationStatus(ignored: Boolean) {
        _uiState.value = _uiState.value.copy(batteryOptimizationIgnored = ignored)
    }

    /**
     * 更新课程提醒通道是否被国产系统降级折叠的状态
     */
    fun updateCourseChannelDemoted(demoted: Boolean) {
        _uiState.value = _uiState.value.copy(courseChannelDemoted = demoted)
    }

    /**
     * 更新高优先级准时提醒（AlarmClock 调度）开关状态
     */
    fun updateHighPriorityAlarmEnabled(isEnabled: Boolean) {
        viewModelScope.launch {
            val currentSettings = appSettingsRepository.getAppSettings().first()
            appSettingsRepository.insertOrUpdateAppSettings(
                currentSettings.copy(highPriorityAlarmEnabled = isEnabled),
            )
        }
    }

    /**
     * 更新课程提醒开关状态
     */
    fun updateReminderEnabled(isEnabled: Boolean) {
        viewModelScope.launch {
            val currentSettings = appSettingsRepository.getAppSettings().first()
            appSettingsRepository.insertOrUpdateAppSettings(currentSettings.copy(reminderEnabled = isEnabled))
        }
    }

    /**
     * 更新穿戴设备兼容同步开关状态
     */
    fun updateCompatWearableSync(isEnabled: Boolean) {
        viewModelScope.launch {
            val currentSettings = appSettingsRepository.getAppSettings().first()
            appSettingsRepository.insertOrUpdateAppSettings(currentSettings.copy(compatWearableSync = isEnabled))
        }
    }

    /**
     * 保存提前提醒分钟数并关闭弹窗
     */
    fun updateRemindBeforeMinutes(minutes: Int) {
        viewModelScope.launch {
            val currentSettings = appSettingsRepository.getAppSettings().first()
            appSettingsRepository.insertOrUpdateAppSettings(currentSettings.copy(remindBeforeMinutes = minutes))
            dismissDialog()
        }
    }

    /**
     * 更新自动模式开关状态及控制类型，更新完成后关闭弹窗
     */
    fun updateAutoMode(isEnabled: Boolean, newControlMode: AutoControlMode) {
        viewModelScope.launch {
            val currentSettings = appSettingsRepository.getAppSettings().first()
            appSettingsRepository.insertOrUpdateAppSettings(
                currentSettings.copy(
                    autoModeEnabled = isEnabled,
                    autoControlMode = newControlMode
                )
            )
            dismissDialog()
        }
    }

    /**
     * 从网络同步并更新节假日跳过日期
     *
     * @param onResult 导入结果回调
     */
    fun updateHolidays(onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    ApiDateImporter.importAndSaveSkippedDates(appSettingsRepository)
                }
            }
            _uiState.value = _uiState.value.copy(isLoading = false)
            onResult(result)
        }
    }

    /**
     * 清除所有已跳过的节假日日期
     *
     * @param onResult 清除结果回调
     */
    fun clearSkippedDates(onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = runCatching {
                val currentSettings = appSettingsRepository.getAppSettings().first()
                appSettingsRepository.insertOrUpdateAppSettings(currentSettings.copy(skippedDates = emptySet()))
            }
            if (result.isSuccess) dismissDialog()
            onResult(result)
        }
    }
}