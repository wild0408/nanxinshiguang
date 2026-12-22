package com.wild0408.nanxinshiguang.feature.express.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel

enum class ExpressFilterTab {
    PENDING,
    PICKED_UP,
}

/** 跨平台 OEM 短信权限引导横幅展示模型（由 Android 端解析资源文本后传入）。 */
@Immutable
data class ExpressOemSmsBannerModel(
    val title: String,
    val body: String,
    val actionLabel: String,
    val opensOemPermissionSettings: Boolean,
    val isWarning: Boolean,
)

/** 共享快递取件中心页面展示状态。 */
@Immutable
data class ExpressContentUiState(
    val hasSmsPermission: Boolean = false,
    val permissionRequestedOnce: Boolean = false,
    val notifListenerEnabled: Boolean = false,
    val isSyncing: Boolean = false,
    val selectedTab: ExpressFilterTab = ExpressFilterTab.PENDING,
    val selectedStation: String? = null,
    val oemSmsBanner: ExpressOemSmsBannerModel? = null,
    val errorMessage: String? = null,
)

/** 快递取件中心交互回调集合。 */
@Immutable
data class ExpressActions(
    val onBack: () -> Unit,
    val onRequestSmsSyncOrPermission: () -> Unit = {},
    val onOpenPermissionSettings: () -> Unit = {},
    val onOpenNotifListenerSettings: () -> Unit = {},
    val onDismissOemHint: () -> Unit = {},
    val onSelectTab: (ExpressFilterTab) -> Unit = {},
    val onSelectStation: (String?) -> Unit = {},
    val onChangeScanDays: (Int) -> Unit = {},
    val onImportSmsText: (rawText: String, onDone: (Boolean) -> Unit) -> Unit = { _, _ -> },
    val onAddManualParcel: (
        pickupCode: String,
        station: String,
        carrier: String,
        onDone: (Boolean) -> Unit,
    ) -> Unit = { _, _, _, _ -> },
    val onUpdateParcel: (id: String, pickupCode: String, station: String, carrier: String) -> Unit =
        { _, _, _, _ -> },
    val onTogglePickedUp: (ExpressParcel) -> Unit = {},
    val onMarkStationPickedUp: (String) -> Unit = {},
    val onDeleteParcel: (String) -> Unit = {},
    val onClearPickedUp: () -> Unit = {},
    val onOpenCampusMap: (query: String) -> Unit = {},
)
