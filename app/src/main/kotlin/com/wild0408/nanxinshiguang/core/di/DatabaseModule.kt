package com.wild0408.nanxinshiguang.core.di

import android.content.Context
import com.wild0408.nanxinshiguang.core.storage.db.main.*
import com.wild0408.nanxinshiguang.core.storage.db.widget.*
import org.koin.core.annotation.Factory
import org.koin.core.annotation.Module
import org.koin.core.annotation.Single

@Module
@Suppress("unused")
class DatabaseModule {

    @Single
    fun provideMainDatabase(context: Context, appStorage: AppStorage): MainAppDatabase {
        return MainAppDatabase.getDatabase(context, appStorage)
    }

    @Single
    fun provideWidgetDatabase(context: Context, appStorage: AppStorage): WidgetDatabase {
        return WidgetDatabase.getDatabase(context, appStorage)
    }

    @Factory
    fun provideCourseTableConfigDao(db: MainAppDatabase): CourseTableConfigDao = db.courseTableConfigDao()

    @Factory
    fun provideTimeSlotDao(db: MainAppDatabase): TimeSlotDao = db.timeSlotDao()

    @Factory
    fun provideCourseDao(db: MainAppDatabase): CourseDao = db.courseDao()

    @Factory
    fun provideCourseTableDao(db: MainAppDatabase): CourseTableDao = db.courseTableDao()

    @Factory
    fun provideCourseWeekDao(db: MainAppDatabase): CourseWeekDao = db.courseWeekDao()

    @Factory
    fun provideTimeTableDao(db: MainAppDatabase): TimeTableDao = db.timeTableDao()

    @Factory
    fun provideCourseTimeBindingDao(db: MainAppDatabase): CourseTimeBindingDao = db.courseTimeBindingDao()

    @Factory
    fun provideTimeTableComboDao(db: MainAppDatabase): TimeTableComboDao = db.timeTableComboDao()

    @Factory
    fun provideGradeDao(db: MainAppDatabase): GradeDao = db.gradeDao()

    @Factory
    fun provideElectricityHistoryDao(db: MainAppDatabase): ElectricityHistoryDao = db.electricityHistoryDao()

    @Factory
    fun provideCampusCardCacheDao(db: MainAppDatabase): CampusCardCacheDao = db.campusCardCacheDao()

    // Widget 数据库 DAO
    @Factory
    fun provideWidgetCourseDao(db: WidgetDatabase): WidgetCourseDao = db.widgetCourseDao()

    @Factory
    fun provideWidgetAppSettingsDao(db: WidgetDatabase): WidgetAppSettingsDao = db.widgetAppSettingsDao()
}
