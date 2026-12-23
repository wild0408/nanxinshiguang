package com.wild0408.nanxinshiguang.feature.booking.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.booking.data.BookingDayPeriod
import com.wild0408.nanxinshiguang.feature.booking.data.BookingMineDetail
import com.wild0408.nanxinshiguang.feature.booking.data.BookingMineItem
import com.wild0408.nanxinshiguang.feature.booking.data.BookingSlotSelection
import com.wild0408.nanxinshiguang.feature.booking.data.BookingUser
import com.wild0408.nanxinshiguang.feature.booking.data.BookingVenueAvailabilityPreview
import com.wild0408.nanxinshiguang.feature.booking.data.BookingVenuePreset
import com.wild0408.nanxinshiguang.feature.booking.data.BookingVenueSnapshot
import com.wild0408.nanxinshiguang.feature.booking.data.VenueViewMode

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
    val catalogError: String? = null,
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

@Immutable
data class CampusBookingActions(
    val onSyncBindingState: () -> Unit = {},
    val onCloseVenue: () -> Unit = {},
    val onRefreshCurrentView: () -> Unit = {},
    val onSelectTab: (CampusBookingTab) -> Unit = {},
    val onSelectDate: (String) -> Unit = {},
    val onSelectViewMode: (VenueViewMode) -> Unit = {},
    val onSelectPeriod: (BookingDayPeriod) -> Unit = {},
    val onToggleShowUnavailableSlots: () -> Unit = {},
    val onOpenRulesSheet: () -> Unit = {},
    val onDismissRulesSheet: () -> Unit = {},
    val onOpenConfirmSheet: (BookingSlotSelection) -> Unit = {},
    val onDismissConfirmSheet: () -> Unit = {},
    val onSubmitBooking: () -> Unit = {},
    val onOpenVenue: (BookingVenuePreset) -> Unit = {},
    val onOpenMineDetail: (BookingMineItem) -> Unit = {},
    val onDismissMineDetail: () -> Unit = {},
    val onRequestCancelBooking: () -> Unit = {},
    val onToggleSecondaryCampus: () -> Unit = {},
    val onSelectMyBookingFilter: (MyBookingFilter) -> Unit = {},
    val onReloadMyBookings: () -> Unit = {},
)
