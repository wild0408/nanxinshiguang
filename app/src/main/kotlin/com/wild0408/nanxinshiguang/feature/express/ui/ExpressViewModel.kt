package com.wild0408.nanxinshiguang.feature.express.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.common.AppStrings
import com.wild0408.nanxinshiguang.feature.express.data.ExpressOemSmsGuide
import com.wild0408.nanxinshiguang.feature.express.data.ExpressOemSmsHint
import com.wild0408.nanxinshiguang.feature.express.data.ExpressOemSmsInspector
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.express.data.ExpressSyncResult
import com.wild0408.nanxinshiguang.feature.express.data.ExpressSyncSummary
import com.wild0408.nanxinshiguang.feature.express.data.OemNotificationSmsStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

enum class ExpressFilterTab {
    PENDING,
    PICKED_UP,
}

@Immutable
data class ExpressUiState(
    val hasSmsPermission: Boolean = false,
    val isSyncing: Boolean = false,
    val selectedTab: ExpressFilterTab = ExpressFilterTab.PENDING,
    val selectedStation: String? = null,
    val lastSyncSummary: ExpressSyncSummary? = null,
    val oemSmsHint: ExpressOemSmsHint? = null,
    val oemHintDismissed: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
)

private const val AUTO_SYNC_COOLDOWN_MS = 5_000L

@KoinViewModel
class ExpressViewModel(
    private val repository: ExpressRepository,
    private val oemSmsInspector: ExpressOemSmsInspector,
) : ViewModel() {

    val expressState: StateFlow<ExpressState> = repository.state

    private val romInfo = oemSmsInspector.currentRomInfo()
    private var lastNotificationSmsStatus: OemNotificationSmsStatus =
        oemSmsInspector.checkNotificationSmsStatus()

    private val _uiState = MutableStateFlow(
        run {
            val granted = repository.hasSmsPermission()
            ExpressUiState(
                hasSmsPermission = granted,
                oemSmsHint = ExpressOemSmsGuide.resolveHint(
                    romInfo = romInfo,
                    status = lastNotificationSmsStatus,
                    hasSmsPermission = granted,
                    scannedSmsCount = null,
                    dismissed = false,
                ),
            )
        },
    )
    val uiState: StateFlow<ExpressUiState> = _uiState.asStateFlow()

    private var lastAutoSyncAttemptAtMs = 0L

    init {
        viewModelScope.launch {
            repository.ensureLoaded()
            val granted = repository.hasSmsPermission()
            val notifStatus = oemSmsInspector.checkNotificationSmsStatus()
            lastNotificationSmsStatus = notifStatus
            _uiState.update { current ->
                current.copy(
                    hasSmsPermission = granted,
                    oemSmsHint = ExpressOemSmsGuide.resolveHint(
                        romInfo = romInfo,
                        status = notifStatus,
                        hasSmsPermission = granted,
                        scannedSmsCount = current.lastSyncSummary?.scannedSmsCount,
                        dismissed = current.oemHintDismissed,
                    ),
                )
            }
        }
    }

    fun onScreenResumed() {
        val granted = repository.hasSmsPermission()
        val prevStatus = lastNotificationSmsStatus
        val notifStatus = oemSmsInspector.checkNotificationSmsStatus()
        lastNotificationSmsStatus = notifStatus

        // 用户从厂商权限页开启「读取通知类短信」返回时，跳过冷却立即重扫
        val justUnlockedNotificationSms =
            prevStatus == OemNotificationSmsStatus.BLOCKED &&
                notifStatus == OemNotificationSmsStatus.ALLOWED

        _uiState.update { current ->
            val nextDismissed = if (justUnlockedNotificationSms) false else current.oemHintDismissed
            current.copy(
                hasSmsPermission = granted,
                oemHintDismissed = nextDismissed,
                oemSmsHint = ExpressOemSmsGuide.resolveHint(
                    romInfo = romInfo,
                    status = notifStatus,
                    hasSmsPermission = granted,
                    scannedSmsCount = current.lastSyncSummary?.scannedSmsCount,
                    dismissed = nextDismissed,
                ),
            )
        }
        if (!granted) return

        val now = System.currentTimeMillis()
        if ((justUnlockedNotificationSms || now - lastAutoSyncAttemptAtMs >= AUTO_SYNC_COOLDOWN_MS) &&
            !_uiState.value.isSyncing
        ) {
            lastAutoSyncAttemptAtMs = now
            syncFromSms(userInitiated = justUnlockedNotificationSms)
        }
    }

    fun onPermissionResult(granted: Boolean) {
        val notifStatus = oemSmsInspector.checkNotificationSmsStatus()
        lastNotificationSmsStatus = notifStatus
        _uiState.update { current ->
            current.copy(
                hasSmsPermission = granted,
                oemSmsHint = ExpressOemSmsGuide.resolveHint(
                    romInfo = romInfo,
                    status = notifStatus,
                    hasSmsPermission = granted,
                    scannedSmsCount = current.lastSyncSummary?.scannedSmsCount,
                    dismissed = current.oemHintDismissed,
                ),
            )
        }
        if (granted) {
            lastAutoSyncAttemptAtMs = System.currentTimeMillis()
            syncFromSms(userInitiated = true)
        } else {
            _uiState.update {
                it.copy(feedbackMessage = AppStrings.get(R.string.express_permission_denied_toast))
            }
        }
    }

    fun dismissOemHint() {
        _uiState.update { it.copy(oemHintDismissed = true, oemSmsHint = null) }
    }

    fun syncFromSms(
        userInitiated: Boolean = true,
        scanDaysOverride: Int? = null,
    ) {
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, errorMessage = null) }
            when (val result = repository.syncFromSms(scanDaysOverride = scanDaysOverride)) {
                is ExpressSyncResult.Success -> {
                    val summary = result.summary
                    val toast = when {
                        summary.newlyAddedCount > 0 -> AppStrings.get(
                            R.string.express_sync_added_toast,
                            summary.newlyAddedCount,
                        )
                        userInitiated && summary.scannedSmsCount == 0 -> AppStrings.get(
                            R.string.express_sync_empty_inbox_toast,
                        )
                        userInitiated -> AppStrings.get(
                            R.string.express_sync_up_to_date_toast,
                            summary.scannedSmsCount,
                        )
                        else -> null
                    }
                    val notifStatus = oemSmsInspector.checkNotificationSmsStatus()
                    lastNotificationSmsStatus = notifStatus
                    _uiState.update {
                        it.copy(
                            hasSmsPermission = true,
                            isSyncing = false,
                            lastSyncSummary = summary,
                            oemSmsHint = ExpressOemSmsGuide.resolveHint(
                                romInfo = romInfo,
                                status = notifStatus,
                                hasSmsPermission = true,
                                scannedSmsCount = summary.scannedSmsCount,
                                dismissed = it.oemHintDismissed,
                            ),
                            feedbackMessage = toast ?: it.feedbackMessage,
                        )
                    }
                }

                ExpressSyncResult.PermissionDenied -> {
                    _uiState.update {
                        it.copy(
                            hasSmsPermission = false,
                            isSyncing = false,
                            feedbackMessage = if (userInitiated) {
                                AppStrings.get(R.string.express_permission_denied_toast)
                            } else {
                                it.feedbackMessage
                            },
                        )
                    }
                }

                is ExpressSyncResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            errorMessage = result.message.ifBlank {
                                AppStrings.get(R.string.express_sync_failed_fallback)
                            },
                        )
                    }
                }
            }
        }
    }

    fun selectTab(tab: ExpressFilterTab) {
        _uiState.update { current ->
            if (current.selectedTab == tab) current
            else current.copy(selectedTab = tab, selectedStation = null)
        }
    }

    fun selectStation(station: String?) {
        _uiState.update { it.copy(selectedStation = station) }
    }

    fun changeScanDays(days: Int) {
        viewModelScope.launch {
            repository.updateScanDays(days)
            if (repository.hasSmsPermission()) {
                syncFromSms(userInitiated = true, scanDaysOverride = days)
            }
        }
    }

    fun importFromSmsText(rawText: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.importFromSmsText(rawText)
            val message = when {
                result.matchedCount == 0 -> AppStrings.get(R.string.express_paste_no_match_toast)
                result.addedCount == 0 -> AppStrings.get(R.string.express_paste_all_duplicate_toast)
                result.duplicateCount > 0 -> AppStrings.get(
                    R.string.express_paste_partial_added_toast,
                    result.addedCount,
                    result.duplicateCount,
                )
                else -> AppStrings.get(R.string.express_paste_added_toast, result.addedCount)
            }
            _uiState.update { it.copy(feedbackMessage = message) }
            onDone(result.addedCount > 0)
        }
    }

    fun addManualParcel(
        pickupCode: String,
        station: String,
        carrier: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val added = repository.addManualParcel(
                pickupCode = pickupCode,
                station = station,
                carrier = carrier,
            )
            if (added != null) {
                _uiState.update {
                    it.copy(
                        selectedTab = ExpressFilterTab.PENDING,
                        selectedStation = null,
                        feedbackMessage = AppStrings.get(R.string.express_manual_added_toast),
                    )
                }
                onDone(true)
            } else {
                _uiState.update {
                    it.copy(feedbackMessage = AppStrings.get(R.string.express_manual_invalid_toast))
                }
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
        viewModelScope.launch {
            repository.updateParcel(
                id = id,
                pickupCode = pickupCode,
                station = station,
                carrier = carrier,
            )
            _uiState.update {
                it.copy(feedbackMessage = AppStrings.get(R.string.express_updated_toast))
            }
        }
    }

    fun togglePickedUp(parcel: ExpressParcel) {
        viewModelScope.launch {
            repository.togglePickedUp(parcel.id)
            val toast = if (!parcel.isPickedUp) {
                AppStrings.get(R.string.express_marked_picked_up_toast)
            } else {
                AppStrings.get(R.string.express_restored_pending_toast)
            }
            _uiState.update { it.copy(feedbackMessage = toast) }
        }
    }

    fun markStationPickedUp(station: String) {
        viewModelScope.launch {
            val count = repository.markStationPickedUp(station)
            if (count > 0) {
                _uiState.update {
                    it.copy(
                        selectedStation = if (it.selectedStation == station) null else it.selectedStation,
                        feedbackMessage = AppStrings.get(R.string.express_station_marked_picked_up_toast, count),
                    )
                }
            }
        }
    }

    fun deleteParcel(id: String) {
        viewModelScope.launch {
            repository.deleteParcel(id)
            _uiState.update {
                it.copy(feedbackMessage = AppStrings.get(R.string.express_deleted_toast))
            }
        }
    }

    fun clearPickedUp() {
        viewModelScope.launch {
            repository.clearPickedUp()
            _uiState.update {
                it.copy(
                    selectedStation = null,
                    feedbackMessage = AppStrings.get(R.string.express_cleared_picked_up_toast),
                )
            }
        }
    }

    fun consumeFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
