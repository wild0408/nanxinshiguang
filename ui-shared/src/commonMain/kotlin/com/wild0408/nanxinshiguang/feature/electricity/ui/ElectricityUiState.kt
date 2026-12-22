package com.wild0408.nanxinshiguang.feature.electricity.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityLocation

@Immutable
data class ElectricityUiState(
    val isInitializing: Boolean = true,
    val isConfigured: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingLocations: Boolean = false,
    val studentId: String = "",
    val campuses: List<ElectricityLocation> = emptyList(),
    val buildings: List<ElectricityLocation> = emptyList(),
    val rooms: List<ElectricityLocation> = emptyList(),
    val selectedCampus: ElectricityLocation? = null,
    val selectedBuilding: ElectricityLocation? = null,
    val selectedRoom: ElectricityLocation? = null,
    val balance: Double? = null,
    val lastUpdated: Long? = null,
    val history: List<Pair<Long, Double>> = emptyList(),
    val errorMessage: String? = null,
    val editing: Boolean = false,
)
