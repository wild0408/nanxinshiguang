package com.wild0408.nanxinshiguang.core.di

import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.wild0408.nanxinshiguang.data.model.schedule_style.ScheduleGridStyleProto
import com.wild0408.nanxinshiguang.feature.settings.data.SCHEDULE_STYLE_DATASTORE_FILE_NAME
import com.wild0408.nanxinshiguang.feature.settings.data.ScheduleStyleSerializer
import okio.FileSystem
import okio.Path
import org.koin.core.annotation.Module
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single

@Module
@Suppress("unused")
class DataStoreModule {

    @Single
    fun provideScheduleStyleDataStore(
        fileSystem: FileSystem,
        @Named("FilesDir") filesDir: Path
    ): DataStore<ScheduleGridStyleProto> {
        return DataStoreFactory.create(
            storage = OkioStorage(
                fileSystem = fileSystem,
                serializer = ScheduleStyleSerializer,
                producePath = { filesDir / SCHEDULE_STYLE_DATASTORE_FILE_NAME }
            )
        )
    }



    @Single
    @Named("AppSettings")
    fun provideAppSettingsDataStore(
        @Named("FilesDir") filesDir: Path
    ): DataStore<Preferences> {
        return PreferenceDataStoreFactory.createWithPath(
            produceFile = { filesDir / "datastore" / "app_settings.preferences_pb" }
        )
    }

    /** 每日一言缓存（非敏感内容，明文存储即可） */
    @Single
    @Named("DailyQuote")
    fun provideDailyQuoteDataStore(
        @Named("FilesDir") filesDir: Path
    ): DataStore<Preferences> {
        return PreferenceDataStoreFactory.createWithPath(
            produceFile = { filesDir / "datastore" / "daily_quote.preferences_pb" }
        )
    }

    @Single
    @Named("ApiConfig")
    fun provideApiConfigDataStore(
        @Named("FilesDir") filesDir: Path
    ): DataStore<Preferences> {
        return PreferenceDataStoreFactory.createWithPath(
            produceFile = { filesDir / "datastore" / "api_config.preferences_pb" }
        )
    }

    @Single
    @Named("PortalAuth")
    fun providePortalAuthDataStore(
        @Named("FilesDir") filesDir: Path
    ): DataStore<Preferences> {
        return PreferenceDataStoreFactory.createWithPath(
            produceFile = { filesDir / "datastore" / "portal_auth.preferences_pb" }
        )
    }

    @Single
    @Named("LaborScore")
    fun provideLaborScoreDataStore(
        @Named("FilesDir") filesDir: Path
    ): DataStore<Preferences> {
        return PreferenceDataStoreFactory.createWithPath(
            produceFile = { filesDir / "datastore" / "labor_score.preferences_pb" }
        )
    }

    @Single
    @Named("AcademicSummary")
    fun provideAcademicSummaryDataStore(
        @Named("FilesDir") filesDir: Path
    ): DataStore<Preferences> {
        return PreferenceDataStoreFactory.createWithPath(
            produceFile = { filesDir / "datastore" / "academic_summary.preferences_pb" }
        )
    }

    @Single
    @Named("PocketUniAuth")
    fun providePocketUniAuthDataStore(
        @Named("FilesDir") filesDir: Path
    ): DataStore<Preferences> {
        return PreferenceDataStoreFactory.createWithPath(
            produceFile = { filesDir / "datastore" / "pocketuni_auth.preferences_pb" }
        )
    }

    @Single
    @Named("CampusBooking")
    fun provideCampusBookingDataStore(
        @Named("FilesDir") filesDir: Path
    ): DataStore<Preferences> {
        return PreferenceDataStoreFactory.createWithPath(
            produceFile = { filesDir / "datastore" / "campus_booking.preferences_pb" }
        )
    }
}
