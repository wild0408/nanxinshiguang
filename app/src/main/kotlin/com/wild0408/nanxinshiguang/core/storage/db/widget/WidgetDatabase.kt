package com.wild0408.nanxinshiguang.core.storage.db.widget

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.wild0408.nanxinshiguang.core.di.AppStorage

@Database(
    entities = [WidgetCourse::class, WidgetAppSettings::class],
    version = 3,
    exportSchema = false,
)
abstract class WidgetDatabase : RoomDatabase() {

    abstract fun widgetCourseDao(): WidgetCourseDao
    abstract fun widgetAppSettingsDao(): WidgetAppSettingsDao

    companion object {
        fun getDatabase(context: Context, appStorage: AppStorage): WidgetDatabase {
            val dbPath = appStorage.getDatabasePath("widget_database")
            return Room.databaseBuilder<WidgetDatabase>(
                context = context,
                name = dbPath,
            )
                .fallbackToDestructiveMigration(true)
                .setDriver(AndroidSQLiteDriver())
                .build()
        }
    }
}
