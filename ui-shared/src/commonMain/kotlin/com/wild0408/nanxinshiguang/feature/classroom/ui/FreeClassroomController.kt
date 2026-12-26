package com.wild0408.nanxinshiguang.feature.classroom.ui

import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.classroom.data.FreeClassroomDayData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

sealed interface FreeClassroomLoadOutcome<out T> {
    data class Success<T>(val data: T) : FreeClassroomLoadOutcome<T>
    data class NotLoggedIn(val message: String? = null) : FreeClassroomLoadOutcome<Nothing>
    data class NetworkError(val message: String) : FreeClassroomLoadOutcome<Nothing>
    data class Error(val message: String) : FreeClassroomLoadOutcome<Nothing>
}

interface FreeClassroomDataSource {
    suspend fun isLoggedIn(): Boolean
    suspend fun fetchBuildings(): FreeClassroomLoadOutcome<List<CampusBuilding>>
    suspend fun fetchClassrooms(
        dateKey: String,
        building: CampusBuilding,
    ): FreeClassroomLoadOutcome<FreeClassroomDayData>
}

class FreeClassroomController(
    private val scope: CoroutineScope,
    private val dataSource: FreeClassroomDataSource,
    initialNotLoggedIn: Boolean = false,
) {
    private val _uiState = MutableStateFlow(FreeClassroomUiState(notLoggedIn = initialNotLoggedIn))
    val uiState: StateFlow<FreeClassroomUiState> = _uiState.asStateFlow()

    private var buildingsJob: Job? = null
    private var queryJob: Job? = null

    fun loadBuildings() {
        buildingsJob?.cancel()
        buildingsJob = scope.launch {
            if (!dataSource.isLoggedIn()) {
                _uiState.update { it.copy(notLoggedIn = true, loadingBuildings = false, error = null) }
                return@launch
            }
            _uiState.update { it.copy(loadingBuildings = true, notLoggedIn = false, error = null) }
            when (val res = dataSource.fetchBuildings()) {
                is FreeClassroomLoadOutcome.Success -> {
                    val chosen = _uiState.value.selectedBuilding
                        ?.takeIf { cur -> res.data.any { it.code == cur.code } }
                        ?: res.data.firstOrNull()
                    _uiState.update {
                        it.copy(
                            buildings = res.data,
                            selectedBuilding = chosen,
                            loadingBuildings = false,
                        )
                    }
                    if (chosen != null) queryClassrooms()
                }
                is FreeClassroomLoadOutcome.NotLoggedIn -> {
                    _uiState.update {
                        it.copy(
                            loadingBuildings = false,
                            notLoggedIn = true,
                            error = res.message,
                        )
                    }
                }
                is FreeClassroomLoadOutcome.NetworkError -> {
                    _uiState.update { it.copy(loadingBuildings = false, error = res.message) }
                }
                is FreeClassroomLoadOutcome.Error -> {
                    _uiState.update { it.copy(loadingBuildings = false, error = res.message) }
                }
            }
        }
    }

    fun selectDate(date: LocalDate) {
        if (_uiState.value.date == date) return
        _uiState.update { it.copy(date = date, selectedFloor = null) }
        queryClassrooms()
    }

    fun selectBuilding(building: CampusBuilding) {
        if (_uiState.value.selectedBuilding?.code == building.code) return
        _uiState.update { it.copy(selectedBuilding = building, selectedFloor = null) }
        queryClassrooms()
    }

    fun togglePeriodGroup(index: Int) {
        _uiState.update { state ->
            val next = if (index in state.selectedPeriodGroupIndices) {
                state.selectedPeriodGroupIndices - index
            } else {
                state.selectedPeriodGroupIndices + index
            }
            state.copy(selectedPeriodGroupIndices = next)
        }
    }

    fun selectFloor(floor: Int?) {
        _uiState.update { it.copy(selectedFloor = floor) }
    }

    fun refresh() {
        if (_uiState.value.buildings.isEmpty()) {
            loadBuildings()
        } else {
            queryClassrooms()
        }
    }

    private fun queryClassrooms() {
        val building = _uiState.value.selectedBuilding ?: return
        val date = _uiState.value.date
        val dateKey =
            "${date.year}-${date.month.number.toString().padStart(2, '0')}-${date.day.toString().padStart(2, '0')}"

        queryJob?.cancel()
        queryJob = scope.launch {
            _uiState.update { it.copy(loadingRooms = true, error = null) }
            when (val res = dataSource.fetchClassrooms(dateKey, building)) {
                is FreeClassroomLoadOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            periodGroups = res.data.periodGroups,
                            classrooms = res.data.classrooms,
                            week = res.data.week,
                            loadingRooms = false,
                            error = null,
                        )
                    }
                }
                is FreeClassroomLoadOutcome.NotLoggedIn -> {
                    _uiState.update { it.copy(loadingRooms = false, notLoggedIn = true, error = res.message) }
                }
                is FreeClassroomLoadOutcome.NetworkError -> {
                    _uiState.update { it.copy(loadingRooms = false, error = res.message) }
                }
                is FreeClassroomLoadOutcome.Error -> {
                    _uiState.update {
                        it.copy(
                            loadingRooms = false,
                            classrooms = emptyList(),
                            error = res.message,
                        )
                    }
                }
            }
        }
    }
}
