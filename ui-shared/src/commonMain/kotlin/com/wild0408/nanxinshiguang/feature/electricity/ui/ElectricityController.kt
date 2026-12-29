package com.wild0408.nanxinshiguang.feature.electricity.ui

import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityLocation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ElectricitySavedSelection(
    val studentId: String,
    val campus: ElectricityLocation,
    val building: ElectricityLocation,
    val room: ElectricityLocation,
    val cachedBalance: Double? = null,
    val lastUpdated: Long? = null,
    val initialHistory: List<Pair<Long, Double>> = emptyList(),
)

data class ElectricityBalanceSnapshot(
    val studentId: String,
    val balance: Double,
    val queriedAt: Long,
    val history: List<Pair<Long, Double>>? = null,
)

interface ElectricityControllerDataSource {
    suspend fun currentStudentId(): String
    suspend fun loadSavedSelection(): ElectricitySavedSelection?
    suspend fun loadCachedCampuses(): List<ElectricityLocation> = emptyList()
    suspend fun loadCachedBuildings(campusValue: String): List<ElectricityLocation> = emptyList()
    suspend fun loadCachedRooms(campusValue: String, buildingValue: String): List<ElectricityLocation> = emptyList()
    suspend fun fetchCampuses(): List<ElectricityLocation>
    suspend fun fetchBuildings(campusValue: String): List<ElectricityLocation>
    suspend fun fetchRooms(campusValue: String, buildingValue: String): List<ElectricityLocation>
    suspend fun queryAndSave(
        campus: ElectricityLocation,
        building: ElectricityLocation,
        room: ElectricityLocation,
    ): ElectricityBalanceSnapshot
    fun observeHistory(
        campus: ElectricityLocation,
        building: ElectricityLocation,
        room: ElectricityLocation,
    ): Flow<List<Pair<Long, Double>>> = emptyFlow()
    suspend fun clearSavedSelection() {}
}

/**
 * 宿舍电费跨平台共享状态控制器（统一 Android `ElectricityViewModel` 与 KMP `LiveDorm`）：
 * - 启动自动回显本地缓存的校区/楼栋/房间配置、历史曲线与余额，并后台刷新最新电量；
 * - 支持校区 → 楼栋 → 房间三级级联加载（优先命中本地缓存，未命中再走远端接口）；
 * - 统一管理配置编辑、保存查询、错误关闭与配置清除。
 */
class ElectricityController(
    private val scope: CoroutineScope,
    private val dataSource: ElectricityControllerDataSource,
    private val formatError: (Throwable, String) -> String = { err, fallback -> err.message ?: fallback },
    private val autoConfigureWhenUnbound: Boolean = false,
) {
    private val _state = MutableStateFlow(ElectricityUiState())
    val state: StateFlow<ElectricityUiState> = _state.asStateFlow()

    private var activeSelection: ElectricitySavedSelection? = null
    private var historyJob: Job? = null

    fun start() {
        scope.launch {
            safeCall {
                val studentId = dataSource.currentStudentId()
                val saved = dataSource.loadSavedSelection()
                val campuses = dataSource.loadCachedCampuses()
                if (saved != null) {
                    activeSelection = saved
                    val buildings = dataSource.loadCachedBuildings(saved.campus.value)
                    val rooms = dataSource.loadCachedRooms(saved.campus.value, saved.building.value)
                    _state.value = _state.value.copy(
                        isInitializing = false,
                        isConfigured = true,
                        isLoggedIn = true,
                        isLoading = true,
                        studentId = saved.studentId,
                        campuses = campuses,
                        buildings = buildings,
                        rooms = rooms,
                        selectedCampus = saved.campus,
                        selectedBuilding = saved.building,
                        selectedRoom = saved.room,
                        balance = saved.cachedBalance,
                        lastUpdated = saved.lastUpdated,
                        history = saved.initialHistory,
                    )
                    observeHistory(saved.campus, saved.building, saved.room)
                    refreshSelection(saved.campus, saved.building, saved.room)
                } else {
                    _state.value = _state.value.copy(
                        isInitializing = false,
                        studentId = studentId,
                        campuses = campuses,
                    )
                    if (autoConfigureWhenUnbound && studentId.isNotBlank()) {
                        loginAndLoadCampuses()
                    }
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isInitializing = false,
                        errorMessage = formatError(error, "电费配置加载失败"),
                    )
                }
            }
        }
    }

    fun loginAndLoadCampuses() {
        if (_state.value.isLoadingLocations) return
        scope.launch {
            _state.update { it.copy(isLoadingLocations = true, errorMessage = null) }
            safeCall {
                val cached = dataSource.loadCachedCampuses()
                val campuses = cached.ifEmpty { dataSource.fetchCampuses() }
                val studentId = dataSource.currentStudentId()
                studentId to campuses
            }.onSuccess { (studentId, campuses) ->
                _state.update {
                    it.copy(
                        isLoggedIn = true,
                        isLoadingLocations = false,
                        studentId = studentId.ifBlank { it.studentId },
                        campuses = campuses,
                        errorMessage = null,
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isLoggedIn = false,
                        isLoadingLocations = false,
                        errorMessage = formatError(error, "统一认证失败"),
                    )
                }
            }
        }
    }

    fun loadCampuses() {
        if (!_state.value.isLoggedIn) {
            loginAndLoadCampuses()
            return
        }
        if (_state.value.campuses.isNotEmpty() || _state.value.isLoadingLocations) return
        scope.launch {
            loadLocations("校区列表加载失败") { dataSource.fetchCampuses() }
                ?.let { campuses -> _state.update { it.copy(campuses = campuses) } }
        }
    }

    fun selectCampus(campus: ElectricityLocation) {
        _state.update {
            it.copy(
                selectedCampus = campus,
                selectedBuilding = null,
                selectedRoom = null,
                buildings = emptyList(),
                rooms = emptyList(),
                errorMessage = null,
            )
        }
        scope.launch {
            val cached = safeCall { dataSource.loadCachedBuildings(campus.value) }.getOrDefault(emptyList())
            if (cached.isNotEmpty()) {
                _state.update { it.copy(buildings = cached) }
                return@launch
            }
            loadLocations("楼栋列表加载失败") { dataSource.fetchBuildings(campus.value) }
                ?.let { buildings -> _state.update { it.copy(buildings = buildings) } }
        }
    }

    fun selectBuilding(building: ElectricityLocation) {
        val campus = _state.value.selectedCampus ?: return
        _state.update {
            it.copy(
                selectedBuilding = building,
                selectedRoom = null,
                rooms = emptyList(),
                errorMessage = null,
            )
        }
        scope.launch {
            val cached = safeCall { dataSource.loadCachedRooms(campus.value, building.value) }
                .getOrDefault(emptyList())
            if (cached.isNotEmpty()) {
                _state.update { it.copy(rooms = cached) }
                return@launch
            }
            loadLocations("房号列表加载失败") { dataSource.fetchRooms(campus.value, building.value) }
                ?.let { rooms -> _state.update { it.copy(rooms = rooms) } }
        }
    }

    fun selectRoom(room: ElectricityLocation) {
        _state.update { it.copy(selectedRoom = room) }
    }

    fun saveAndQuery() {
        if (_state.value.isLoading) return
        val current = _state.value
        val campus = current.selectedCampus ?: return
        val building = current.selectedBuilding ?: return
        val room = current.selectedRoom ?: return
        scope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            refreshSelection(campus, building, room, markConfiguredAndCloseEdit = true)
        }
    }

    fun refresh() {
        val target = activeSelection ?: run {
            val s = _state.value
            val c = s.selectedCampus ?: return
            val b = s.selectedBuilding ?: return
            val r = s.selectedRoom ?: return
            ElectricitySavedSelection(s.studentId, c, b, r)
        }
        if (_state.value.isLoading) return
        scope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            refreshSelection(target.campus, target.building, target.room)
        }
    }

    fun editConfiguration() {
        _state.update { it.copy(editing = true, errorMessage = null) }
        if (_state.value.campuses.isEmpty()) {
            loginAndLoadCampuses()
        }
    }

    fun dismissError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun clearConfiguration() {
        scope.launch {
            safeCall { dataSource.clearSavedSelection() }
            historyJob?.cancel()
            historyJob = null
            activeSelection = null
            val studentId = safeCall { dataSource.currentStudentId() }.getOrDefault("")
            _state.value = ElectricityUiState(
                isInitializing = false,
                studentId = studentId,
            )
        }
    }

    private suspend fun refreshSelection(
        campus: ElectricityLocation,
        building: ElectricityLocation,
        room: ElectricityLocation,
        markConfiguredAndCloseEdit: Boolean = false,
    ) {
        safeCall { dataSource.queryAndSave(campus, building, room) }
            .onSuccess { snapshot ->
                activeSelection = ElectricitySavedSelection(
                    studentId = snapshot.studentId,
                    campus = campus,
                    building = building,
                    room = room,
                    cachedBalance = snapshot.balance,
                    lastUpdated = snapshot.queriedAt,
                    initialHistory = snapshot.history ?: _state.value.history,
                )
                _state.update {
                    it.copy(
                        isConfigured = if (markConfiguredAndCloseEdit) true else it.isConfigured,
                        isLoggedIn = true,
                        isLoading = false,
                        studentId = snapshot.studentId.ifBlank { it.studentId },
                        balance = snapshot.balance,
                        lastUpdated = snapshot.queriedAt,
                        history = snapshot.history ?: it.history,
                        editing = if (markConfiguredAndCloseEdit) false else it.editing,
                        errorMessage = null,
                    )
                }
                observeHistory(campus, building, room)
            }
            .onFailure { error ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = formatError(error, "电量查询失败"),
                    )
                }
            }
    }

    private suspend fun <T> loadLocations(
        fallbackMessage: String,
        block: suspend () -> T,
    ): T? {
        _state.update { it.copy(isLoadingLocations = true) }
        return safeCall { block() }
            .onSuccess {
                _state.update { it.copy(isLoggedIn = true, isLoadingLocations = false, errorMessage = null) }
            }
            .onFailure { error ->
                _state.update {
                    it.copy(
                        isLoadingLocations = false,
                        errorMessage = formatError(error, fallbackMessage),
                    )
                }
            }
            .getOrNull()
    }

    private fun observeHistory(
        campus: ElectricityLocation,
        building: ElectricityLocation,
        room: ElectricityLocation,
    ) {
        historyJob?.cancel()
        historyJob = scope.launch {
            dataSource.observeHistory(campus, building, room).collect { history ->
                _state.update { it.copy(history = history) }
            }
        }
    }

    private inline fun <T> safeCall(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (t: Throwable) {
        Result.failure(t)
    }
}
