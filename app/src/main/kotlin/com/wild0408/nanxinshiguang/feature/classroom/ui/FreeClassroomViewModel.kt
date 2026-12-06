package com.wild0408.nanxinshiguang.feature.classroom.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.classroom.data.ClassroomOccupancy
import com.wild0408.nanxinshiguang.feature.classroom.data.ClassroomPeriodGroup
import com.wild0408.nanxinshiguang.feature.portal.data.FreeClassroomBuildingsResult
import com.wild0408.nanxinshiguang.feature.portal.data.FreeClassroomQueryResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.koin.core.annotation.KoinViewModel
import kotlin.time.Clock

@Immutable
data class FreeClassroomUiState(
    val date: LocalDate = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date,
    val buildings: List<CampusBuilding> = emptyList(),
    val selectedBuilding: CampusBuilding? = null,
    val periodGroups: List<ClassroomPeriodGroup> = ClassroomPeriodGroup.Defaults,
    val selectedPeriodGroupIndices: Set<Int> = emptySet(),
    val selectedFloor: Int? = null,
    val classrooms: List<ClassroomOccupancy> = emptyList(),
    val week: Int? = null,
    val loadingBuildings: Boolean = false,
    val loadingRooms: Boolean = false,
    val notLoggedIn: Boolean = false,
    val error: String? = null,
) {
    val availableFloors: List<Int>
        get() = classrooms.map { it.floor }.distinct().sorted()

    val filteredClassrooms: List<ClassroomOccupancy>
        get() {
            val requiredPeriods = selectedPeriodGroupIndices
                .mapNotNull { periodGroups.getOrNull(it) }
                .flatMap { it.periods }
            return classrooms.filter { room ->
                val floorOk = selectedFloor == null || room.floor == selectedFloor
                val periodOk = requiredPeriods.isEmpty() || room.isFreeFor(requiredPeriods)
                floorOk && periodOk
            }
        }
}

@KoinViewModel
class FreeClassroomViewModel(
    private val session: PortalSession,
    private val credentials: PortalCredentialRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FreeClassroomUiState())
    val uiState: StateFlow<FreeClassroomUiState> = _uiState.asStateFlow()
    private var queryJob: Job? = null

    init {
        loadBuildings()
    }

    fun loadBuildings() {
        viewModelScope.launch {
            credentials.load()
            if (credentials.state.value !is PortalBindingState.Bound) {
                _uiState.update { it.copy(notLoggedIn = true, loadingBuildings = false, error = null) }
                return@launch
            }
            _uiState.update { it.copy(loadingBuildings = true, notLoggedIn = false, error = null) }
            when (val res = session.fetchFreeClassroomBuildings()) {
                is FreeClassroomBuildingsResult.Success -> {
                    val chosen = _uiState.value.selectedBuilding
                        ?.takeIf { cur -> res.buildings.any { it.code == cur.code } }
                        ?: res.buildings.firstOrNull()
                    _uiState.update {
                        it.copy(
                            buildings = res.buildings,
                            selectedBuilding = chosen,
                            loadingBuildings = false,
                        )
                    }
                    if (chosen != null) queryClassrooms()
                }
                is FreeClassroomBuildingsResult.NotLoggedIn -> {
                    _uiState.update { it.copy(loadingBuildings = false, notLoggedIn = true, error = res.message) }
                }
                is FreeClassroomBuildingsResult.NetworkError -> {
                    _uiState.update { it.copy(loadingBuildings = false, error = res.message) }
                }
                is FreeClassroomBuildingsResult.Error -> {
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
        val dateKey = "${date.year}-${date.month.number.toString().padStart(2, '0')}-${date.day.toString().padStart(2, '0')}"

        queryJob?.cancel()
        queryJob = viewModelScope.launch {
            _uiState.update { it.copy(loadingRooms = true, error = null) }
            when (val res = session.fetchFreeClassrooms(dateKey, building)) {
                is FreeClassroomQueryResult.Success -> {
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
                is FreeClassroomQueryResult.NotLoggedIn -> {
                    _uiState.update { it.copy(loadingRooms = false, notLoggedIn = true, error = res.message) }
                }
                is FreeClassroomQueryResult.NetworkError -> {
                    _uiState.update { it.copy(loadingRooms = false, error = res.message) }
                }
                is FreeClassroomQueryResult.Error -> {
                    _uiState.update { it.copy(loadingRooms = false, classrooms = emptyList(), error = res.message) }
                }
            }
        }
    }
}
