package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haooz.nexioui.material.NexioMaterialLevel
import com.wild0408.nanxinshiguang.core.network.CampusNetworkDetector
import com.wild0408.nanxinshiguang.core.network.CampusNetworkState
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTableConfig
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsModel
import com.wild0408.nanxinshiguang.feature.settings.data.AppThemeMode
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.feature.settings.data.StartScreen
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateSource
import com.wild0408.nanxinshiguang.feature.onboarding.data.OnboardingBackgroundSyncer
import com.wild0408.nanxinshiguang.feature.onboarding.data.OnboardingSyncSnapshot
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.feature.exam.data.ExamScheduleRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseTableRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyScheduleAutoSync
import com.wild0408.nanxinshiguang.feature.schedule.data.TimeScheduleRepository
import com.wild0408.nanxinshiguang.core.sync.AppStartupPreloader
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateCoordinator
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateDownloadState
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toLocalDateTime
import org.koin.core.annotation.KoinViewModel
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * 界面原子状态类：包含设置页渲染所需的全部数据包
 */
@Immutable
data class SettingsUiState(
    val appSettings: AppSettingsModel = AppSettingsModel(),
    val courseConfig: CourseTableConfig? = null,
    val currentWeek: Int? = null,
    val isReady: Boolean = false
)

private const val NETWORK_CHANGE_DEBOUNCE_MILLIS = 450L

@KoinViewModel
class SettingsViewModel(
    private val appSettingsRepository: AppSettingsRepository,
    private val startupPreloader: AppStartupPreloader,
    private val updateCoordinator: UpdateCoordinator,
    private val onboardingBackgroundSyncer: OnboardingBackgroundSyncer,
    private val portalCredentialRepository: PortalCredentialRepository,
    private val examScheduleRepository: ExamScheduleRepository,
    private val campusNetworkDetector: CampusNetworkDetector,
    private val campusVpnGateway: CampusVpnGateway,
    private val courseTableRepository: CourseTableRepository,
    private val timeScheduleRepository: TimeScheduleRepository,
    private val dailyScheduleAutoSync: DailyScheduleAutoSync,
) : ViewModel() {

    val updateStatus: StateFlow<UpdateStatus> = updateCoordinator.updateStatus
    val updateDownloadState: StateFlow<UpdateDownloadState> = updateCoordinator.downloadState
    val autoPromptUpdate: StateFlow<UpdateStatus.Found?> = updateCoordinator.autoPromptUpdate
    val badgeUpdate: StateFlow<UpdateStatus.Found?> = updateCoordinator.badgeUpdate
    val onboardingSyncSnapshot: StateFlow<OnboardingSyncSnapshot> = onboardingBackgroundSyncer.snapshot
    val portalBindingState: StateFlow<PortalBindingState> = portalCredentialRepository.state
    val portalProfile: StateFlow<PortalUserProfile?> = portalCredentialRepository.profile
    val newExamCount: StateFlow<Int?> = examScheduleRepository.newExamCount

    private val _networkState = MutableStateFlow<CampusNetworkState>(CampusNetworkState.Unknown)
    val networkState: StateFlow<CampusNetworkState> = _networkState.asStateFlow()

    private val _networkProbing = MutableStateFlow(false)
    val networkProbing: StateFlow<Boolean> = _networkProbing.asStateFlow()

    val vpnState: StateFlow<CampusVpnGateway.State> = campusVpnGateway.stateFlow

    private var networkProbeJob: Job? = null

    private val _replayOnboarding = MutableStateFlow(false)
    val replayOnboarding: StateFlow<Boolean> = _replayOnboarding

    private val _easterEggInsights = MutableStateFlow<EasterEggScheduleInsights?>(null)
    val easterEggInsights: StateFlow<EasterEggScheduleInsights?> = _easterEggInsights.asStateFlow()

    init {
        viewModelScope.launch {
            portalCredentialRepository.load()
        }
        viewModelScope.launch {
            campusNetworkDetector.networkChangeVersion.collect { version ->
                launchNetworkProbe(
                    force = version > 0L,
                    debounceMillis = if (version > 0L) NETWORK_CHANGE_DEBOUNCE_MILLIS else 0L,
                )
            }
        }
    }

    /** 手动或按需重探校园网状态。 */
    fun refreshNetworkProbe(force: Boolean = false) {
        launchNetworkProbe(force = force, debounceMillis = 0L)
    }

    private fun launchNetworkProbe(force: Boolean, debounceMillis: Long) {
        networkProbeJob?.cancel()
        networkProbeJob = viewModelScope.launch {
            _networkProbing.value = true
            try {
                if (debounceMillis > 0L) {
                    delay(debounceMillis)
                }
                val detected = try {
                    if (force) campusNetworkDetector.refresh()
                    else campusNetworkDetector.detect()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    CampusNetworkState.Unknown
                }
                _networkState.value = detected
                _networkProbing.value = false
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    // 1. 基础配置流 (DataStore)
    private val appSettingsFlow = appSettingsRepository.getAppSettings()

    // 2. 动态物理配置流 (Room)
    @OptIn(ExperimentalCoroutinesApi::class)
    private val courseTableConfigFlow = appSettingsFlow.flatMapLatest { settings ->
        val id = settings.currentCourseTableId
        if (id.isNotEmpty()) appSettingsRepository.getCourseTableConfigFlow(id)
        else flowOf(null)
    }

    /**
     * 核心优化：聚合 UI 状态流
     * 使用 combine 将多个异步源合并为一个原子包，消除状态裂缝
     */
    val uiState: StateFlow<SettingsUiState> = combine(
        appSettingsFlow,
        courseTableConfigFlow
    ) { settings, config ->
        val week = if (config != null) {
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
            val rawWeek = appSettingsRepository.getWeekIndexAtDate(
                targetDate = today,
                startDateStr = config.semesterStartDate,
                firstDayOfWeekInt = config.firstDayOfWeek
            )
            rawWeek?.takeIf { it in 1..config.semesterTotalWeeks }
        } else null

        SettingsUiState(
            appSettings = settings,
            courseConfig = config,
            currentWeek = week,
            isReady = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = startupPreloader.initialSettingsSnapshot?.let { snap ->
            SettingsUiState(
                appSettings = snap.appSettings,
                courseConfig = snap.courseConfig,
                currentWeek = snap.currentWeek,
                isReady = true,
            )
        } ?: SettingsUiState()
    )

    /**
     * 是否显示非本周课程
     */
    fun onShowNonCurrentWeekChanged(show: Boolean) {
        viewModelScope.launch {
            val currentSettings = uiState.value.appSettings
            val updatedSettings = currentSettings.copy(showNonCurrentWeekCourses = show)
            appSettingsRepository.insertOrUpdateAppSettings(updatedSettings)
        }
    }

    /**
     * 是否在课表、小组件及提醒中显示已同步的考试安排
     * （DataStore 变更后由 WidgetDataSynchronizer -> SyncManager 自动触发小组件与提醒刷新）
     */
    fun onShowExamsInScheduleChanged(enabled: Boolean) {
        viewModelScope.launch {
            appSettingsRepository.setShowExamsInSchedule(enabled)
        }
    }

    /**
     * 每日打开应用时后台静默同步课表、考试与成绩，并在有变动时发送提醒
     */
    fun onDailyAutoSyncChanged(enabled: Boolean) {
        viewModelScope.launch {
            appSettingsRepository.setDailyAutoSyncSchedule(enabled)
            if (enabled) {
                dailyScheduleAutoSync.triggerIfDue()
            }
        }
    }

    /**
     * 更新周末显示
     */
    fun onShowWeekendsChanged(show: Boolean) {
        viewModelScope.launch {
            uiState.value.courseConfig?.let { currentConfig ->
                val update = if (!show) {
                    currentConfig.copy(showWeekends = false, firstDayOfWeek = DayOfWeek.MONDAY.isoDayNumber)
                } else {
                    currentConfig.copy(showWeekends = true)
                }
                appSettingsRepository.insertOrUpdateCourseConfig(update)
            }
        }
    }

    /**
     * 更新起始日期
     */
    fun onSemesterStartDateSelected(selectedDateMillis: Long?) {
        viewModelScope.launch {
            val dateMillis = selectedDateMillis ?: return@launch
            uiState.value.courseConfig?.let { currentConfig ->
                val selectedDate = Instant.fromEpochMilliseconds(dateMillis)
                    .toLocalDateTime(TimeZone.currentSystemDefault()).date
                val newConfig = currentConfig.copy(
                    semesterStartDate = selectedDate.toString()
                )
                appSettingsRepository.insertOrUpdateCourseConfig(newConfig)
            }
        }
    }

    /**
     * 更新总周数
     */
    fun onSemesterTotalWeeksSelected(totalWeeks: Int) {
        viewModelScope.launch {
            uiState.value.courseConfig?.let {
                appSettingsRepository.insertOrUpdateCourseConfig(it.copy(semesterTotalWeeks = totalWeeks))
            }
        }
    }

    /**
     * 手动对齐周数 (联动：反向推算开学日期)
     */
    fun onCurrentWeekManuallySet(weekNumber: Int?) {
        viewModelScope.launch {
            appSettingsRepository.setSemesterStartDateFromWeek(weekNumber)
        }
    }

    /**
     * 更新每周起始日
     */
    fun onFirstDayOfWeekSelected(dayOfWeekInt: Int) {
        viewModelScope.launch {
            uiState.value.courseConfig?.let { currentConfig ->
                appSettingsRepository.insertOrUpdateCourseConfig(currentConfig.copy(firstDayOfWeek = dayOfWeekInt))
            }
        }
    }

    /**
     * 更新应用启动时的默认主页
     */
    fun onStartScreenChanged(newScreen: StartScreen) {
        viewModelScope.launch {
            val currentSettings = uiState.value.appSettings
            val updatedSettings = currentSettings.copy(startScreen = newScreen)
            appSettingsRepository.insertOrUpdateAppSettings(updatedSettings)
        }
    }

    /**
     * 主题模式 (跟随系统/亮色/深色)
     */
    fun onThemeModeChanged(newMode: AppThemeMode) {
        viewModelScope.launch {
            val currentSettings = uiState.value.appSettings
            val updatedSettings = currentSettings.copy(themeMode = newMode)
            appSettingsRepository.insertOrUpdateAppSettings(updatedSettings)
        }
    }

    fun onMaterialLevelChanged(level: NexioMaterialLevel) {
        viewModelScope.launch {
            appSettingsRepository.insertOrUpdateAppSettings(uiState.value.appSettings.copy(materialLevel = level))
        }
    }

    fun onTrueProgressiveBlurChanged(enabled: Boolean) {
        viewModelScope.launch {
            appSettingsRepository.insertOrUpdateAppSettings(uiState.value.appSettings.copy(trueProgressiveBlur = enabled))
        }
    }

    fun onPredictiveBackEnabledChanged(enabled: Boolean) {
        viewModelScope.launch {
            appSettingsRepository.insertOrUpdateAppSettings(uiState.value.appSettings.copy(predictiveBackEnabled = enabled))
        }
    }

    fun onHapticFeedbackEnabledChanged(enabled: Boolean) {
        viewModelScope.launch {
            appSettingsRepository.insertOrUpdateAppSettings(uiState.value.appSettings.copy(hapticFeedbackEnabled = enabled))
        }
    }

    /**
     * 动态取色开关 (Material You)
     */
    fun onUseDynamicColorChanged(enabled: Boolean) {
        viewModelScope.launch {
            val currentSettings = uiState.value.appSettings
            val updatedSettings = currentSettings.copy(useDynamicColor = enabled)
            appSettingsRepository.insertOrUpdateAppSettings(updatedSettings)
        }
    }

    /**
     * 自定义浅色模式种子色（传 Color 则修改，传 null 则重置）
     */
    fun onCustomLightPrimaryChanged(color: Color? = null) {
        viewModelScope.launch {
            val currentSettings = uiState.value.appSettings
            val newColorArgb = color?.toArgb()?.toLong()
                ?: AppSettingsModel().customLightPrimary

            val updatedSettings = currentSettings.copy(
                customLightPrimary = newColorArgb
            )
            appSettingsRepository.insertOrUpdateAppSettings(updatedSettings)
        }
    }

    /**
     * 自定义深色模式种子色（传 Color 则修改，传 null 则重置）
     */
    fun onCustomDarkPrimaryChanged(color: Color? = null) {
        viewModelScope.launch {
            val currentSettings = uiState.value.appSettings
            val newColorArgb = color?.toArgb()?.toLong()
                ?: AppSettingsModel().customDarkPrimary

            val updatedSettings = currentSettings.copy(
                customDarkPrimary = newColorArgb
            )
            appSettingsRepository.insertOrUpdateAppSettings(updatedSettings)
        }
    }

    /**
     * 更新开发者模式开关状态
     */
    fun onDeveloperModeChanged(enabled: Boolean) {
        viewModelScope.launch {
            val currentSettings = uiState.value.appSettings
            val updatedSettings = currentSettings.copy(developerModeEnabled = enabled)
            appSettingsRepository.insertOrUpdateAppSettings(updatedSettings)
        }
    }

    /**
     * 切换软件检查更新渠道（Gitee / GitHub）
     */
    fun onUpdateSourceChanged(source: UpdateSource) {
        updateCoordinator.onUpdateSourceChanged(source)
    }

    /**
     * 切换启动时自动检查更新开关
     */
    fun onAutoCheckUpdateEnabledChanged(enabled: Boolean) {
        updateCoordinator.onAutoCheckEnabledChanged(enabled)
    }

    /**
     * 手动检查软件更新
     */
    fun checkForUpdate(currentVersionName: String) {
        updateCoordinator.checkManually(currentVersionName)
    }

    /**
     * 应用内流式下载安装包并执行 SHA-256 与 APK 包体完整性校验。
     */
    fun startUpdateDownload(found: UpdateStatus.Found, forceRedownload: Boolean = false) {
        updateCoordinator.startDownload(found = found, forceRedownload = forceRedownload)
    }

    /** 取消当前进行中的下载（保留断点临时文件便于下次续传）。 */
    fun cancelUpdateDownload() {
        updateCoordinator.cancelDownload()
    }

    /** 关闭启动自动弹窗（保留红点提醒）。 */
    fun dismissAutoPromptUpdate() {
        updateCoordinator.dismissAutoPrompt()
    }

    /** 忽略指定版本（关闭弹窗并清除红点，直到有更新的版本发布）。 */
    fun ignoreUpdateVersion(versionName: String) {
        updateCoordinator.ignoreVersion(versionName)
    }

    /** 重置一次性提示态（例如消费 Latest 提示后） */
    fun acknowledgeLatestUpdate() {
        updateCoordinator.acknowledgeLatest()
    }

    /** 标记初次启动引导已完成 */
    fun completeOnboarding() {
        _replayOnboarding.value = false
        viewModelScope.launch {
            appSettingsRepository.setHasCompletedOnboarding(true)
        }
    }

    /** 消费新增考试一次性提示 */
    fun consumeNewExamNotice() {
        examScheduleRepository.consumeNewExamNotice()
    }

    /** 从“设置 -> 更多选项”触发重温欢迎引导（不修改既有持久化课表与偏好） */
    fun requestReplayOnboarding() {
        onboardingBackgroundSyncer.resetForReplay()
        _replayOnboarding.value = true
    }

    /** 在引导页内直接开关上课提醒 */
    fun onReminderEnabledChanged(enabled: Boolean) {
        viewModelScope.launch {
            appSettingsRepository.setReminderEnabled(enabled)
        }
    }

    /** 加载关于页彩蛋的本地课表洞察数据（零网络请求） */
    fun loadEasterEggInsights() {
        viewModelScope.launch(Dispatchers.Default) {
            val currentState = uiState.value
            val currentWeek = currentState.currentWeek
            val totalWeeks = currentState.courseConfig?.semesterTotalWeeks
            try {
                val activeTableId = currentState.appSettings.currentCourseTableId
                    .ifBlank {
                        courseTableRepository.getAllCourseTables().first().firstOrNull()?.id.orEmpty()
                    }
                if (activeTableId.isBlank()) {
                    _easterEggInsights.value = EasterEggScheduleInsights(
                        currentWeek = currentWeek,
                        totalWeeks = totalWeeks,
                    )
                    return@launch
                }
                val courses = courseTableRepository
                    .getCoursesWithWeeksByTableId(activeTableId)
                    .first()
                    .map { it.course }
                val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
                val timeSlots = timeScheduleRepository.getEffectiveTimeSlotsOnce(activeTableId, today)
                _easterEggInsights.value = EasterEggInsightsCalculator.compute(
                    courses = courses,
                    timeSlots = timeSlots,
                    currentWeek = currentWeek,
                    totalWeeks = totalWeeks,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _easterEggInsights.value = EasterEggScheduleInsights(
                    currentWeek = currentWeek,
                    totalWeeks = totalWeeks,
                )
            }
        }
    }
}
