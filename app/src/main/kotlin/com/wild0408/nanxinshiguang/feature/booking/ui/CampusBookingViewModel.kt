package com.wild0408.nanxinshiguang.feature.booking.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.booking.data.BookingDayPeriod
import com.wild0408.nanxinshiguang.feature.booking.data.BookingMineDetail
import com.wild0408.nanxinshiguang.feature.booking.data.BookingMineItem
import com.wild0408.nanxinshiguang.feature.booking.data.BookingResult
import com.wild0408.nanxinshiguang.feature.booking.data.BookingSlotSelection
import com.wild0408.nanxinshiguang.feature.booking.data.BookingUser
import com.wild0408.nanxinshiguang.feature.booking.data.BookingVenueAvailabilityPreview
import com.wild0408.nanxinshiguang.feature.booking.data.BookingVenuePreset
import com.wild0408.nanxinshiguang.feature.booking.data.BookingVenueSnapshot
import com.wild0408.nanxinshiguang.feature.booking.data.CampusBookingCatalog
import com.wild0408.nanxinshiguang.feature.booking.data.CampusBookingRepository
import com.wild0408.nanxinshiguang.feature.booking.data.VenueViewMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

enum class CampusBookingTab(val label: String) {
    VENUES("场馆预约"),
    MY_BOOKINGS("我的预约"),
}

enum class MyBookingFilter(val label: String) {
    ALL("全部"),
    PENDING("待使用"),
    HISTORY("已结束"),
}

@Immutable
data class BookingConfirmSheetState(
    val selection: BookingSlotSelection,
    val submitting: Boolean = false,
    val succeeded: Boolean = false,
    val error: String? = null,
)

@Immutable
data class BookingMineDetailSheetState(
    val fallbackItem: BookingMineItem,
    val loading: Boolean = true,
    val detail: BookingMineDetail? = null,
    val error: String? = null,
    val cancelling: Boolean = false,
    val confirmCancelArmed: Boolean = false,
    val cancelSucceeded: Boolean = false,
    val cancelSuccessMessage: String? = null,
)

@Immutable
data class CampusBookingUiState(
    val activeTab: CampusBookingTab = CampusBookingTab.VENUES,
    val portalBound: Boolean = true,
    val loginUser: BookingUser? = null,
    val venuePreviews: Map<String, BookingVenueAvailabilityPreview> = emptyMap(),
    val secondaryCampusExpanded: Boolean = false,
    val selectedVenue: BookingVenuePreset? = null,
    val venueLoading: Boolean = false,
    val venueDayLoading: Boolean = false,
    val venueError: String? = null,
    val venueSnapshot: BookingVenueSnapshot? = null,
    val dayAvailableCounts: Map<String, Int> = emptyMap(),
    val venueViewMode: VenueViewMode = VenueViewMode.BY_TIME,
    val selectedPeriod: BookingDayPeriod = BookingDayPeriod.ALL,
    val showUnavailableSlots: Boolean = false,
    val showRulesSheet: Boolean = false,
    val confirmSheet: BookingConfirmSheetState? = null,
    val myBookingsLoading: Boolean = false,
    val myBookingsLoaded: Boolean = false,
    val myBookingsError: String? = null,
    val myBookings: List<BookingMineItem> = emptyList(),
    val myBookingFilter: MyBookingFilter = MyBookingFilter.ALL,
    val mineDetailSheet: BookingMineDetailSheetState? = null,
) {
    val pendingBookings: List<BookingMineItem>
        get() = myBookings.filter { it.isPendingUse }

    val filteredMyBookings: List<BookingMineItem>
        get() {
            return when (myBookingFilter) {
                MyBookingFilter.ALL -> myBookings.sortedByDescending { it.isPendingUse }
                MyBookingFilter.PENDING -> myBookings.filter { it.isPendingUse }
                MyBookingFilter.HISTORY -> myBookings.filter { !it.isPendingUse }
            }
        }
}

@KoinViewModel
class CampusBookingViewModel(
    private val repository: CampusBookingRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CampusBookingUiState(
            portalBound = repository.isPortalBound(),
        ),
    )
    val uiState: StateFlow<CampusBookingUiState> = _uiState.asStateFlow()

    private var venueJob: Job? = null
    private var dayJob: Job? = null
    private var nextDayProbeJob: Job? = null
    private var myBookingsJob: Job? = null
    private var detailJob: Job? = null
    private var previewJob: Job? = null
    private var homePreloaded = false

    init {
        viewModelScope.launch {
            repository.observePreferredViewMode().collect { mode ->
                _uiState.update { it.copy(venueViewMode = mode) }
            }
        }
    }

    fun syncBindingState() {
        val bound = repository.isPortalBound()
        val wasBound = _uiState.value.portalBound
        _uiState.update { it.copy(portalBound = bound) }
        if (bound && (!wasBound || !homePreloaded)) {
            homePreloaded = true
            preloadHomeSignals()
        }
    }

    fun selectTab(tab: CampusBookingTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == CampusBookingTab.MY_BOOKINGS && !_uiState.value.myBookingsLoaded && _uiState.value.portalBound) {
            loadMyBookings()
        }
    }

    fun toggleSecondaryCampus() {
        _uiState.update { it.copy(secondaryCampusExpanded = !it.secondaryCampusExpanded) }
    }

    fun selectViewMode(mode: VenueViewMode) {
        _uiState.update { it.copy(venueViewMode = mode) }
        viewModelScope.launch {
            runCatching { repository.savePreferredViewMode(mode) }
        }
    }

    fun selectPeriod(period: BookingDayPeriod) {
        _uiState.update { it.copy(selectedPeriod = period) }
    }

    fun toggleShowUnavailableSlots() {
        _uiState.update { it.copy(showUnavailableSlots = !it.showUnavailableSlots) }
    }

    fun openRulesSheet() {
        _uiState.update { it.copy(showRulesSheet = true) }
    }

    fun dismissRulesSheet() {
        _uiState.update { it.copy(showRulesSheet = false) }
    }

    fun openVenue(preset: BookingVenuePreset) {
        if (!repository.isPortalBound()) {
            _uiState.update { it.copy(portalBound = false) }
            return
        }
        venueJob?.cancel()
        dayJob?.cancel()
        nextDayProbeJob?.cancel()
        _uiState.update {
            it.copy(
                activeTab = CampusBookingTab.VENUES,
                selectedVenue = preset,
                venueLoading = true,
                venueDayLoading = false,
                venueError = null,
                venueSnapshot = null,
                dayAvailableCounts = emptyMap(),
                selectedPeriod = BookingDayPeriod.ALL,
                showUnavailableSlots = false,
                showRulesSheet = false,
            )
        }
        venueJob = viewModelScope.launch {
            when (val res = repository.fetchVenueSnapshot(preset)) {
                is BookingResult.Success -> {
                    val snapshot = res.data
                    val initialCounts = buildMap {
                        val date = snapshot.selectedDate
                        val day = snapshot.dayData
                        if (!date.isNullOrBlank() && day != null) {
                            put(date, day.totalAvailableCount)
                        }
                    }
                    _uiState.update {
                        it.copy(
                            portalBound = true,
                            venueLoading = false,
                            venueError = null,
                            venueSnapshot = snapshot,
                            dayAvailableCounts = initialCounts,
                        )
                    }
                    // 若当日已无空余且存在下一天，静默探测次日余量以便直接展示「查看明天（余 X 场）」
                    if ((snapshot.dayData?.totalAvailableCount ?: 0) == 0 && snapshot.visibleDates.size > 1) {
                        val nextDate = snapshot.visibleDates.firstOrNull { it != snapshot.selectedDate }
                        if (!nextDate.isNullOrBlank()) {
                            probeAdditionalDateCount(snapshot, nextDate)
                        }
                    }
                }
                is BookingResult.NotLoggedIn -> {
                    _uiState.update {
                        it.copy(
                            portalBound = repository.isPortalBound(),
                            venueLoading = false,
                            venueError = res.message,
                        )
                    }
                }
                is BookingResult.NetworkError -> {
                    _uiState.update { it.copy(venueLoading = false, venueError = res.message) }
                }
                is BookingResult.Error -> {
                    _uiState.update { it.copy(venueLoading = false, venueError = res.message) }
                }
            }
        }
    }

    fun closeVenue() {
        venueJob?.cancel()
        dayJob?.cancel()
        nextDayProbeJob?.cancel()
        _uiState.update {
            it.copy(
                selectedVenue = null,
                venueLoading = false,
                venueDayLoading = false,
                venueError = null,
                venueSnapshot = null,
                dayAvailableCounts = emptyMap(),
                selectedPeriod = BookingDayPeriod.ALL,
                showUnavailableSlots = false,
                showRulesSheet = false,
            )
        }
    }

    fun selectDate(date: String) {
        val snapshot = _uiState.value.venueSnapshot ?: return
        if (snapshot.selectedDate == date && !_uiState.value.venueDayLoading) return
        dayJob?.cancel()
        _uiState.update {
            it.copy(
                venueDayLoading = true,
                venueError = null,
                venueSnapshot = snapshot.copy(selectedDate = date),
                showUnavailableSlots = false,
            )
        }
        dayJob = viewModelScope.launch {
            when (
                val res = repository.fetchVenueDay(
                    eventId = snapshot.preset.eventId,
                    bookWay = snapshot.detail.bookWay,
                    date = date,
                    presetResourceId = snapshot.preset.presetResourceId,
                )
            ) {
                is BookingResult.Success -> {
                    val day = res.data
                    _uiState.update { state ->
                        val cur = state.venueSnapshot
                        state.copy(
                            venueDayLoading = false,
                            venueError = null,
                            venueSnapshot = cur?.copy(selectedDate = date, dayData = day),
                            dayAvailableCounts = state.dayAvailableCounts + (date to day.totalAvailableCount),
                        )
                    }
                }
                is BookingResult.NotLoggedIn -> {
                    _uiState.update {
                        it.copy(
                            portalBound = repository.isPortalBound(),
                            venueDayLoading = false,
                            venueError = res.message,
                        )
                    }
                }
                is BookingResult.NetworkError -> {
                    _uiState.update { it.copy(venueDayLoading = false, venueError = res.message) }
                }
                is BookingResult.Error -> {
                    _uiState.update { it.copy(venueDayLoading = false, venueError = res.message) }
                }
            }
        }
    }

    fun openConfirmSheet(selection: BookingSlotSelection) {
        _uiState.update {
            it.copy(confirmSheet = BookingConfirmSheetState(selection = selection))
        }
    }

    fun dismissConfirmSheet() {
        if (_uiState.value.confirmSheet?.submitting == true) return
        _uiState.update { it.copy(confirmSheet = null) }
    }

    fun submitBooking() {
        val sheet = _uiState.value.confirmSheet ?: return
        if (sheet.submitting || sheet.succeeded) return
        _uiState.update {
            it.copy(confirmSheet = sheet.copy(submitting = true, error = null))
        }
        viewModelScope.launch {
            when (val res = repository.submitBooking(sheet.selection)) {
                is BookingResult.Success -> {
                    _uiState.update {
                        it.copy(
                            confirmSheet = it.confirmSheet?.copy(
                                submitting = false,
                                succeeded = true,
                                error = null,
                            ),
                        )
                    }
                    refreshVenueDaySilently()
                    loadMyBookings(silent = true)
                    refreshQuickPreviews(silent = true)
                }
                is BookingResult.NotLoggedIn -> {
                    _uiState.update {
                        it.copy(
                            portalBound = repository.isPortalBound(),
                            confirmSheet = it.confirmSheet?.copy(submitting = false, error = res.message),
                        )
                    }
                }
                is BookingResult.NetworkError -> {
                    _uiState.update {
                        it.copy(confirmSheet = it.confirmSheet?.copy(submitting = false, error = res.message))
                    }
                }
                is BookingResult.Error -> {
                    _uiState.update {
                        it.copy(confirmSheet = it.confirmSheet?.copy(submitting = false, error = res.message))
                    }
                }
            }
        }
    }

    fun selectMyBookingFilter(filter: MyBookingFilter) {
        _uiState.update { it.copy(myBookingFilter = filter) }
    }

    fun loadMyBookings(silent: Boolean = false) {
        if (!repository.isPortalBound()) {
            _uiState.update { it.copy(portalBound = false) }
            return
        }
        myBookingsJob?.cancel()
        if (!silent) {
            _uiState.update { it.copy(myBookingsLoading = true, myBookingsError = null) }
        }
        myBookingsJob = viewModelScope.launch {
            when (val res = repository.fetchMyBookings()) {
                is BookingResult.Success -> {
                    _uiState.update {
                        it.copy(
                            portalBound = true,
                            myBookingsLoading = false,
                            myBookingsLoaded = true,
                            myBookingsError = null,
                            myBookings = res.data,
                        )
                    }
                }
                is BookingResult.NotLoggedIn -> {
                    _uiState.update {
                        it.copy(
                            portalBound = repository.isPortalBound(),
                            myBookingsLoading = false,
                            myBookingsError = if (silent) it.myBookingsError else res.message,
                        )
                    }
                }
                is BookingResult.NetworkError -> {
                    _uiState.update {
                        it.copy(
                            myBookingsLoading = false,
                            myBookingsError = if (silent) it.myBookingsError else res.message,
                        )
                    }
                }
                is BookingResult.Error -> {
                    _uiState.update {
                        it.copy(
                            myBookingsLoading = false,
                            myBookingsError = if (silent) it.myBookingsError else res.message,
                        )
                    }
                }
            }
        }
    }

    fun openMineDetail(item: BookingMineItem) {
        detailJob?.cancel()
        _uiState.update {
            it.copy(
                mineDetailSheet = BookingMineDetailSheetState(
                    fallbackItem = item,
                    loading = true,
                ),
            )
        }
        detailJob = viewModelScope.launch {
            when (val res = repository.fetchBookingDetail(item.id)) {
                is BookingResult.Success -> {
                    _uiState.update { state ->
                        val sheet = state.mineDetailSheet ?: return@update state
                        state.copy(
                            mineDetailSheet = sheet.copy(
                                loading = false,
                                detail = res.data,
                                error = null,
                            ),
                        )
                    }
                }
                is BookingResult.NotLoggedIn -> {
                    _uiState.update { state ->
                        val sheet = state.mineDetailSheet ?: return@update state
                        state.copy(
                            portalBound = repository.isPortalBound(),
                            mineDetailSheet = sheet.copy(loading = false, error = res.message),
                        )
                    }
                }
                is BookingResult.NetworkError -> {
                    _uiState.update { state ->
                        val sheet = state.mineDetailSheet ?: return@update state
                        state.copy(mineDetailSheet = sheet.copy(loading = false, error = res.message))
                    }
                }
                is BookingResult.Error -> {
                    _uiState.update { state ->
                        val sheet = state.mineDetailSheet ?: return@update state
                        state.copy(mineDetailSheet = sheet.copy(loading = false, error = res.message))
                    }
                }
            }
        }
    }

    fun dismissMineDetail() {
        if (_uiState.value.mineDetailSheet?.cancelling == true) return
        detailJob?.cancel()
        _uiState.update { it.copy(mineDetailSheet = null) }
    }

    fun requestCancelBooking() {
        val sheet = _uiState.value.mineDetailSheet ?: return
        if (sheet.cancelling || sheet.cancelSucceeded) return
        if (!sheet.confirmCancelArmed) {
            _uiState.update {
                it.copy(mineDetailSheet = sheet.copy(confirmCancelArmed = true, error = null))
            }
            return
        }
        val targetId = sheet.detail?.mine?.id ?: sheet.fallbackItem.id
        _uiState.update {
            it.copy(mineDetailSheet = sheet.copy(cancelling = true, error = null))
        }
        viewModelScope.launch {
            when (val res = repository.cancelBooking(targetId)) {
                is BookingResult.Success -> {
                    _uiState.update {
                        it.copy(
                            mineDetailSheet = it.mineDetailSheet?.copy(
                                cancelling = false,
                                confirmCancelArmed = false,
                                cancelSucceeded = true,
                                cancelSuccessMessage = res.data.ifBlank { "预约已取消" },
                                error = null,
                            ),
                        )
                    }
                    loadMyBookings(silent = true)
                    refreshVenueDaySilently()
                    refreshQuickPreviews(silent = true)
                }
                is BookingResult.NotLoggedIn -> {
                    _uiState.update { state ->
                        state.copy(
                            portalBound = repository.isPortalBound(),
                            mineDetailSheet = state.mineDetailSheet?.copy(
                                cancelling = false,
                                confirmCancelArmed = false,
                                error = res.message,
                            ),
                        )
                    }
                }
                is BookingResult.NetworkError -> {
                    _uiState.update { state ->
                        state.copy(
                            mineDetailSheet = state.mineDetailSheet?.copy(
                                cancelling = false,
                                confirmCancelArmed = false,
                                error = res.message,
                            ),
                        )
                    }
                }
                is BookingResult.Error -> {
                    _uiState.update { state ->
                        state.copy(
                            mineDetailSheet = state.mineDetailSheet?.copy(
                                cancelling = false,
                                confirmCancelArmed = false,
                                error = res.message,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun refreshCurrentView() {
        val bound = repository.isPortalBound()
        _uiState.update { it.copy(portalBound = bound) }
        if (!bound) return
        val state = _uiState.value
        when (state.activeTab) {
            CampusBookingTab.MY_BOOKINGS -> loadMyBookings()
            CampusBookingTab.VENUES -> {
                val preset = state.selectedVenue
                if (preset != null) {
                    val keepDate = state.venueSnapshot?.selectedDate
                    venueJob?.cancel()
                    dayJob?.cancel()
                    nextDayProbeJob?.cancel()
                    _uiState.update { it.copy(venueLoading = true, venueError = null) }
                    venueJob = viewModelScope.launch {
                        when (val res = repository.fetchVenueSnapshot(preset, preferredDate = keepDate)) {
                            is BookingResult.Success -> {
                                val snapshot = res.data
                                val countUpdate = snapshot.selectedDate?.let { d ->
                                    snapshot.dayData?.let { mapOf(d to it.totalAvailableCount) }
                                }.orEmpty()
                                _uiState.update {
                                    it.copy(
                                        venueLoading = false,
                                        venueError = null,
                                        venueSnapshot = snapshot,
                                        dayAvailableCounts = it.dayAvailableCounts + countUpdate,
                                    )
                                }
                            }
                            is BookingResult.NotLoggedIn -> {
                                _uiState.update {
                                    it.copy(
                                        portalBound = repository.isPortalBound(),
                                        venueLoading = false,
                                        venueError = res.message,
                                    )
                                }
                            }
                            is BookingResult.NetworkError -> {
                                _uiState.update { it.copy(venueLoading = false, venueError = res.message) }
                            }
                            is BookingResult.Error -> {
                                _uiState.update { it.copy(venueLoading = false, venueError = res.message) }
                            }
                        }
                    }
                } else {
                    loadMyBookings(silent = true)
                    refreshQuickPreviews(silent = false)
                }
            }
        }
    }

    private fun preloadHomeSignals() {
        loadLoginUserSilently()
        loadMyBookings(silent = true)
        refreshQuickPreviews(silent = false)
    }

    private fun refreshQuickPreviews(silent: Boolean) {
        if (!repository.isPortalBound()) return
        val targets = CampusBookingCatalog.previewTargetVenues
        if (targets.isEmpty()) return
        previewJob?.cancel()
        if (!silent) {
            _uiState.update { state ->
                val loadingMap = state.venuePreviews.toMutableMap()
                targets.forEach { preset ->
                    loadingMap[preset.eventId] = (loadingMap[preset.eventId]
                        ?: BookingVenueAvailabilityPreview(eventId = preset.eventId))
                        .copy(loading = true)
                }
                state.copy(venuePreviews = loadingMap)
            }
        }
        previewJob = viewModelScope.launch {
            val results = targets.map { preset ->
                async { repository.fetchVenueQuickPreview(preset) }
            }.awaitAll()
            _uiState.update { state ->
                val updated = state.venuePreviews.toMutableMap()
                results.forEach { preview ->
                    updated[preview.eventId] = preview
                }
                state.copy(venuePreviews = updated)
            }
        }
    }

    private fun probeAdditionalDateCount(snapshot: BookingVenueSnapshot, targetDate: String) {
        nextDayProbeJob?.cancel()
        nextDayProbeJob = viewModelScope.launch {
            val res = repository.fetchVenueDay(
                eventId = snapshot.preset.eventId,
                bookWay = snapshot.detail.bookWay,
                date = targetDate,
                presetResourceId = snapshot.preset.presetResourceId,
            )
            if (res is BookingResult.Success) {
                _uiState.update { state ->
                    if (state.venueSnapshot?.preset?.eventId == snapshot.preset.eventId) {
                        state.copy(
                            dayAvailableCounts = state.dayAvailableCounts + (targetDate to res.data.totalAvailableCount),
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    private fun refreshVenueDaySilently() {
        val snapshot = _uiState.value.venueSnapshot ?: return
        val date = snapshot.selectedDate ?: return
        viewModelScope.launch {
            val res = repository.fetchVenueDay(
                eventId = snapshot.preset.eventId,
                bookWay = snapshot.detail.bookWay,
                date = date,
                presetResourceId = snapshot.preset.presetResourceId,
            )
            if (res is BookingResult.Success) {
                val day = res.data
                _uiState.update { state ->
                    val cur = state.venueSnapshot
                    if (cur != null && cur.preset.eventId == snapshot.preset.eventId && cur.selectedDate == date) {
                        state.copy(
                            venueSnapshot = cur.copy(dayData = day),
                            dayAvailableCounts = state.dayAvailableCounts + (date to day.totalAvailableCount),
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    private fun loadLoginUserSilently() {
        viewModelScope.launch {
            val res = repository.fetchLoginUser()
            if (res is BookingResult.Success) {
                _uiState.update { it.copy(loginUser = res.data, portalBound = true) }
            }
        }
    }
}
