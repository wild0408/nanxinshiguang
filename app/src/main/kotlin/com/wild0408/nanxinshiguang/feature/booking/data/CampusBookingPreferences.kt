package com.wild0408.nanxinshiguang.feature.booking.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single
import java.io.IOException

/**
 * 场馆预约轻量本地偏好（记录「按时段/按场地」视图偏好）。
 */
@Single
class CampusBookingPreferences(
    @Named("CampusBooking") private val dataStore: DataStore<Preferences>,
) : BookingViewPreferences {
    private companion object {
        const val TAG = "CampusBookingPrefs"
        val KEY_VIEW_MODE = stringPreferencesKey("preferred_view_mode")
    }

    override fun observePreferredViewMode(): Flow<VenueViewMode> = dataStore.data
        .catch { err ->
            if (err is IOException) {
                AppLog.w(TAG, "读取场馆视图偏好失败: ${err.message}", err)
                emit(emptyPreferences())
            } else {
                throw err
            }
        }
        .map { prefs ->
            val name = prefs[KEY_VIEW_MODE]
            VenueViewMode.entries.firstOrNull { it.name == name } ?: VenueViewMode.BY_TIME
        }

    suspend fun loadPreferredViewMode(): VenueViewMode = observePreferredViewMode().first()

    override suspend fun savePreferredViewMode(mode: VenueViewMode) {
        dataStore.edit { prefs ->
            prefs[KEY_VIEW_MODE] = mode.name
        }
    }
}
