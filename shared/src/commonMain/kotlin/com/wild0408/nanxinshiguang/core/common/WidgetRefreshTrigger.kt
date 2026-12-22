package com.wild0408.nanxinshiguang.core.common

/**
 * 课表小组件刷新触发原因（纯业务枚举，供数据层与小组件层解耦通信）。
 */
enum class ScheduleWidgetRefreshReason {
    COURSE_CHANGED,
    DAY_CHANGED,
    TIMEZONE_CHANGED,
    BOOT_COMPLETED,
    MANUAL,
    PERIODIC,
    RESIZE,
}

/**
 * 桌面小组件刷新触发端口：由 `widget` 层提供 Android 实现，供 `data` 层反向依赖注入。
 */
interface WidgetRefreshTrigger {
    suspend fun refreshScheduleWidgets(reason: ScheduleWidgetRefreshReason)
    fun notifyElectricityUpdated()
    fun notifyBulletinUpdated()
    fun recordBulletinLastFetchMs(timestampMs: Long)
}

/**
 * 空实现，便于单元测试或无桌面小组件环境使用。
 */
object NoOpWidgetRefreshTrigger : WidgetRefreshTrigger {
    override suspend fun refreshScheduleWidgets(reason: ScheduleWidgetRefreshReason) = Unit
    override fun notifyElectricityUpdated() = Unit
    override fun notifyBulletinUpdated() = Unit
    override fun recordBulletinLastFetchMs(timestampMs: Long) = Unit
}
