package com.wild0408.nanxinshiguang.feature.campuscard.ui

import com.wild0408.nanxinshiguang.feature.campuscard.data.ElecLocationOption
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardRepository
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityConfig
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 宿舍电费充值的宿舍三级联动选择与剩余电量查询助手（只读参考电费页绑定宿舍，不回写电费页配置）。
 */
internal class CampusCardElectricityLocationHelper(
    private val scope: CoroutineScope,
    private val repository: CampusCardRepository,
    private val electricityRepository: ElectricityRepository,
    private val state: MutableStateFlow<CampusCardUiState>,
) {
    private var elecLocationJob: Job? = null
    private var elecBalanceJob: Job? = null
    private var cachedBoundElectricity: ElectricityConfig? = null
    private var electricityConfigLoaded: Boolean = false

    val currentBoundElectricity: ElectricityConfig?
        get() = cachedBoundElectricity

    val isConfigLoaded: Boolean
        get() = electricityConfigLoaded

    fun observeConfig() {
        scope.launch {
            electricityRepository.configFlow.collect { cfg ->
                cachedBoundElectricity = cfg
                electricityConfigLoaded = true
            }
        }
    }

    suspend fun resolveBoundConfig(): ElectricityConfig? {
        return runCatching { electricityRepository.configFlow.first() }.getOrNull()?.also {
            cachedBoundElectricity = it
            electricityConfigLoaded = true
        }
    }

    fun startEditingElecRoom() {
        state.update {
            it.copy(rechargeSheet = it.rechargeSheet.copy(elecEditingRoom = true, error = null))
        }
        if (state.value.rechargeSheet.elecCampuses.isEmpty()) {
            loadElecCampuses()
        }
    }

    fun cancelEditingElecRoom() {
        if (state.value.rechargeSheet.elecRoom != null) {
            state.update {
                it.copy(rechargeSheet = it.rechargeSheet.copy(elecEditingRoom = false, error = null))
            }
        }
    }

    fun loadElecCampuses() {
        elecLocationJob?.cancel()
        elecLocationJob = scope.launch {
            state.update {
                it.copy(rechargeSheet = it.rechargeSheet.copy(elecLocationLoading = true, error = null))
            }
            try {
                val list = repository.getElectricityLocations(level = 0)
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            elecCampuses = list,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            error = e.message ?: "加载校区列表失败",
                        ),
                    )
                }
            }
        }
    }

    fun selectElecCampus(campus: ElecLocationOption) {
        state.update {
            it.copy(
                rechargeSheet = it.rechargeSheet.copy(
                    elecCampus = campus,
                    elecBuilding = null,
                    elecRoom = null,
                    elecBuildings = emptyList(),
                    elecRooms = emptyList(),
                    elecRoomBalanceHint = null,
                    elecLocationLoading = true,
                    error = null,
                ),
            )
        }
        elecLocationJob?.cancel()
        elecLocationJob = scope.launch {
            try {
                val buildings = repository.getElectricityLocations(level = 1, campusId = campus.value)
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            elecBuildings = buildings,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            error = e.message ?: "加载楼栋列表失败",
                        ),
                    )
                }
            }
        }
    }

    fun selectElecBuilding(building: ElecLocationOption) {
        val campus = state.value.rechargeSheet.elecCampus ?: return
        state.update {
            it.copy(
                rechargeSheet = it.rechargeSheet.copy(
                    elecBuilding = building,
                    elecRoom = null,
                    elecRooms = emptyList(),
                    elecRoomBalanceHint = null,
                    elecLocationLoading = true,
                    error = null,
                ),
            )
        }
        elecLocationJob?.cancel()
        elecLocationJob = scope.launch {
            try {
                val rooms = repository.getElectricityLocations(
                    level = 2,
                    campusId = campus.value,
                    buildingId = building.value,
                )
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            elecRooms = rooms,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.update {
                    it.copy(
                        rechargeSheet = it.rechargeSheet.copy(
                            elecLocationLoading = false,
                            error = e.message ?: "加载房间列表失败",
                        ),
                    )
                }
            }
        }
    }

    fun selectElecRoom(room: ElecLocationOption) {
        val sheet = state.value.rechargeSheet
        val campus = sheet.elecCampus ?: return
        val building = sheet.elecBuilding ?: return
        state.update {
            it.copy(
                rechargeSheet = it.rechargeSheet.copy(
                    elecRoom = room,
                    elecEditingRoom = false,
                    elecRoomBalanceHint = "正在查询剩余电量...",
                    error = null,
                ),
            )
        }
        refreshElecRoomBalanceHint(campus, building, room)
    }

    fun refreshElecRoomBalanceHint(
        campus: ElecLocationOption,
        building: ElecLocationOption,
        room: ElecLocationOption,
    ) {
        elecBalanceJob?.cancel()
        elecBalanceJob = scope.launch {
            val customInfo = "${campus.name} ${building.name} ${room.name}"
            val hint = runCatching {
                repository.getElectricityRoomThirdData(
                    campusId = campus.value,
                    buildingId = building.value,
                    roomId = room.value,
                    customInfo = customInfo,
                ).balanceText?.let { "当前剩余电量 $it 度" }
            }.getOrNull()
            if (hint != null) {
                state.update { uiState ->
                    if (uiState.rechargeSheet.elecRoom?.value == room.value) {
                        uiState.copy(rechargeSheet = uiState.rechargeSheet.copy(elecRoomBalanceHint = hint))
                    } else {
                        uiState
                    }
                }
            }
        }
    }
}
