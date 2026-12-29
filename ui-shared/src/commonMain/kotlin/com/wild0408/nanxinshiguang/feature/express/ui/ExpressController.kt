package com.wild0408.nanxinshiguang.feature.express.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class SharedExpressUiState(
    val selectedTab: ExpressFilterTab = ExpressFilterTab.PENDING,
    val selectedStation: String? = null,
    val feedbackMessage: String? = null,
)

data class ExpressFeedbackMessages(
    val pasteNoMatch: () -> String = { "未识别到取件码" },
    val pasteAllDuplicate: () -> String = { "取件码已存在，未重复导入" },
    val pastePartialAdded: (added: Int, duplicate: Int) -> String = { added, duplicate ->
        "已导入 $added 件（重复 $duplicate 件）"
    },
    val pasteAdded: (added: Int) -> String = { added -> "已导入 $added 件快递" },
    val manualAdded: () -> String = { "已添加取件码" },
    val manualInvalid: () -> String = { "请填写完整的取件码和驿站名称" },
    val updated: () -> String = { "已更新取件信息" },
    val markedPickedUp: () -> String = { "已标记为已取件" },
    val restoredPending: () -> String = { "已恢复为待取件" },
    val stationMarkedPickedUp: (count: Int) -> String = { count -> "已将该驿站 $count 件快递标记为已取件" },
    val deleted: () -> String = { "已删除取件记录" },
    val clearedPickedUp: () -> String = { "已清空已取件记录" },
) {
    companion object {
        val Default = ExpressFeedbackMessages()
    }
}

/**
 * 快递取件码跨平台共享状态控制器（统一 Android `ExpressViewModel` 与 KMP `LiveExpress`）：
 * - 托管待取/已取 Tab 切换、驿站筛选、短信粘贴导入、手动增改删、批量取件与提示反馈；
 * - Android 端在此之上保留系统短信扫描权限、厂商通知类短信检测与冷却策略。
 */
class ExpressController(
    private val scope: CoroutineScope,
    private val repository: ExpressRepository,
    private val messages: ExpressFeedbackMessages = ExpressFeedbackMessages.Default,
) {
    val expressState: StateFlow<ExpressState> = repository.state

    private val _sharedUiState = MutableStateFlow(SharedExpressUiState())
    val sharedUiState: StateFlow<SharedExpressUiState> = _sharedUiState.asStateFlow()

    fun selectTab(tab: ExpressFilterTab) {
        _sharedUiState.update { current ->
            if (current.selectedTab == tab) current
            else current.copy(selectedTab = tab, selectedStation = null)
        }
    }

    fun selectStation(station: String?) {
        _sharedUiState.update { it.copy(selectedStation = station) }
    }

    fun importFromSmsText(rawText: String, onDone: (Boolean) -> Unit = {}) {
        scope.launch {
            val result = repository.importFromSmsText(rawText)
            val message = when {
                result.matchedCount == 0 -> messages.pasteNoMatch()
                result.addedCount == 0 -> messages.pasteAllDuplicate()
                result.duplicateCount > 0 -> messages.pastePartialAdded(result.addedCount, result.duplicateCount)
                else -> messages.pasteAdded(result.addedCount)
            }
            _sharedUiState.update { it.copy(feedbackMessage = message) }
            onDone(result.addedCount > 0)
        }
    }

    fun addManualParcel(
        pickupCode: String,
        station: String,
        carrier: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        scope.launch {
            val added = repository.addManualParcel(
                pickupCode = pickupCode,
                station = station,
                carrier = carrier,
            )
            if (added != null) {
                _sharedUiState.update {
                    it.copy(
                        selectedTab = ExpressFilterTab.PENDING,
                        selectedStation = null,
                        feedbackMessage = messages.manualAdded(),
                    )
                }
                onDone(true)
            } else {
                _sharedUiState.update { it.copy(feedbackMessage = messages.manualInvalid()) }
                onDone(false)
            }
        }
    }

    fun updateParcel(
        id: String,
        pickupCode: String,
        station: String,
        carrier: String,
    ) {
        scope.launch {
            repository.updateParcel(
                id = id,
                pickupCode = pickupCode,
                station = station,
                carrier = carrier,
            )
            _sharedUiState.update { it.copy(feedbackMessage = messages.updated()) }
        }
    }

    fun togglePickedUp(parcel: ExpressParcel) {
        scope.launch {
            repository.togglePickedUp(parcel.id)
            val toast = if (!parcel.isPickedUp) {
                messages.markedPickedUp()
            } else {
                messages.restoredPending()
            }
            _sharedUiState.update { it.copy(feedbackMessage = toast) }
        }
    }

    fun markStationPickedUp(station: String) {
        scope.launch {
            val count = repository.markStationPickedUp(station)
            if (count > 0) {
                _sharedUiState.update {
                    it.copy(
                        selectedStation = if (it.selectedStation == station) null else it.selectedStation,
                        feedbackMessage = messages.stationMarkedPickedUp(count),
                    )
                }
            }
        }
    }

    fun deleteParcel(id: String) {
        scope.launch {
            repository.deleteParcel(id)
            _sharedUiState.update { it.copy(feedbackMessage = messages.deleted()) }
        }
    }

    fun clearPickedUp() {
        scope.launch {
            repository.clearPickedUp()
            _sharedUiState.update {
                it.copy(
                    selectedStation = null,
                    feedbackMessage = messages.clearedPickedUp(),
                )
            }
        }
    }

    fun postFeedback(message: String) {
        _sharedUiState.update { it.copy(feedbackMessage = message) }
    }

    fun consumeFeedback() {
        _sharedUiState.update { it.copy(feedbackMessage = null) }
    }
}
