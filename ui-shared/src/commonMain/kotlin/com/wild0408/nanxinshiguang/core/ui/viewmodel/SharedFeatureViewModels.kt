package com.wild0408.nanxinshiguang.core.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinAttachment
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinPage
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSearchScope
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinController
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinControllerDataSource
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinDetailController
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinDetailControllerDataSource
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinListUiState
import com.wild0408.nanxinshiguang.feature.bulletin.ui.SharedBulletinDetailState
import com.wild0408.nanxinshiguang.feature.bus.data.BusSnapshot
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapController
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapUiState
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardController
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardControllerDataSource
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardTab
import com.wild0408.nanxinshiguang.feature.campuscard.ui.CampusCardUiState
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapGroup
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapPoint
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusPoi
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusWalkRoute
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapController
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapControllerDataSource
import com.wild0408.nanxinshiguang.feature.campusmap.ui.CampusMapUiState
import com.wild0408.nanxinshiguang.feature.classroom.data.CampusBuilding
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomController
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomDataSource
import com.wild0408.nanxinshiguang.feature.classroom.ui.FreeClassroomUiState
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityLocation
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityController
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityControllerDataSource
import com.wild0408.nanxinshiguang.feature.electricity.ui.ElectricityUiState
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressController
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressFeedbackMessages
import com.wild0408.nanxinshiguang.feature.express.ui.ExpressFilterTab
import com.wild0408.nanxinshiguang.feature.express.ui.SharedExpressUiState
import com.wild0408.nanxinshiguang.feature.library.data.LibrarySearchField
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryController
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryControllerDataSource
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryTab
import com.wild0408.nanxinshiguang.feature.library.ui.LibraryUiState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate

/**
 * 官方 KMP `androidx.lifecycle.ViewModel` 共享基类集合（Android / iOS / Desktop / HarmonyOS NEXT 四端通用）：
 * - 统一托管 `viewModelScope` 生命周期与 `onCleared()` 自动清理；
 * - 业务状态机仍由纯 Kotlin `*Controller` 承担，保证 JVM/commonTest 毫秒级零框架单测。
 */
open class SharedBusMapViewModel(
    fetchSnapshot: suspend () -> BusSnapshot,
    formatError: (Throwable) -> String? = { it.message },
) : ViewModel() {
    protected val busController = BusMapController(
        scope = viewModelScope,
        fetchSnapshot = fetchSnapshot,
        formatError = formatError,
    )

    val uiState: StateFlow<BusMapUiState> = busController.uiState

    fun startPolling() = busController.startPolling()
    fun stopPolling() = busController.stopPolling()
    fun refresh() = busController.refresh()
    suspend fun refreshNow() = busController.refreshNow()

    override fun onCleared() {
        busController.stopPolling()
        super.onCleared()
    }
}

open class SharedFreeClassroomViewModel(
    dataSource: FreeClassroomDataSource,
    initialNotLoggedIn: Boolean = false,
    autoLoad: Boolean = true,
) : ViewModel() {
    protected val controller = FreeClassroomController(
        scope = viewModelScope,
        dataSource = dataSource,
        initialNotLoggedIn = initialNotLoggedIn,
    )

    val uiState: StateFlow<FreeClassroomUiState> = controller.uiState

    init {
        if (autoLoad) {
            controller.loadBuildings()
        }
    }

    fun loadBuildings() = controller.loadBuildings()
    fun selectDate(date: LocalDate) = controller.selectDate(date)
    fun selectBuilding(building: CampusBuilding) = controller.selectBuilding(building)
    fun togglePeriodGroup(index: Int) = controller.togglePeriodGroup(index)
    fun selectFloor(floor: Int?) = controller.selectFloor(floor)
    fun refresh() = controller.refresh()
}

open class SharedLibraryViewModel(
    dataSource: LibraryControllerDataSource,
    initialLoansNotLoggedIn: Boolean = false,
    formatError: (Throwable?, String) -> String = { err, fallback -> err?.message ?: fallback },
) : ViewModel() {
    protected val controller = LibraryController(
        scope = viewModelScope,
        dataSource = dataSource,
        initialLoansNotLoggedIn = initialLoansNotLoggedIn,
        formatError = formatError,
    )

    val uiState: StateFlow<LibraryUiState> = controller.uiState

    fun selectTab(tab: LibraryTab) = controller.selectTab(tab)
    fun updateQuery(value: String) = controller.updateQuery(value)
    fun selectField(field: LibrarySearchField) = controller.selectField(field)
    fun submitSearch() = controller.submitSearch()
    fun loadMoreSearch() = controller.loadMoreSearch()
    fun refreshLoans() = controller.refreshLoans()
    fun loadMoreLoans() = controller.loadMoreLoans()
    fun openBookDetail(bibId: String, title: String) = controller.openBookDetail(bibId, title)
    fun dismissBookDetail() = controller.dismissBookDetail()
}

open class SharedBulletinViewModel(
    protected val dataSource: BulletinControllerDataSource,
    initialTabId: String = BulletinCategory.ALL.id,
    initialCachedPage: BulletinPage? = null,
    formatError: (Throwable, String) -> String = { err, fallback -> err.message ?: fallback },
) : ViewModel() {
    val controller = BulletinController(
        scope = viewModelScope,
        dataSource = dataSource,
        initialTabId = initialTabId,
        initialCachedPage = initialCachedPage,
        formatError = formatError,
    )

    val listState: StateFlow<BulletinListUiState> = controller.listState

    fun openList(initialTabId: String? = null) = controller.openList(initialTabId)
    fun selectTab(tabId: String) = controller.selectTab(tabId)
    fun refreshCurrentTab() = controller.refreshCurrentTab()
    fun loadMore() = controller.loadMore()
    fun updateSearchQuery(query: String) = controller.updateSearchQuery(query)
    fun setSearchScope(scope: BulletinSearchScope) = controller.setSearchScope(scope)
    fun submitSearch() = controller.submitSearch()
    fun clearSearch() = controller.clearSearch()
    fun setSubscriptionSheetVisible(visible: Boolean) = controller.setSubscriptionSheetVisible(visible)
    fun toggleCategorySubscription(categoryId: String) = controller.toggleCategorySubscription(categoryId)
    fun addKeyword(raw: String) = controller.addKeyword(raw)
    fun removeKeyword(keyword: String) = controller.removeKeyword(keyword)
    fun setNotifyEnabled(enabled: Boolean) = controller.setNotifyEnabled(enabled)
    fun setCheckIntervalMinutes(minutes: Int) = controller.setCheckIntervalMinutes(minutes)
    fun markRead(articleId: String) = controller.markRead(articleId)
}

open class SharedBulletinDetailViewModel<TImage, TAttachment>(
    dataSource: BulletinDetailControllerDataSource<TImage, TAttachment>,
    formatError: (Throwable, String) -> String = { err, fallback -> err.message ?: fallback },
) : ViewModel() {
    val controller = BulletinDetailController(
        scope = viewModelScope,
        dataSource = dataSource,
        formatError = formatError,
    )

    val state: StateFlow<SharedBulletinDetailState<TImage>> = controller.state

    fun load(item: BulletinItem, force: Boolean = false) = controller.load(item, force)

    fun downloadAttachment(
        attachment: BulletinAttachment,
        onDownloaded: (TAttachment) -> Unit,
    ) = controller.downloadAttachment(attachment = attachment, onDownloaded = onDownloaded)

    fun clearDownloadError() = controller.clearDownloadError()
}

open class SharedCampusMapViewModel(
    dataSource: CampusMapControllerDataSource,
    initialQuery: String = "",
    autoStart: Boolean = true,
) : ViewModel() {
    val controller = CampusMapController(
        scope = viewModelScope,
        dataSource = dataSource,
        initialQuery = initialQuery,
    )

    val uiState: StateFlow<CampusMapUiState> = controller.uiState

    init {
        if (autoStart) {
            controller.start()
        }
    }

    fun toggleBusLayer() = controller.toggleBusLayer()
    fun stopBusOverlayPolling() = controller.stopBusOverlayPolling()
    fun toggleSevenMaLayer() = controller.toggleSevenMaLayer()
    fun toggleExpressLayer() = controller.toggleExpressLayer()
    fun setShowPoiMarkers(show: Boolean) = controller.setShowPoiMarkers(show)
    fun refreshPois() = controller.refreshPois()
    fun selectGroup(group: CampusMapGroup) = controller.selectGroup(group)
    fun updateSearchQuery(query: String) = controller.updateSearchQuery(query)
    fun clearSearch() = controller.clearSearch()
    fun selectPoi(poi: CampusPoi?) = controller.selectPoi(poi)
    fun setRouteStart(poi: CampusPoi) = controller.setRouteStart(poi)
    fun planWalkRouteTo(target: CampusPoi, onRouteReady: (CampusWalkRoute) -> Unit = {}) =
        controller.planWalkRouteTo(target, onRouteReady)

    fun planWalkRouteToMapPoint(point: CampusMapPoint, onRouteReady: (CampusWalkRoute) -> Unit = {}) =
        controller.planWalkRouteToMapPoint(point, onRouteReady)

    fun startNavigation() = controller.startNavigation()
    fun stopNavigation() = controller.stopNavigation()
    fun setFollowingLocation(following: Boolean) = controller.setFollowingLocation(following)
    fun clearRoute() = controller.clearRoute()
    fun updateMyGpsLocation(
        lng: Double,
        lat: Double,
        accuracyMeters: Int? = null,
        silent: Boolean = false,
        onLocated: (CampusMapPoint) -> Unit = {},
    ) = controller.updateMyGpsLocation(lng, lat, accuracyMeters, silent, onLocated)

    fun setLocating(active: Boolean) = controller.setLocating(active)
    fun showToast(message: String) = controller.showToast(message)
    fun consumeToast() = controller.consumeToast()

    override fun onCleared() {
        controller.stopBusOverlayPolling()
        super.onCleared()
    }
}

open class SharedElectricityViewModel(
    dataSource: ElectricityControllerDataSource,
    formatError: (Throwable, String) -> String = { err, fallback -> err.message ?: fallback },
    autoConfigureWhenUnbound: Boolean = false,
    autoStart: Boolean = true,
) : ViewModel() {
    val controller = ElectricityController(
        scope = viewModelScope,
        dataSource = dataSource,
        formatError = formatError,
        autoConfigureWhenUnbound = autoConfigureWhenUnbound,
    )

    val state: StateFlow<ElectricityUiState> = controller.state

    init {
        if (autoStart) {
            controller.start()
        }
    }

    fun loginAndLoadCampuses() = controller.loginAndLoadCampuses()
    fun loadCampuses() = controller.loadCampuses()
    fun selectCampus(campus: ElectricityLocation) = controller.selectCampus(campus)
    fun selectBuilding(building: ElectricityLocation) = controller.selectBuilding(building)
    fun selectRoom(room: ElectricityLocation) = controller.selectRoom(room)
    fun saveAndQuery() = controller.saveAndQuery()
    fun refresh() = controller.refresh()
    fun editConfiguration() = controller.editConfiguration()
    fun dismissError() = controller.dismissError()
    fun clearConfiguration() = controller.clearConfiguration()
}

open class SharedExpressViewModel(
    protected val repository: ExpressRepository,
    messages: ExpressFeedbackMessages = ExpressFeedbackMessages.Default,
) : ViewModel() {
    protected val expressController = ExpressController(
        scope = viewModelScope,
        repository = repository,
        messages = messages,
    )

    val expressState: StateFlow<ExpressState> = expressController.expressState
    val sharedUiState: StateFlow<SharedExpressUiState> = expressController.sharedUiState

    fun selectTab(tab: ExpressFilterTab) = expressController.selectTab(tab)
    fun selectStation(station: String?) = expressController.selectStation(station)
    fun importFromSmsText(rawText: String, onDone: (Boolean) -> Unit = {}) =
        expressController.importFromSmsText(rawText, onDone)

    fun addManualParcel(
        pickupCode: String,
        station: String,
        carrier: String,
        onDone: (Boolean) -> Unit = {},
    ) = expressController.addManualParcel(pickupCode, station, carrier, onDone)

    fun updateParcel(id: String, pickupCode: String, station: String, carrier: String) =
        expressController.updateParcel(id, pickupCode, station, carrier)

    fun togglePickedUp(parcel: ExpressParcel) = expressController.togglePickedUp(parcel)
    fun markStationPickedUp(station: String) = expressController.markStationPickedUp(station)
    fun deleteParcel(id: String) = expressController.deleteParcel(id)
    fun clearPickedUp() = expressController.clearPickedUp()
    fun consumeFeedback() = expressController.consumeFeedback()
}

open class SharedCampusCardViewModel(
    protected val cardDataSource: CampusCardControllerDataSource,
    initialState: CampusCardUiState = CampusCardUiState(),
) : ViewModel() {
    protected val cardController = CampusCardController(
        scope = viewModelScope,
        dataSource = cardDataSource,
        initialState = initialState,
    )

    protected val mutableState = cardController.mutableState
    val state: StateFlow<CampusCardUiState> = cardController.state

    fun consumeToast() = cardController.consumeToast()
    fun switchTab(tab: CampusCardTab) = cardController.switchTab(tab)
    fun updateSearchQuery(query: String) = cardController.updateSearchQuery(query)
    fun clearSearch() = cardController.clearSearch()
    fun submitSearch() = cardController.submitSearch()
    fun selectTurnoverType(typeId: String?) = cardController.selectTurnoverType(typeId)
    fun shiftBillMonth(delta: Int) = cardController.shiftBillMonth(delta)
    fun toggleFilterByMonth(enabled: Boolean) = cardController.toggleFilterByMonth(enabled)
    fun setStatsYearly(yearly: Boolean) = cardController.setStatsYearly(yearly)
    fun shiftStatsPeriod(delta: Int) = cardController.shiftStatsPeriod(delta)
    fun loadStats() = cardController.loadStats()
    fun lostCard() = cardController.lostCard()
    fun openUnlostKeyboard() = cardController.openUnlostKeyboard()
    fun openCashierKeyboard(title: String, subtitle: String) = cardController.openCashierKeyboard(title, subtitle)
    fun reloadSecureKeyboard() = cardController.reloadSecureKeyboard()
    fun dismissSecureKeyboard() = cardController.dismissSecureKeyboard()
    fun onSecureKeyClick(index: Int) = cardController.onSecureKeyClick(index)
    fun onSecureKeyBackspace() = cardController.onSecureKeyBackspace()
    fun modifyPayLimit(
        accType: String,
        dayCostLimitYuan: Double,
        singleLimitYuan: Double,
        nonPwdLimitYuan: Double,
        onSuccess: () -> Unit,
    ) = cardController.modifyPayLimit(accType, dayCostLimitYuan, singleLimitYuan, nonPwdLimitYuan, onSuccess)
}
