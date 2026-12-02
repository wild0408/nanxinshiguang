package com.wild0408.nanxinshiguang.ui.viewmodel.service

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.data.booking.BookingMineDetail
import com.wild0408.nanxinshiguang.data.booking.BookingMineItem
import com.wild0408.nanxinshiguang.data.booking.BookingResult
import com.wild0408.nanxinshiguang.data.booking.BookingSlotSelection
import com.wild0408.nanxinshiguang.data.booking.BookingUser
import com.wild0408.nanxinshiguang.data.booking.BookingVenuePreset
import com.wild0408.nanxinshiguang.data.booking.BookingVenueSnapshot
import com.wild0408.nanxinshiguang.data.booking.CampusBookingRepository
import kotlinx.coroutines.Job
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

data class BookingConfirmSheetState(
    val selection: BookingSlotSelection,
    val submitting: Boolean = false,
    val succeeded: Boolean = false,
    val error: String? = null,
)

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

data class CampusBookingUiState(
    val activeTab: CampusBookingTab = CampusBookingTab.VENUES,
    val portalBound: Boolean = true,
    val loginUser: BookingUser? = null,
    val selectedCategoryId: String? = null,
    val selectedVenue: BookingVenuePreset? = null,
    val venueLoading: Boolean = false,
    val venueDayLoading: Boolean = false,
    val venueError: String? = null,
    val venueSnapshot: BookingVenueSnapshot? = null,
    val selectedCourtId: String? = null,
    val onlyShowAvailable: Boolean = false,
    val confirmSheet: BookingConfirmSheetState? = null,
    val myBookingsLoading: Boolean = false,
    val myBookingsLoaded: Boolean = false,
    val myBookingsError: String? = null,
    val myBookings: List<BookingMineItem> = emptyList(),
    val myBookingFilter: MyBookingFilter = MyBookingFilter.ALL,
    val mineDetailSheet: BookingMineDetailSheetState? = null,
    val feedbackBanner: String? = null,
) {
    val filteredMyBookings: List<BookingMineItem>
        get() = when (myBookingFilter) {
            MyBookingFilter.ALL -> myBookings
            MyBookingFilter.PENDING -> myBookings.filter { it.isPendingUse }
            MyBookingFilter.HISTORY -> myBookings.filter { !it.isPendingUse }
        }
}

@KoinViewModel
class CampusBookingViewModel(
    private val repository: CampusBookingRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CampusBookingUiState(portalBound = repository.isPortalBound()),
    )
    val uiState: StateFlow<CampusBookingUiState> = _uiState.asStateFlow()

    private var venueJob: Job? = null
    private var dayJob: Job? = null
    private var myBookingsJob: Job? = null
    private var detailJob: Job? = null

    fun syncBindingState() {
        val bound = repository.isPortalBound()
        val wasBound = _uiState.value.portalBound
        _uiState.update { it.copy(portalBound = bound) }
        if (bound && (!wasBound || _uiState.value.loginUser == null)) {
            loadLoginUserSilently()
        }
    }

    fun selectTab(tab: CampusBookingTab) {
        _uiState.update { it.copy(activeTab = tab, feedbackBanner = null) }
        if (tab == CampusBookingTab.MY_BOOKINGS && !_uiState.value.myBookingsLoaded && _uiState.value.portalBound) {
            loadMyBookings()
        }
    }

    fun selectCategory(categoryId: String?) {
        _uiState.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun openVenue(preset: BookingVenuePreset) {
        if (!repository.isPortalBound()) {
            _uiState.update { it.copy(portalBound = false) }
            return
        }
        venueJob?.cancel()
        dayJob?.cancel()
        _uiState.update {
            it.copy(
                activeTab = CampusBookingTab.VENUES,
                selectedVenue = preset,
                venueLoading = true,
                venueDayLoading = false,
                venueError = null,
                venueSnapshot = null,
                selectedCourtId = null,
                onlyShowAvailable = false,
                feedbackBanner = null,
            )
        }
        venueJob = viewModelScope.launch {
            when (val res = repository.fetchVenueSnapshot(preset)) {
                is BookingResult.Success -> {
                    _uiState.update {
                        it.copy(
                            portalBound = true,
                            venueLoading = false,
                            venueError = null,
                            venueSnapshot = res.data,
                        )
                    }
                    if (_uiState.value.loginUser == null) {
                        loadLoginUserSilently()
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
        _uiState.update {
            it.copy(
                selectedVenue = null,
                venueLoading = false,
                venueDayLoading = false,
                venueError = null,
                venueSnapshot = null,
                selectedCourtId = null,
                onlyShowAvailable = false,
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
                selectedCourtId = null,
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
                    _uiState.update { state ->
                        val cur = state.venueSnapshot
                        state.copy(
                            venueDayLoading = false,
                            venueError = null,
                            venueSnapshot = cur?.copy(selectedDate = date, dayData = res.data),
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

    fun selectCourtFilter(courtId: String?) {
        _uiState.update { it.copy(selectedCourtId = courtId) }
    }

    fun toggleOnlyAvailable() {
        _uiState.update { it.copy(onlyShowAvailable = !it.onlyShowAvailable) }
    }

    fun openConfirmSheet(selection: BookingSlotSelection) {
        _uiState.update {
            it.copy(
                confirmSheet = BookingConfirmSheetState(selection = selection),
                feedbackBanner = null,
            )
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
                            myBookingsError = res.message,
                        )
                    }
                }
                is BookingResult.NetworkError -> {
                    _uiState.update { it.copy(myBookingsLoading = false, myBookingsError = res.message) }
                }
                is BookingResult.Error -> {
                    _uiState.update { it.copy(myBookingsLoading = false, myBookingsError = res.message) }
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
        syncBindingState()
        val state = _uiState.value
        if (!state.portalBound) return
        when (state.activeTab) {
            CampusBookingTab.MY_BOOKINGS -> loadMyBookings()
            CampusBookingTab.VENUES -> {
                val preset = state.selectedVenue
                if (preset != null) {
                    val keepDate = state.venueSnapshot?.selectedDate
                    venueJob?.cancel()
                    dayJob?.cancel()
                    _uiState.update { it.copy(venueLoading = true, venueError = null) }
                    venueJob = viewModelScope.launch {
                        when (val res = repository.fetchVenueSnapshot(preset, preferredDate = keepDate)) {
                            is BookingResult.Success -> {
                                _uiState.update {
                                    it.copy(
                                        venueLoading = false,
                                        venueError = null,
                                        venueSnapshot = res.data,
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
                    loadLoginUserSilently()
                }
            }
        }
    }

    fun dismissFeedbackBanner() {
        _uiState.update { it.copy(feedbackBanner = null) }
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
                _uiState.update { state ->
                    val cur = state.venueSnapshot
                    if (cur != null && cur.preset.eventId == snapshot.preset.eventId && cur.selectedDate == date) {
                        state.copy(venueSnapshot = cur.copy(dayData = res.data))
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
