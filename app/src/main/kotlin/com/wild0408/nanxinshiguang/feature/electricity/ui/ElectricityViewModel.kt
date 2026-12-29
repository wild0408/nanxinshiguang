package com.wild0408.nanxinshiguang.feature.electricity.ui

import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.core.ui.viewmodel.SharedElectricityViewModel
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityConfig
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityLocation
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityPortalAuth
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityRepository
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

private class AndroidElectricityDataSource(
    private val repository: ElectricityRepository,
) : ElectricityControllerDataSource {
    private var activeConfig: ElectricityConfig? = null
    private var sessionToken: String = ""

    private suspend fun authenticate(
        force: Boolean = false,
        failedToken: String? = null,
    ): ElectricityPortalAuth =
        repository.authenticateWithPortal(force = force, failedToken = failedToken).also { auth ->
            sessionToken = auth.token
        }

    private suspend fun <T> withTokenRetry(block: suspend (ElectricityPortalAuth) -> T): T {
        val firstAuth = authenticate(force = false)
        return runCatching { block(firstAuth) }.getOrElse {
            val refreshed = authenticate(force = true, failedToken = firstAuth.token)
            block(refreshed)
        }
    }

    override suspend fun currentStudentId(): String =
        repository.currentPortalStudentId().orEmpty()

    override suspend fun loadSavedSelection(): ElectricitySavedSelection? {
        val portalStudentId = repository.currentPortalStudentId() ?: return null
        val stored = repository.configFlow.first()
            ?.takeIf { it.studentId == portalStudentId }
            ?: return null
        activeConfig = stored
        sessionToken = stored.token
        return ElectricitySavedSelection(
            studentId = stored.studentId,
            campus = stored.campus,
            building = stored.building,
            room = stored.room,
            cachedBalance = stored.cachedBalance,
            lastUpdated = stored.lastUpdated,
        )
    }

    override suspend fun loadCachedCampuses(): List<ElectricityLocation> =
        repository.storedCampuses()

    override suspend fun loadCachedBuildings(campusValue: String): List<ElectricityLocation> =
        repository.storedBuildings(campusValue)

    override suspend fun loadCachedRooms(campusValue: String, buildingValue: String): List<ElectricityLocation> =
        repository.storedRooms("$campusValue|$buildingValue")

    override suspend fun fetchCampuses(): List<ElectricityLocation> =
        withTokenRetry { auth -> repository.campuses(auth.token) }.also { campuses ->
            if (campuses.isNotEmpty()) repository.saveLocations(0, campuses)
        }

    override suspend fun fetchBuildings(campusValue: String): List<ElectricityLocation> =
        withTokenRetry { auth -> repository.buildings(auth.token, campusValue) }.also { buildings ->
            if (buildings.isNotEmpty()) repository.saveLocations(1, buildings, campusValue)
        }

    override suspend fun fetchRooms(campusValue: String, buildingValue: String): List<ElectricityLocation> =
        withTokenRetry { auth -> repository.rooms(auth.token, campusValue, buildingValue) }.also { rooms ->
            if (rooms.isNotEmpty()) repository.saveLocations(2, rooms, "$campusValue|$buildingValue")
        }

    override suspend fun queryAndSave(
        campus: ElectricityLocation,
        building: ElectricityLocation,
        room: ElectricityLocation,
    ): ElectricityBalanceSnapshot {
        val (savedConfig, result) = withTokenRetry { auth ->
            val candidate = ElectricityConfig(auth.studentId, campus, building, room, auth.token)
            val queryResult = repository.query(candidate, auth.token)
            candidate.copy(
                cachedBalance = queryResult.balance,
                lastUpdated = queryResult.queriedAt,
            ) to queryResult
        }
        repository.save(savedConfig)
        activeConfig = savedConfig
        return ElectricityBalanceSnapshot(
            studentId = savedConfig.studentId,
            balance = result.balance,
            queriedAt = result.queriedAt,
        )
    }

    override fun observeHistory(
        campus: ElectricityLocation,
        building: ElectricityLocation,
        room: ElectricityLocation,
    ): Flow<List<Pair<Long, Double>>> {
        val config = activeConfig ?: ElectricityConfig(
            studentId = "",
            campus = campus,
            building = building,
            room = room,
            token = sessionToken,
        )
        return repository.history(config).map { items ->
            items.map { it.recordedAt to it.balance }
        }
    }

    override suspend fun clearSavedSelection() {
        repository.clear(activeConfig)
        activeConfig = null
        sessionToken = ""
    }
}

@KoinViewModel
class ElectricityViewModel(
    repository: ElectricityRepository,
    private val appSettingsRepository: AppSettingsRepository,
) : SharedElectricityViewModel(
    dataSource = AndroidElectricityDataSource(repository),
) {
    val lowThresholdKwh: StateFlow<Float> = appSettingsRepository.getAppSettings()
        .map { it.electricityLowThresholdKwh }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 15f)

    fun setLowThresholdKwh(thresholdKwh: Float) {
        viewModelScope.launch {
            appSettingsRepository.setElectricityLowThreshold(thresholdKwh)
        }
    }
}
