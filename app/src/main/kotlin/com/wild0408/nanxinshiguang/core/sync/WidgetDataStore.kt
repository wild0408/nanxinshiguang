package com.wild0408.nanxinshiguang.core.sync

import com.wild0408.nanxinshiguang.core.storage.db.widget.WidgetAppSettings
import com.wild0408.nanxinshiguang.core.storage.db.widget.WidgetCourse

/**
 * Widget 数据写入端口：由 `widget.WidgetRepository` 实现，供 `core.sync.WidgetDataSynchronizer` 反向依赖注入，
 * 避免 `core.sync` 直接依赖 `widget` 包。
 */
interface WidgetDataStore {
    suspend fun insertAll(courses: List<WidgetCourse>)
    suspend fun deleteAll()
    suspend fun insertOrUpdateAppSettings(settings: WidgetAppSettings)
}
