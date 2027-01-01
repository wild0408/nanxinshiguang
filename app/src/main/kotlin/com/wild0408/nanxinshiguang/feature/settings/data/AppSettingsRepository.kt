package com.wild0408.nanxinshiguang.feature.settings.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTableConfig
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTableConfigDao
import com.wild0408.nanxinshiguang.core.storage.db.main.CourseTableDao
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.char
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.toLocalDateTime
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single
import kotlin.time.Clock
import com.wild0408.nanxinshiguang.core.common.AppLog

private const val TAG = "AppSettingsRepository"

/**
 * 应用配置领域仓库
 *
 * 核心职责：
 * 1. 协调全局偏好设置 (DataStore) 与课表物理配置 (Room) 之间的数据流。
 * 2. 提供时间维度计算算法（周次偏移、日期回溯）。
 */
@Single
class AppSettingsRepository(
    @Named("AppSettings") private val dataStore: DataStore<Preferences>,
    private val courseTableDao: CourseTableDao,
    private val courseTableConfigDao: CourseTableConfigDao
) {
    private val DATE_FORMATTER = LocalDate.Format {
        year()
        char('-')
        monthNumber()
        char('-')
        day()
    }

    /**
     * 课表配置模板
     * 当 DataStore 选中的课表在数据库中尚未初始化配置时，以此模板为基础进行创建。
     */
    private val COURSE_CONFIG_TEMPLATE = CourseTableConfig(
        courseTableId = "",
        showWeekends = false,
        semesterStartDate = null,
        semesterTotalWeeks = 20,
        firstDayOfWeek = DayOfWeek.MONDAY.isoDayNumber
    )

    // 应用全局设置 (DataStore)

    /**
     * 获取应用设置数据流。
     */
    fun getAppSettings(): Flow<AppSettingsModel> = dataStore.data.map { prefs ->
        val dbFirstTableId = courseTableDao.getFirstTableOnce()?.id ?: ""

        AppSettingsModel.fromPreferences(prefs, dbFirstTableId)
    }

    /**
     * 获取一次性的应用设置快照。
     */
    suspend fun getAppSettingsOnce(): AppSettingsModel {
        return getAppSettings().first()
    }

    /**
     * 更新应用设置。
     * 将对象解构并原子化地写入 DataStore。
     */
    suspend fun insertOrUpdateAppSettings(newSettings: AppSettingsModel) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_CURRENT_COURSE_TABLE_ID] = newSettings.currentCourseTableId
            prefs[AppSettingsModel.KEY_REMINDER_ENABLED] = newSettings.reminderEnabled
            prefs[AppSettingsModel.KEY_REMIND_BEFORE_MINUTES] = newSettings.remindBeforeMinutes
            prefs[AppSettingsModel.KEY_SKIPPED_DATES] = newSettings.skippedDates
            prefs[AppSettingsModel.KEY_AUTO_MODE_ENABLED] = newSettings.autoModeEnabled
            prefs[AppSettingsModel.KEY_AUTO_CONTROL_MODE] = newSettings.autoControlMode.value
            prefs[AppSettingsModel.KEY_COMPAT_WEARABLE_SYNC] = newSettings.compatWearableSync
            prefs[AppSettingsModel.KEY_HIGH_PRIORITY_ALARM_ENABLED] = newSettings.highPriorityAlarmEnabled
            prefs[AppSettingsModel.KEY_SHOW_NON_CURRENT_WEEK_COURSES] = newSettings.showNonCurrentWeekCourses
            prefs[AppSettingsModel.KEY_SHOW_EXAMS_IN_SCHEDULE] = newSettings.showExamsInSchedule
            prefs[AppSettingsModel.KEY_START_SCREEN] = newSettings.startScreen.value
            prefs[AppSettingsModel.KEY_THEME_MODE] = newSettings.themeMode.value
            prefs[AppSettingsModel.KEY_USE_DYNAMIC_COLOR] = newSettings.useDynamicColor
            prefs[AppSettingsModel.KEY_CUSTOM_LIGHT_PRIMARY] = newSettings.customLightPrimary
            prefs[AppSettingsModel.KEY_CUSTOM_DARK_PRIMARY] = newSettings.customDarkPrimary
            prefs[AppSettingsModel.KEY_DEVELOPER_MODE_ENABLED] = newSettings.developerModeEnabled
            prefs[AppSettingsModel.KEY_MATERIAL_LEVEL] = newSettings.materialLevel.name
            prefs[AppSettingsModel.KEY_TRUE_PROGRESSIVE_BLUR] = newSettings.trueProgressiveBlur
            prefs[AppSettingsModel.KEY_PREDICTIVE_BACK_ENABLED] = newSettings.predictiveBackEnabled
            prefs[AppSettingsModel.KEY_HAPTIC_FEEDBACK_ENABLED] = newSettings.hapticFeedbackEnabled
            prefs[AppSettingsModel.KEY_DAILY_AUTO_SYNC_SCHEDULE] = newSettings.dailyAutoSyncSchedule
            prefs[AppSettingsModel.KEY_WALLPAPER_DIM_ALPHA] = newSettings.wallpaperDimAlpha.coerceIn(0f, 0.75f)
            prefs[AppSettingsModel.KEY_WALLPAPER_BLUR_DP] = newSettings.wallpaperBlurDp.coerceIn(0f, 24f)
            prefs[AppSettingsModel.KEY_UPDATE_SOURCE] = newSettings.updateSource.value
            prefs[AppSettingsModel.KEY_AUTO_CHECK_UPDATE_ENABLED] = newSettings.autoCheckUpdateEnabled
            prefs[AppSettingsModel.KEY_LAST_AUTO_UPDATE_CHECK_AT_MS] = newSettings.lastAutoUpdateCheckAtMs
            prefs[AppSettingsModel.KEY_IGNORED_UPDATE_VERSION] = newSettings.ignoredUpdateVersion
            prefs[AppSettingsModel.KEY_LAST_PROMPTED_UPDATE_VERSION] = newSettings.lastPromptedUpdateVersion
            prefs[AppSettingsModel.KEY_CACHED_FOUND_UPDATE_JSON] = newSettings.cachedFoundUpdateJson
            prefs[AppSettingsModel.KEY_HAS_COMPLETED_ONBOARDING] = newSettings.hasCompletedOnboarding
            prefs[AppSettingsModel.KEY_COMPLETED_ONBOARDING_VERSION] = newSettings.completedOnboardingVersion
            prefs[AppSettingsModel.KEY_ELECTRICITY_LOW_THRESHOLD_KWH] = newSettings.electricityLowThresholdKwh.coerceAtLeast(0f)
            prefs[AppSettingsModel.KEY_LAST_ELECTRICITY_ALERT_AT_MS] = newSettings.lastElectricityAlertAtMs
        }
    }

    /** 原子标记是否已完成初次启动引导，并记录已阅览的引导版本号。 */
    suspend fun setHasCompletedOnboarding(
        completed: Boolean,
        onboardingVersion: Int = if (completed) {
            com.wild0408.nanxinshiguang.feature.onboarding.OnboardingReleaseConfig.CURRENT_ONBOARDING_VERSION
        } else {
            0
        },
    ) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_HAS_COMPLETED_ONBOARDING] = completed
            prefs[AppSettingsModel.KEY_COMPLETED_ONBOARDING_VERSION] = onboardingVersion
        }
    }

    /** 原子更新上课提醒总开关。 */
    suspend fun setReminderEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_REMINDER_ENABLED] = enabled
        }
    }

    /** 原子更新是否在课表、小组件及提醒中显示已同步的考试安排。 */
    suspend fun setShowExamsInSchedule(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_SHOW_EXAMS_IN_SCHEDULE] = enabled
        }
    }

    /** 原子更新软件检查更新渠道（Gitee / GitHub）。 */
    suspend fun setUpdateSource(source: com.wild0408.nanxinshiguang.feature.settings.data.UpdateSource) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_UPDATE_SOURCE] = source.value
        }
    }

    /** 原子更新启动自动检查更新开关。 */
    suspend fun setAutoCheckUpdateEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_AUTO_CHECK_UPDATE_ENABLED] = enabled
        }
    }

    /** 原子记录最近一次自动检查更新成功时间戳（毫秒）。 */
    suspend fun updateLastAutoUpdateCheckAtMs(timestampMs: Long) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_LAST_AUTO_UPDATE_CHECK_AT_MS] = timestampMs
        }
    }

    /** 原子记录用户忽略的远端版本号。 */
    suspend fun setIgnoredUpdateVersion(versionName: String) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_IGNORED_UPDATE_VERSION] = versionName
        }
    }

    /** 原子记录已自动弹出提示过的远端版本号。 */
    suspend fun setLastPromptedUpdateVersion(versionName: String) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_LAST_PROMPTED_UPDATE_VERSION] = versionName
        }
    }

    /** 原子持久化已发现的新版本缓存 JSON（为空表示清除）。 */
    suspend fun setCachedFoundUpdateJson(json: String) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_CACHED_FOUND_UPDATE_JSON] = json
        }
    }

    /** 原子更新每日自动更新课表开关。 */
    suspend fun setDailyAutoSyncSchedule(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_DAILY_AUTO_SYNC_SCHEDULE] = enabled
        }
    }

    private val portalKey = stringSetPreferencesKey("portal_table_binding")
    private val examKey = stringPreferencesKey("exam_sync_date")
    private val gradeKey = stringPreferencesKey("grade_sync_date")

    suspend fun portalBinding() = dataStore.data.first()[portalKey].orEmpty()
    suspend fun bindPortalTable(binding: Set<String>) {
        dataStore.edit { it[portalKey] = binding }
    }

    suspend fun restoredTable(tableId: String) {
        dataStore.edit {
            it[AppSettingsModel.KEY_CURRENT_COURSE_TABLE_ID] = tableId
            it.remove(portalKey)
            it.remove(AppSettingsModel.KEY_LAST_SCHEDULE_AUTO_SYNC_DATE)
        }
    }

    suspend fun examSyncDate() = dataStore.data.first()[examKey]
    suspend fun gradeSyncDate() = dataStore.data.first()[gradeKey]
    suspend fun markExamSync(date: String) { dataStore.edit { it[examKey] = date } }
    suspend fun markGradeSync(date: String) { dataStore.edit { it[gradeKey] = date } }

    /** 原子记录最近一次课表自动同步成功的日期（YYYY-MM-DD）。 */
    suspend fun updateLastScheduleAutoSyncDate(dateStr: String) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_LAST_SCHEDULE_AUTO_SYNC_DATE] = dateStr
        }
    }

    /** 原子更新课表壁纸压暗遮罩不透明度。 */
    suspend fun setWallpaperDimAlpha(alpha: Float) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_WALLPAPER_DIM_ALPHA] = alpha.coerceIn(0f, 0.75f)
        }
    }

    /** 原子更新课表壁纸模糊半径（dp）。 */
    suspend fun setWallpaperBlurDp(blurDp: Float) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_WALLPAPER_BLUR_DP] = blurDp.coerceIn(0f, 24f)
        }
    }

    /** 原子更新宿舍电费低电量预警阈值（度，<= 0 表示关闭）。 */
    suspend fun setElectricityLowThreshold(thresholdKwh: Float) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_ELECTRICITY_LOW_THRESHOLD_KWH] = thresholdKwh.coerceAtLeast(0f)
        }
    }

    /** 原子记录上次触发低电费本地提醒时间戳（毫秒）。 */
    suspend fun setLastElectricityAlertAtMs(timestampMs: Long) {
        dataStore.edit { prefs ->
            prefs[AppSettingsModel.KEY_LAST_ELECTRICITY_ALERT_AT_MS] = timestampMs
        }
    }

    // 课表具体物理配置 (Room)

    /**
     * 根据课表ID获取一次性配置快照。
     */
    suspend fun getCourseConfigOnce(tableId: String): CourseTableConfig? {
        return courseTableConfigDao.getConfigOnce(tableId)
    }

    /**
     * 根据课表ID实时获取配置数据流。
     */
    fun getCourseTableConfigFlow(courseTableId: String): Flow<CourseTableConfig?> {
        return courseTableConfigDao.getConfigById(courseTableId)
    }

    /**
     * 更新或插入特定课表的物理配置。
     */
    suspend fun insertOrUpdateCourseConfig(newConfig: CourseTableConfig) {
        val constrainedConfig = when {
            newConfig.firstDayOfWeek == DayOfWeek.SUNDAY.isoDayNumber -> {
                newConfig.copy(showWeekends = true)
            }
            !newConfig.showWeekends -> {
                newConfig.copy(firstDayOfWeek = DayOfWeek.MONDAY.isoDayNumber)
            }
            else -> newConfig
        }
        courseTableConfigDao.insertOrUpdate(constrainedConfig)
    }

    // 业务算法 (时间、周次计算)

    /**
     * 核心周次偏移算法。
     */
    fun getWeekIndexAtDate(
        targetDate: LocalDate,
        startDateStr: String?,
        firstDayOfWeekInt: Int
    ): Int? {
        if (startDateStr.isNullOrEmpty()) return null
        return try {
            val targetFirstDayOfWeek = DayOfWeek(firstDayOfWeekInt)
            val parsedStartDate = LocalDate.parse(startDateStr, DATE_FORMATTER)

            val alignedStartDate = getPreviousOrSameDayOfWeek(parsedStartDate, targetFirstDayOfWeek)
            val alignedTargetDate = getPreviousOrSameDayOfWeek(targetDate, targetFirstDayOfWeek)

            val diffDays = alignedTargetDate.toEpochDays() - alignedStartDate.toEpochDays()
            val diffWeeks = (diffDays / 7).toInt()
            diffWeeks + 1
        } catch (e: Exception) {
            AppLog.e(TAG, "计算指定日期所在周次失败", e)
            null
        }
    }

    /**
     * 基于当前数据库/DataStore状态计算当前自然周次。
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun calculateCurrentWeekFromDb(): Flow<Int?> = getAppSettings().flatMapLatest { appSettings ->
        val currentCourseId = appSettings.currentCourseTableId.ifEmpty {
            return@flatMapLatest flowOf(null)
        }
        courseTableConfigDao.getConfigById(currentCourseId).map { config ->
            if (config == null) return@map null
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
            val rawWeek = getWeekIndexAtDate(
                targetDate = today,
                startDateStr = config.semesterStartDate,
                firstDayOfWeekInt = config.firstDayOfWeek
            ) ?: return@map null
            if (rawWeek in 1..config.semesterTotalWeeks) rawWeek else null
        }
    }

    /**
     * 根据目标周数反推开学日期。
     */
    suspend fun setSemesterStartDateFromWeek(week: Int?) {
        val appSettings = getAppSettingsOnce()
        val currentCourseId = appSettings.currentCourseTableId.ifEmpty { return }

        val currentConfig = courseTableConfigDao.getConfigOnce(currentCourseId)
            ?: COURSE_CONFIG_TEMPLATE.copy(courseTableId = currentCourseId)

        val newStartDate = if (week != null) {
            calculateSemesterStartDate(week, currentConfig.firstDayOfWeek)
        } else {
            null
        }

        val updatedConfig = currentConfig.copy(semesterStartDate = newStartDate)
        courseTableConfigDao.insertOrUpdate(updatedConfig)
    }

    /**
     * 辅助函数：根据目标周数反推开学日期。
     */
    private fun calculateSemesterStartDate(week: Int, firstDayOfWeekInt: Int): String {
        val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        val firstDayOfWeek = DayOfWeek(firstDayOfWeekInt)
        val startOfThisWeek = getPreviousOrSameDayOfWeek(today, firstDayOfWeek)
        val daysToSubtract = (week - 1) * 7
        val semesterStartDate = LocalDate.fromEpochDays(startOfThisWeek.toEpochDays() - daysToSubtract)
        return semesterStartDate.format(DATE_FORMATTER)
    }

    /**
     * 对齐日期到指定每周首日的指定星期几。
     */
    private fun getPreviousOrSameDayOfWeek(date: LocalDate, targetDayOfWeek: DayOfWeek): LocalDate {
        val currentDay = date.dayOfWeek.isoDayNumber
        val targetDay = targetDayOfWeek.isoDayNumber
        val daysToSubtract = if (currentDay >= targetDay) {
            currentDay - targetDay
        } else {
            7 - (targetDay - currentDay)
        }
        return LocalDate.fromEpochDays(date.toEpochDays() - daysToSubtract)
    }
}
