package com.wild0408.nanxinshiguang.feature.classroom.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.classroom.data.ClassroomOccupancy
import com.wild0408.nanxinshiguang.feature.classroom.data.ClassroomPeriodGroup
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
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
