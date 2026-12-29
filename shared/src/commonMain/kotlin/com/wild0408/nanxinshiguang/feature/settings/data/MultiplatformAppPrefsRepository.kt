package com.wild0408.nanxinshiguang.feature.settings.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import okio.Path
import kotlin.concurrent.Volatile

private const val PREFS_TAG = "MultiplatformAppPrefs"
private const val PREFS_FILE = "app_prefs_kmp_v1.json"

/**
 * 跨平台外观、课表显示与网格样式偏好快照（供 Desktop / iOS / HarmonyOS 持久化）。
 */
@Serializable
data class MultiplatformAppPrefs(
    val themeModeName: String = "LIGHT",
    val materialLevelName: String = "Liquid",
    val trueProgressiveBlur: Boolean = true,
    val showWeekends: Boolean = false,
    val showNonCurrentWeek: Boolean = false,
    val showExamsInSchedule: Boolean = true,
    val startScreenName: String = "COURSE_SCHEDULE",
    val sectionHeightDp: Float = 66f,
    val courseCornerRadiusDp: Float = 10f,
    val courseBlockAlpha: Float = 0.94f,
    val fontScale: Float = 1f,
    val hideGridLines: Boolean = false,
    val hideSectionTime: Boolean = false,
    val hideDateUnderDay: Boolean = false,
    val hideLocation: Boolean = false,
    val hideTeacher: Boolean = false,
    val textAlignCenterHorizontal: Boolean = false,
    val wallpaperFileName: String = "",
    val wallpaperBlurDp: Float = 0f,
    val wallpaperDimAlpha: Float = 0.25f,
    /** 是否启用跨端课程提醒（iOS / 鸿蒙 / 桌面共享配置）。 */
    val reminderEnabled: Boolean = false,
    /** 课前提前提醒分钟数（默认 15 分钟，范围 1..120）。 */
    val remindBeforeMinutes: Int = 15,
    /** 跳过提醒的节假日日期集合（ISO yyyy-MM-dd）。 */
    val skippedDates: Set<String> = emptySet(),
    /** 是否已完成首次欢迎引导（共享根 iOS / 鸿蒙 / 桌面宿主复用）。 */
    val hasCompletedOnboarding: Boolean = false,
    /** 已完成或已阅览的最高引导版本号（与 OnboardingReleaseConfig.CURRENT_ONBOARDING_VERSION 对比）。 */
    val completedOnboardingVersion: Int = 0,
    /** 是否开启每日打开应用时后台静默更新课表、考试与成绩，并在有变动时发送提醒。 */
    val dailyAutoSyncSchedule: Boolean = true,
    /** 宿舍电费低余额预警阈值（度，<= 0 表示关闭预警）。 */
    val electricityLowThresholdKwh: Float = 15f,
    /** 校园一卡通低余额预警阈值（元，<= 0 表示关闭预警）。 */
    val campusCardLowThresholdYuan: Float = 20f,
    /** 上次电费低余额提醒时间戳（ms，用于 24h 防重复）。 */
    val lastElectricityAlertAtMs: Long = 0L,
    /** 上次一卡通低余额提醒时间戳（ms，用于 24h 防重复）。 */
    val lastCampusCardAlertAtMs: Long = 0L,
    /** 上次每日自动同步成功的日期（YYYY-MM-DD）。 */
    val lastScheduleAutoSyncDate: String = "",
)

class MultiplatformAppPrefsRepository(
    filesDir: Path,
    dispatchers: AppDispatchers = DefaultAppDispatchers,
) {
    private val store = JsonFileStore.fromPath(
        path = filesDir / PREFS_FILE,
        serializer = MultiplatformAppPrefs.serializer(),
        dispatchers = dispatchers,
        logTag = PREFS_TAG,
    )

    private val mutex = Mutex()

    @Volatile
    private var loaded = false

    private val _state = MutableStateFlow(MultiplatformAppPrefs())
    val state: StateFlow<MultiplatformAppPrefs> = _state.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    suspend fun ensureLoaded() {
        if (loaded) {
            _isLoaded.value = true
            return
        }
        mutex.withLock {
            if (loaded) return
            val persisted = store.readOrNull()
            if (persisted != null) {
                _state.value = persisted
            }
            loaded = true
            _isLoaded.value = true
        }
    }

    suspend fun update(transform: (MultiplatformAppPrefs) -> MultiplatformAppPrefs) {
        ensureLoaded()
        mutex.withLock {
            val next = transform(_state.value)
            if (next == _state.value) return
            _state.value = next
            store.write(next)
        }
    }

    suspend fun resetStyle() {
        update { cur ->
            val defaults = MultiplatformAppPrefs()
            cur.copy(
                sectionHeightDp = defaults.sectionHeightDp,
                courseCornerRadiusDp = defaults.courseCornerRadiusDp,
                courseBlockAlpha = defaults.courseBlockAlpha,
                fontScale = defaults.fontScale,
                hideGridLines = defaults.hideGridLines,
                hideSectionTime = defaults.hideSectionTime,
                hideDateUnderDay = defaults.hideDateUnderDay,
                hideLocation = defaults.hideLocation,
                hideTeacher = defaults.hideTeacher,
                textAlignCenterHorizontal = defaults.textAlignCenterHorizontal,
                wallpaperFileName = defaults.wallpaperFileName,
                wallpaperBlurDp = defaults.wallpaperBlurDp,
                wallpaperDimAlpha = defaults.wallpaperDimAlpha,
            )
        }
    }
}
