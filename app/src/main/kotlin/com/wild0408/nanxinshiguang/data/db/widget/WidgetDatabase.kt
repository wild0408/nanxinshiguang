package com.wild0408.nanxinshiguang.data.db.widget

import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.wild0408.nanxinshiguang.data.di.AppStorage

@Database(
    entities = [WidgetCourse::class, WidgetAppSettings::class],
    version = 3,
    exportSchema = false
)
abstract class WidgetDatabase : RoomDatabase() {

    abstract fun widgetCourseDao(): WidgetCourseDao
    abstract fun widgetAppSettingsDao(): WidgetAppSettingsDao

    companion object {
        fun getDatabase(appStorage: AppStorage): WidgetDatabase {
            return createWidgetDatabase(appStorage)
        }
    }
}
