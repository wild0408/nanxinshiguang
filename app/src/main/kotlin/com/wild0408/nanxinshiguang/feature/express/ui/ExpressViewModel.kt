package com.wild0408.nanxinshiguang.feature.express.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.common.AppStrings
import com.wild0408.nanxinshiguang.core.ui.viewmodel.SharedExpressViewModel
import com.wild0408.nanxinshiguang.feature.express.data.ExpressOemSmsGuide
import com.wild0408.nanxinshiguang.feature.express.data.ExpressOemSmsHint
import com.wild0408.nanxinshiguang.feature.express.data.ExpressOemSmsInspector
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.express.data.ExpressSyncResult
import com.wild0408.nanxinshiguang.feature.express.data.ExpressSyncSummary
import com.wild0408.nanxinshiguang.feature.express.data.OemNotificationSmsStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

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

private data class ExpressAndroidPlatformState(
    val hasSmsPermission: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncSummary: ExpressSyncSummary? = null,
    val oemSmsHint: ExpressOemSmsHint? = null,
    val oemHintDismissed: Boolean = false,
    val errorMessage: String? = null,
)

private const val AUTO_SYNC_COOLDOWN_MS = 5_000L

private fun androidExpressFeedbackMessages(): ExpressFeedbackMessages = ExpressFeedbackMessages(
    pasteNoMatch = { AppStrings.get(R.string.express_paste_no_match_toast) },
    pasteAllDuplicate = { AppStrings.get(R.string.express_paste_all_duplicate_toast) },
    pastePartialAdded = { added, duplicate ->
        AppStrings.get(R.string.express_paste_partial_added_toast, added, duplicate)
    },
    pasteAdded = { added -> AppStrings.get(R.string.express_paste_added_toast, added) },
    manualAdded = { AppStrings.get(R.string.express_manual_added_toast) },
    manualInvalid = { AppStrings.get(R.string.express_manual_invalid_toast) },
    updated = { AppStrings.get(R.string.express_updated_toast) },
    markedPickedUp = { AppStrings.get(R.string.express_marked_picked_up_toast) },
    restoredPending = { AppStrings.get(R.string.express_restored_pending_toast) },
    stationMarkedPickedUp = { count ->
        AppStrings.get(R.string.express_station_marked_picked_up_toast, count)
    },
    deleted = { AppStrings.get(R.string.express_deleted_toast) },
    clearedPickedUp = { AppStrings.get(R.string.express_cleared_picked_up_toast) },
)

@KoinViewModel
class ExpressViewModel(
    repository: ExpressRepository,
    private val oemSmsInspector: ExpressOemSmsInspector,
) : SharedExpressViewModel(
    repository = repository,
    messages = androidExpressFeedbackMessages(),
) {

    private val romInfo = oemSmsInspector.currentRomInfo()
    private var lastNotificationSmsStatus: OemNotificationSmsStatus =
        oemSmsInspector.checkNotificationSmsStatus()

    private val _platformState = MutableStateFlow(
        run {
            val granted = repository.hasSmsPermission()
            ExpressAndroidPlatformState(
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

    val uiState: StateFlow<ExpressUiState> = combine(
        _platformState,
        sharedUiState,
    ) { platform, shared ->
        ExpressUiState(
            hasSmsPermission = platform.hasSmsPermission,
            isSyncing = platform.isSyncing,
            selectedTab = shared.selectedTab,
            selectedStation = shared.selectedStation,
            lastSyncSummary = platform.lastSyncSummary,
            oemSmsHint = platform.oemSmsHint,
            oemHintDismissed = platform.oemHintDismissed,
            errorMessage = platform.errorMessage,
            feedbackMessage = shared.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ExpressUiState(
            hasSmsPermission = _platformState.value.hasSmsPermission,
            oemSmsHint = _platformState.value.oemSmsHint,
        ),
    )

    private var lastAutoSyncAttemptAtMs = 0L

    init {
        viewModelScope.launch {
            repository.ensureLoaded()
            val granted = repository.hasSmsPermission()
            val notifStatus = oemSmsInspector.checkNotificationSmsStatus()
            lastNotificationSmsStatus = notifStatus
            _platformState.update { current ->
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

        _platformState.update { current ->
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
            !_platformState.value.isSyncing
        ) {
            lastAutoSyncAttemptAtMs = now
            syncFromSms(userInitiated = justUnlockedNotificationSms)
        }
    }

    fun onPermissionResult(granted: Boolean) {
        val notifStatus = oemSmsInspector.checkNotificationSmsStatus()
        lastNotificationSmsStatus = notifStatus
        _platformState.update { current ->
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
            expressController.postFeedback(AppStrings.get(R.string.express_permission_denied_toast))
        }
    }

    fun dismissOemHint() {
        _platformState.update { it.copy(oemHintDismissed = true, oemSmsHint = null) }
    }

    fun syncFromSms(
        userInitiated: Boolean = true,
        scanDaysOverride: Int? = null,
    ) {
        if (_platformState.value.isSyncing) return
        viewModelScope.launch {
            _platformState.update { it.copy(isSyncing = true, errorMessage = null) }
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
                    _platformState.update {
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
                        )
                    }
                    if (toast != null) {
                        expressController.postFeedback(toast)
                    }
                }

                ExpressSyncResult.PermissionDenied -> {
                    _platformState.update {
                        it.copy(
                            hasSmsPermission = false,
                            isSyncing = false,
                        )
                    }
                    if (userInitiated) {
                        expressController.postFeedback(AppStrings.get(R.string.express_permission_denied_toast))
                    }
                }

                is ExpressSyncResult.Failure -> {
                    _platformState.update {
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

    fun changeScanDays(days: Int) {
        viewModelScope.launch {
            repository.updateScanDays(days)
            if (repository.hasSmsPermission()) {
                syncFromSms(userInitiated = true, scanDaysOverride = days)
            }
        }
    }
}
