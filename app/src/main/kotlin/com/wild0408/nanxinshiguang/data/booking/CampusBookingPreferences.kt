package com.wild0408.nanxinshiguang.data.booking

import android.content.Context
import org.koin.core.annotation.Single

private const val PREFS_NAME = "campus_booking_prefs"
private const val KEY_VIEW_MODE = "preferred_view_mode"

/**
 * 场馆预约轻量本地偏好（记录「按时段/按场地」视图偏好）。
 */
@Single
class CampusBookingPreferences(
    context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadPreferredViewMode(): VenueViewMode {
        val name = prefs.getString(KEY_VIEW_MODE, VenueViewMode.BY_TIME.name)
        return VenueViewMode.entries.firstOrNull { it.name == name } ?: VenueViewMode.BY_TIME
    }

    fun savePreferredViewMode(mode: VenueViewMode) {
        prefs.edit().putString(KEY_VIEW_MODE, mode.name).apply()
    }
}
