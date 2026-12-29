package com.wild0408.nanxinshiguang.feature

import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityLocation
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityBalanceSnapshot
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityController
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityControllerDataSource
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricitySavedSelection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ElectricityControllerTest {

    private val campusA = ElectricityLocation("东苑", "1")
    private val buildingA = ElectricityLocation("1栋", "101")
    private val roomA = ElectricityLocation("302", "101302")

    @Test
    fun electricityControllerHydratesSavedConfigCascadesLocationsAndClearsCleanly() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val historyFlow = MutableStateFlow(listOf(1_000L to 42.5))
        var cleared = false

        val controller = ElectricityController(
            scope = scope,
            dataSource = object : ElectricityControllerDataSource {
                override suspend fun currentStudentId(): String = "2023123456"
                override suspend fun loadSavedSelection(): ElectricitySavedSelection = ElectricitySavedSelection(
                    studentId = "2023123456",
                    campus = campusA,
                    building = buildingA,
                    room = roomA,
                    cachedBalance = 42.5,
                    lastUpdated = 1_000L,
                )
                override suspend fun loadCachedCampuses(): List<ElectricityLocation> = listOf(campusA)
                override suspend fun fetchCampuses(): List<ElectricityLocation> = listOf(campusA)
                override suspend fun fetchBuildings(campusValue: String): List<ElectricityLocation> = listOf(buildingA)
                override suspend fun fetchRooms(campusValue: String, buildingValue: String): List<ElectricityLocation> =
                    listOf(roomA)
                override suspend fun queryAndSave(
                    campus: ElectricityLocation,
                    building: ElectricityLocation,
                    room: ElectricityLocation,
                ): ElectricityBalanceSnapshot {
                    historyFlow.value = listOf(1_000L to 42.5, 2_000L to 38.0)
                    return ElectricityBalanceSnapshot("2023123456", 38.0, 2_000L)
                }
                override fun observeHistory(
                    campus: ElectricityLocation,
                    building: ElectricityLocation,
                    room: ElectricityLocation,
                ): Flow<List<Pair<Long, Double>>> = historyFlow
                override suspend fun clearSavedSelection() {
                    cleared = true
                }
            },
        )

        controller.start()
        assertFalse(controller.state.value.isInitializing)
        assertTrue(controller.state.value.isConfigured)
        assertEquals(38.0, controller.state.value.balance)
        assertEquals(2, controller.state.value.history.size)

        // Edit configuration + cascade select campus -> building -> room -> saveAndQuery
        controller.editConfiguration()
        assertTrue(controller.state.value.editing)
        controller.selectCampus(campusA)
        assertEquals(listOf(buildingA), controller.state.value.buildings)
        assertNull(controller.state.value.selectedBuilding)
        controller.selectBuilding(buildingA)
        assertEquals(listOf(roomA), controller.state.value.rooms)
        controller.selectRoom(roomA)
        controller.saveAndQuery()
        assertFalse(controller.state.value.editing)
        assertEquals(38.0, controller.state.value.balance)

        // Clear configuration resets state
        controller.clearConfiguration()
        assertTrue(cleared)
        assertFalse(controller.state.value.isConfigured)
        assertNull(controller.state.value.balance)

        scope.cancel()
    }
}
