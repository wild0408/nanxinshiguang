package com.wild0408.nanxinshiguang.feature.settings.data

import androidx.annotation.StringRes
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.haooz.nexioui.material.NexioMaterialLevel
import com.wild0408.nanxinshiguang.R

/** 默认主题色 ARGB（0xFF73CAF8） */
const val DEFAULT_THEME_COLOR_ARGB: Int = 0xFF73CAF8.toInt()

/**
 * 上课时的自动化控制模式枚举
 */
enum class AutoControlMode(val value: String) {
    /** 请勿打扰模式 */
    DND("DND"),

    /** 静音模式 */
    SILENT("SILENT");

    companion object {
        fun fromString(value: String?): AutoControlMode {
            return entries.find { it.value == value } ?: DND
        }
    }
}

/**
 * 可选的启动页面枚举
 */
enum class StartScreen(val value: String, @StringRes val labelRes: Int) {
    /** 周课表 */
    COURSE_SCHEDULE("COURSE_SCHEDULE", R.string.nav_course_schedule),

    /** 今日课表 */
    TODAY_SCHEDULE("TODAY_SCHEDULE", R.string.nav_today_schedule);

    companion object {
        fun fromString(value: String?): StartScreen {
            return entries.find { it.value == value } ?: COURSE_SCHEDULE
        }
    }
}

/**
 * 应用主题模式枚举
 */
enum class AppThemeMode(val value: String, @StringRes val labelRes: Int) {
    /** 跟随系统 */
    FOLLOW_SYSTEM("FOLLOW_SYSTEM", R.string.theme_follow_system),

    /** 浅色模式 */
    LIGHT("LIGHT", R.string.theme_light),

    /** 深色模式 */
    DARK("DARK", R.string.theme_dark);

    companion object {
        fun fromString(value: String?): AppThemeMode? {
            return entries.find { it.value == value }
        }
    }
}

/**
 * 软件更新检查渠道枚举
 */
enum class UpdateSource(val value: String, @StringRes val labelRes: Int) {
    /** Gitee 渠道（国内直连稳定） */
    GITEE("GITEE", R.string.update_source_gitee),

    /** GitHub 渠道 */
    GITHUB("GITHUB", R.string.update_source_github);

    companion object {
        fun fromString(value: String?): UpdateSource {
            return entries.find { it.value == value } ?: GITEE
        }
    }
}

/**
 * 应用全局设置业务模型（DataStore 专用）
 */
data class AppSettingsModel(
    val currentCourseTableId: String = "",
    val reminderEnabled: Boolean = false,
    val remindBeforeMinutes: Int = 15,
    val skippedDates: Set<String> = emptySet(),
    val autoModeEnabled: Boolean = false,
    val autoControlMode: AutoControlMode = AutoControlMode.DND,
    val compatWearableSync: Boolean = false,
    /** 高优先级准时提醒（使用 AlarmClock 调度，突破国产 ROM 深度休眠对齐延迟） */
    val highPriorityAlarmEnabled: Boolean = false,
    val showNonCurrentWeekCourses: Boolean = false,
    /** 是否在周课表、今日课表、桌面小组件及提醒中显示已同步的考试安排 */
    val showExamsInSchedule: Boolean = true,
    val startScreen: StartScreen = StartScreen.COURSE_SCHEDULE,
    val themeMode: AppThemeMode = AppThemeMode.FOLLOW_SYSTEM,
    val useDynamicColor: Boolean = false,
    val customLightPrimary: Long = DEFAULT_THEME_COLOR_ARGB.toLong(),
    val customDarkPrimary: Long = DEFAULT_THEME_COLOR_ARGB.toLong(),
    val developerModeEnabled: Boolean = false,
    /** NexioUI 玻璃材质档位（默认液态玻璃） */
    val materialLevel: NexioMaterialLevel = NexioMaterialLevel.Liquid,
    /** 是否启用真渐进模糊（关闭则降级为假渐进） */
    val trueProgressiveBlur: Boolean = true,
    /** 是否启用预测性返回手势 */
    val predictiveBackEnabled: Boolean = true,
    /** 是否启用交互触感反馈 */
    val hapticFeedbackEnabled: Boolean = true,
    /** 是否开启每日打开应用时后台静默更新课表、考试与成绩并推送变动提醒 */
    val dailyAutoSyncSchedule: Boolean = true,
    /** 上次自动同步课表成功的日期（YYYY-MM-DD） */
    val lastScheduleAutoSyncDate: String = "",
    /** 课表壁纸压暗遮罩不透明度（0f..0.75f） */
    val wallpaperDimAlpha: Float = 0.22f,
    /** 课表壁纸高斯模糊半径（0f..24f dp） */
    val wallpaperBlurDp: Float = 0f,
    /** 软件检查更新渠道（Gitee / GitHub） */
    val updateSource: UpdateSource = UpdateSource.GITEE,
    /** 是否在启动应用时低频自动检查更新 */
    val autoCheckUpdateEnabled: Boolean = true,
    /** 上次自动检查更新成功的时间戳（毫秒） */
    val lastAutoUpdateCheckAtMs: Long = 0L,
    /** 用户选择忽略的远端版本号（不弹窗且不显示红点） */
    val ignoredUpdateVersion: String = "",
    /** 已自动弹出过更新面板的远端版本号（避免同版本重复打断，但保留红点） */
    val lastPromptedUpdateVersion: String = "",
    /** 持久化缓存的已发现新版本 JSON（用于冷重启后立即恢复红点与更新详情） */
    val cachedFoundUpdateJson: String = "",
    /** 是否已完成初次启动引导流 */
    val hasCompletedOnboarding: Boolean = false,
    /** 已完成或已阅览的最高引导版本号（与 OnboardingReleaseConfig.CURRENT_ONBOARDING_VERSION 对比） */
    val completedOnboardingVersion: Int = 0,
    /** 宿舍电费低电量预警阈值（度，<= 0 表示关闭） */
    val electricityLowThresholdKwh: Float = 15f,
    /** 一卡通低余额预警阈值（元，<= 0 表示关闭） */
    val campusCardLowThresholdYuan: Float = 20f,
    /** 上次触发低电费本地通知的时间戳（毫秒） */
    val lastElectricityAlertAtMs: Long = 0L,
    /** 上次触发一卡通低余额本地通知的时间戳（毫秒） */
    val lastCampusCardAlertAtMs: Long = 0L,
) {
    companion object {
        val KEY_CURRENT_COURSE_TABLE_ID = stringPreferencesKey("current_course_table_id")
        val KEY_REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val KEY_REMIND_BEFORE_MINUTES = intPreferencesKey("remind_before_minutes")
        val KEY_SKIPPED_DATES = stringSetPreferencesKey("skipped_dates")
        val KEY_AUTO_MODE_ENABLED = booleanPreferencesKey("auto_mode_enabled")
        val KEY_AUTO_CONTROL_MODE = stringPreferencesKey("auto_control_mode")
        val KEY_COMPAT_WEARABLE_SYNC = booleanPreferencesKey("compat_wearable_sync")
        val KEY_HIGH_PRIORITY_ALARM_ENABLED = booleanPreferencesKey("high_priority_alarm_enabled")
        val KEY_SHOW_NON_CURRENT_WEEK_COURSES = booleanPreferencesKey("show_non_current_week_courses")
        val KEY_SHOW_EXAMS_IN_SCHEDULE = booleanPreferencesKey("show_exams_in_schedule")
        val KEY_START_SCREEN = stringPreferencesKey("start_screen")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val KEY_CUSTOM_LIGHT_PRIMARY = longPreferencesKey("custom_light_primary")
        val KEY_CUSTOM_DARK_PRIMARY = longPreferencesKey("custom_dark_primary")
        val KEY_DEVELOPER_MODE_ENABLED = booleanPreferencesKey("developer_mode_enabled")
        val KEY_MATERIAL_LEVEL = stringPreferencesKey("nexio_material_level")
        val KEY_TRUE_PROGRESSIVE_BLUR = booleanPreferencesKey("nexio_true_progressive_blur")
        val KEY_PREDICTIVE_BACK_ENABLED = booleanPreferencesKey("nexio_predictive_back_enabled")
        val KEY_HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("nexio_haptic_feedback_enabled")
        val KEY_DAILY_AUTO_SYNC_SCHEDULE = booleanPreferencesKey("daily_auto_sync_schedule")
        val KEY_LAST_SCHEDULE_AUTO_SYNC_DATE = stringPreferencesKey("last_schedule_auto_sync_date")
        val KEY_WALLPAPER_DIM_ALPHA = floatPreferencesKey("wallpaper_dim_alpha")
        val KEY_WALLPAPER_BLUR_DP = floatPreferencesKey("wallpaper_blur_dp")
        val KEY_UPDATE_SOURCE = stringPreferencesKey("update_source")
        val KEY_AUTO_CHECK_UPDATE_ENABLED = booleanPreferencesKey("auto_check_update_enabled")
        val KEY_LAST_AUTO_UPDATE_CHECK_AT_MS = longPreferencesKey("last_auto_update_check_at_ms")
        val KEY_IGNORED_UPDATE_VERSION = stringPreferencesKey("ignored_update_version")
        val KEY_LAST_PROMPTED_UPDATE_VERSION = stringPreferencesKey("last_prompted_update_version")
        val KEY_CACHED_FOUND_UPDATE_JSON = stringPreferencesKey("cached_found_update_json")
        val KEY_HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val KEY_COMPLETED_ONBOARDING_VERSION = intPreferencesKey("completed_onboarding_version")
        val KEY_ELECTRICITY_LOW_THRESHOLD_KWH = floatPreferencesKey("electricity_low_threshold_kwh")
        val KEY_CAMPUS_CARD_LOW_THRESHOLD_YUAN = floatPreferencesKey("campus_card_low_threshold_yuan")
        val KEY_LAST_ELECTRICITY_ALERT_AT_MS = longPreferencesKey("last_electricity_alert_at_ms")
        val KEY_LAST_CAMPUS_CARD_ALERT_AT_MS = longPreferencesKey("last_campus_card_alert_at_ms")

        fun fromPreferences(prefs: Preferences, fallbackTableId: String): AppSettingsModel {
            val d = AppSettingsModel()
            return AppSettingsModel(
                currentCourseTableId = prefs[KEY_CURRENT_COURSE_TABLE_ID] ?: fallbackTableId.ifEmpty { d.currentCourseTableId },
                reminderEnabled = prefs[KEY_REMINDER_ENABLED] ?: d.reminderEnabled,
                remindBeforeMinutes = prefs[KEY_REMIND_BEFORE_MINUTES] ?: d.remindBeforeMinutes,
                skippedDates = prefs[KEY_SKIPPED_DATES] ?: d.skippedDates,
                autoModeEnabled = prefs[KEY_AUTO_MODE_ENABLED] ?: d.autoModeEnabled,
                autoControlMode = AutoControlMode.fromString(prefs[KEY_AUTO_CONTROL_MODE]),
                compatWearableSync = prefs[KEY_COMPAT_WEARABLE_SYNC] ?: d.compatWearableSync,
                highPriorityAlarmEnabled = prefs[KEY_HIGH_PRIORITY_ALARM_ENABLED] ?: d.highPriorityAlarmEnabled,
                showNonCurrentWeekCourses = prefs[KEY_SHOW_NON_CURRENT_WEEK_COURSES] ?: d.showNonCurrentWeekCourses,
                showExamsInSchedule = prefs[KEY_SHOW_EXAMS_IN_SCHEDULE] ?: d.showExamsInSchedule,
                startScreen = prefs[KEY_START_SCREEN]?.let { StartScreen.fromString(it) } ?: d.startScreen,
                themeMode = prefs[KEY_THEME_MODE]?.let { AppThemeMode.fromString(it) } ?: d.themeMode,
                useDynamicColor = prefs[KEY_USE_DYNAMIC_COLOR] ?: d.useDynamicColor,
                customLightPrimary = prefs[KEY_CUSTOM_LIGHT_PRIMARY] ?: d.customLightPrimary,
                customDarkPrimary = prefs[KEY_CUSTOM_DARK_PRIMARY] ?: d.customDarkPrimary,
                developerModeEnabled = prefs[KEY_DEVELOPER_MODE_ENABLED] ?: d.developerModeEnabled,
                materialLevel = prefs[KEY_MATERIAL_LEVEL]?.let { raw ->
                    NexioMaterialLevel.entries.find { it.name == raw }
                } ?: d.materialLevel,
                trueProgressiveBlur = prefs[KEY_TRUE_PROGRESSIVE_BLUR] ?: d.trueProgressiveBlur,
                predictiveBackEnabled = prefs[KEY_PREDICTIVE_BACK_ENABLED] ?: d.predictiveBackEnabled,
                hapticFeedbackEnabled = prefs[KEY_HAPTIC_FEEDBACK_ENABLED] ?: d.hapticFeedbackEnabled,
                dailyAutoSyncSchedule = prefs[KEY_DAILY_AUTO_SYNC_SCHEDULE] ?: d.dailyAutoSyncSchedule,
                lastScheduleAutoSyncDate = prefs[KEY_LAST_SCHEDULE_AUTO_SYNC_DATE] ?: d.lastScheduleAutoSyncDate,
                wallpaperDimAlpha = (prefs[KEY_WALLPAPER_DIM_ALPHA] ?: d.wallpaperDimAlpha).coerceIn(0f, 0.75f),
                wallpaperBlurDp = (prefs[KEY_WALLPAPER_BLUR_DP] ?: d.wallpaperBlurDp).coerceIn(0f, 24f),
                updateSource = prefs[KEY_UPDATE_SOURCE]?.let { UpdateSource.fromString(it) } ?: d.updateSource,
                autoCheckUpdateEnabled = prefs[KEY_AUTO_CHECK_UPDATE_ENABLED] ?: d.autoCheckUpdateEnabled,
                lastAutoUpdateCheckAtMs = prefs[KEY_LAST_AUTO_UPDATE_CHECK_AT_MS] ?: d.lastAutoUpdateCheckAtMs,
                ignoredUpdateVersion = prefs[KEY_IGNORED_UPDATE_VERSION] ?: d.ignoredUpdateVersion,
                lastPromptedUpdateVersion = prefs[KEY_LAST_PROMPTED_UPDATE_VERSION] ?: d.lastPromptedUpdateVersion,
                cachedFoundUpdateJson = prefs[KEY_CACHED_FOUND_UPDATE_JSON] ?: d.cachedFoundUpdateJson,
                hasCompletedOnboarding = prefs[KEY_HAS_COMPLETED_ONBOARDING] ?: d.hasCompletedOnboarding,
                completedOnboardingVersion = prefs[KEY_COMPLETED_ONBOARDING_VERSION] ?: d.completedOnboardingVersion,
                electricityLowThresholdKwh = (prefs[KEY_ELECTRICITY_LOW_THRESHOLD_KWH] ?: d.electricityLowThresholdKwh).coerceAtLeast(0f),
                campusCardLowThresholdYuan = (prefs[KEY_CAMPUS_CARD_LOW_THRESHOLD_YUAN] ?: d.campusCardLowThresholdYuan).coerceAtLeast(0f),
                lastElectricityAlertAtMs = prefs[KEY_LAST_ELECTRICITY_ALERT_AT_MS] ?: d.lastElectricityAlertAtMs,
                lastCampusCardAlertAtMs = prefs[KEY_LAST_CAMPUS_CARD_ALERT_AT_MS] ?: d.lastCampusCardAlertAtMs,
            )
        }
    }
}
