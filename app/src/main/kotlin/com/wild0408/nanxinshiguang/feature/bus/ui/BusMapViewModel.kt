package com.wild0408.nanxinshiguang.feature.bus.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.bus.data.BusRepository
import com.wild0408.nanxinshiguang.feature.bus.data.BusSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

/** 轮询间隔：车辆位置刷新频率与校园平台页面一致。 */
private const val BUS_POLL_INTERVAL_MILLIS = 5_000L

@Immutable
data class BusMapUiState(
    val snapshot: BusSnapshot? = null,
    val loading: Boolean = true,
    val error: String? = null,
) {
    val lastUpdatedMillis: Long? get() = snapshot?.fetchedAtMillis
}

@KoinViewModel
class BusMapViewModel(
    private val repository: BusRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BusMapUiState())
    val uiState: StateFlow<BusMapUiState> = _uiState.asStateFlow()

    private var pollingJob: Job? = null

    /** 前台恢复时开启周期轮询，避免后台空转。 */
    fun startPolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive) {
                refreshNow()
                delay(BUS_POLL_INTERVAL_MILLIS)
            }
        }
    }

    /** 退到后台或离开页面时立即停止轮询。 */
    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    /** 手动刷新入口（页面按钮 / 顶栏刷新）。 */
    fun refresh() {
        viewModelScope.launch {
            refreshNow()
        }
    }

    internal suspend fun refreshNow() {
        _uiState.update { it.copy(loading = true) }
        try {
            val snapshot = repository.fetchSnapshot()
            _uiState.update {
                it.copy(
                    snapshot = snapshot,
                    loading = false,
                    error = null,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    loading = false,
                    error = e.message,
                )
            }
        }
    }
}
