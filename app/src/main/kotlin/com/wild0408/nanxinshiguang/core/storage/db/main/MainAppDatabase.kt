package com.wild0408.nanxinshiguang.core.storage.db.main

import android.content.Context
import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.DeleteTable
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.AutoMigrationSpec
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.wild0408.nanxinshiguang.core.di.AppStorage

@Database(
    entities = [
        CourseTable::class,
        Course::class,
        CourseWeek::class,
        TimeSlot::class,
        CourseTableConfig::class,
        TimeTable::class,
        CourseTimeBinding::class,
        TimeTableCombo::class,
        TimeTableComboRule::class,
        GradeEntity::class,
        ElectricityHistory::class,
        CampusCardBillEntity::class,
        CampusCardSyncStateEntity::class,
    ],
    version = 8,
    autoMigrations = [
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5, spec = MainAppDatabase.RemoveAppSettingsSpec::class),
        AutoMigration(from = 6, to = 7),
    ],
    exportSchema = true,
)
abstract class MainAppDatabase : RoomDatabase() {

    @DeleteTable(tableName = "app_settings")
    class RemoveAppSettingsSpec : AutoMigrationSpec

    abstract fun courseTableDao(): CourseTableDao
    abstract fun courseDao(): CourseDao
    abstract fun courseWeekDao(): CourseWeekDao
    abstract fun timeSlotDao(): TimeSlotDao
    abstract fun courseTableConfigDao(): CourseTableConfigDao
    abstract fun timeTableDao(): TimeTableDao
    abstract fun courseTimeBindingDao(): CourseTimeBindingDao
    abstract fun timeTableComboDao(): TimeTableComboDao
    abstract fun gradeDao(): GradeDao
    abstract fun campusCardCacheDao(): CampusCardCacheDao
    abstract fun electricityHistoryDao(): ElectricityHistoryDao

    companion object {
        fun getDatabase(context: Context, appStorage: AppStorage): MainAppDatabase {
            val dbPath = appStorage.getDatabasePath("main_app_database")
            return Room.databaseBuilder<MainAppDatabase>(
                context = context,
                name = dbPath,
            )
                .addMigrations(*ALL_MIGRATIONS)
                .setDriver(AndroidSQLiteDriver())
                .build()
        }
    }
}
