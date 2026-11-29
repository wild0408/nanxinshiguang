package com.wild0408.nanxinshiguang.data.db.main

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.wild0408.nanxinshiguang.data.di.AppStorage
import org.koin.mp.KoinPlatform

fun createMainDatabase(appStorage: AppStorage): MainAppDatabase {
    val context = KoinPlatform.getKoin().get<Context>()
    val dbPath = appStorage.getDatabasePath("main_app_database")
    return Room.databaseBuilder<MainAppDatabase>(
        context = context,
        name = dbPath,
    )
        .addMigrations(*ALL_MIGRATIONS)
        .setDriver(AndroidSQLiteDriver())
        .build()
}
