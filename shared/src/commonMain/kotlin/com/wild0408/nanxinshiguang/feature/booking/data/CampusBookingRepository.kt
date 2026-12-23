package com.wild0408.nanxinshiguang.feature.booking.data

import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

interface BookingViewPreferences {
    fun observePreferredViewMode(): Flow<VenueViewMode>
    suspend fun savePreferredViewMode(mode: VenueViewMode)
}

/**
 * 校园场馆与空间预约仓库。
 */
class CampusBookingRepository(
    private val client: CampusBookingClient,
    private val credentialRepository: PortalCredentialRepository,
    private val preferences: BookingViewPreferences,
) {
    fun isPortalBound(): Boolean =
        credentialRepository.state.value is PortalBindingState.Bound

    fun close() = client.close()

    fun observePreferredViewMode(): Flow<VenueViewMode> = preferences.observePreferredViewMode()

    suspend fun savePreferredViewMode(mode: VenueViewMode) = preferences.savePreferredViewMode(mode)

    suspend fun fetchLoginUser(): BookingResult<BookingUser> {
        if (!isPortalBound()) {
            return BookingResult.NotLoggedIn("尚未绑定南信大统一门户")
        }
        return client.getLoginUser()
    }

    /**
     * 轻量并发预读单个常用场馆的今/明两天余量，用于首页快捷区徽标展示。
     */
    suspend fun fetchVenueQuickPreview(preset: BookingVenuePreset): BookingVenueAvailabilityPreview {
        if (!isPortalBound()) {
            return BookingVenueAvailabilityPreview(eventId = preset.eventId)
        }
        val datesResult = client.getVisibleDates(preset.eventId)
        val dates = (datesResult as? BookingResult.Success)?.data.orEmpty()
        if (dates.isEmpty()) {
            return BookingVenueAvailabilityPreview(
                eventId = preset.eventId,
                isClosed = datesResult is BookingResult.Success,
            )
        }
        val primaryDate = dates.first()
        val secondaryDate = dates.getOrNull(1)
        return coroutineScope {
            val primaryDeferred = async {
                fetchVenueDay(
                    eventId = preset.eventId,
                    bookWay = preset.defaultBookWay,
                    date = primaryDate,
                    presetResourceId = preset.presetResourceId,
                )
            }
            val secondaryDeferred = secondaryDate?.let { nextDate ->
                async {
                    fetchVenueDay(
                        eventId = preset.eventId,
                        bookWay = preset.defaultBookWay,
                        date = nextDate,
                        presetResourceId = preset.presetResourceId,
                    )
                }
            }

            val primaryAvailable = (primaryDeferred.await() as? BookingResult.Success)?.data?.totalAvailableCount
            val secondaryAvailable = (secondaryDeferred?.await() as? BookingResult.Success)?.data?.totalAvailableCount
            if (primaryAvailable == null || (primaryAvailable == 0 && secondaryDate != null && secondaryAvailable == null)) {
                return@coroutineScope BookingVenueAvailabilityPreview(eventId = preset.eventId)
            }
            BookingVenueAvailabilityPreview(
                eventId = preset.eventId,
                loading = false,
                primaryDate = primaryDate,
                primaryAvailable = primaryAvailable,
                secondaryDate = secondaryDate.orEmpty(),
                secondaryAvailable = secondaryAvailable ?: 0,
                isClosed = false,
            )
        }
    }

    /**
     * 拉取单个场馆的完整视图：详情 + 开放/限制规则 + 可约日期 + 目标日期的场地/时段。
     */
    suspend fun fetchVenueSnapshot(
        preset: BookingVenuePreset,
        preferredDate: String? = null,
    ): BookingResult<BookingVenueSnapshot> {
        if (!isPortalBound()) {
            return BookingResult.NotLoggedIn("尚未绑定南信大统一门户")
        }

        val detailResult = client.getEventDetail(preset.eventId, fallbackBookWay = preset.defaultBookWay)
        val detail = when (detailResult) {
            is BookingResult.Success -> detailResult.data
            is BookingResult.NotLoggedIn -> return detailResult
            is BookingResult.NetworkError -> return detailResult
            is BookingResult.Error -> return detailResult
        }

        return coroutineScope {
            val openRulesDeferred = async { client.getRules(preset.eventId, "bookOpenRule") }
            val limitRulesDeferred = async { client.getRules(preset.eventId, "limitRule") }
            val datesDeferred = async { client.getVisibleDates(preset.eventId) }

            val openRules = (openRulesDeferred.await() as? BookingResult.Success)?.data.orEmpty()
            val limitRules = (limitRulesDeferred.await() as? BookingResult.Success)?.data.orEmpty()
            val visibleDates = when (val dates = datesDeferred.await()) {
                is BookingResult.Success -> dates.data
                is BookingResult.Error -> return@coroutineScope dates
                is BookingResult.NetworkError -> return@coroutineScope dates
                is BookingResult.NotLoggedIn -> return@coroutineScope dates
            }

            val targetDate = when {
                !preferredDate.isNullOrBlank() && visibleDates.contains(preferredDate) -> preferredDate
                visibleDates.isNotEmpty() -> visibleDates.first()
                else -> null
            }

            val dayData = if (!targetDate.isNullOrBlank()) {
                when (val dayResult = fetchVenueDay(preset.eventId, detail.bookWay, targetDate, preset.presetResourceId)) {
                    is BookingResult.Success -> dayResult.data
                    is BookingResult.Error -> return@coroutineScope dayResult
                    is BookingResult.NetworkError -> return@coroutineScope dayResult
                    is BookingResult.NotLoggedIn -> return@coroutineScope dayResult
                }
            } else {
                null
            }

            BookingResult.Success(
                BookingVenueSnapshot(
                    preset = preset,
                    detail = detail,
                    rules = openRules + limitRules,
                    visibleDates = visibleDates,
                    selectedDate = targetDate,
                    dayData = dayData,
                ),
            )
        }
    }

    suspend fun fetchVenueDay(
        eventId: String,
        bookWay: Int,
        date: String,
        presetResourceId: String? = null,
    ): BookingResult<BookingDayData> {
        if (!isPortalBound()) {
            return BookingResult.NotLoggedIn("尚未绑定南信大统一门户")
        }
        return if (bookWay == 1) {
            when (val res = client.getSpaceResources(eventId = eventId, date = date)) {
                is BookingResult.Success -> {
                    val filtered = if (!presetResourceId.isNullOrBlank()) {
                        res.data.filter { it.id == presetResourceId }.ifEmpty { res.data }
                    } else {
                        res.data
                    }
                    BookingResult.Success(
                        BookingDayData(
                            date = date,
                            bookWay = 1,
                            spaceResources = filtered,
                        ),
                    )
                }
                is BookingResult.NotLoggedIn -> res
                is BookingResult.NetworkError -> res
                is BookingResult.Error -> res
            }
        } else {
            when (val res = client.getCourtSlotsByDate(eventId = eventId, date = date)) {
                is BookingResult.Success -> {
                    val filtered = if (!presetResourceId.isNullOrBlank()) {
                        res.data.filter { it.id == presetResourceId }.ifEmpty { res.data }
                    } else {
                        res.data
                    }
                    BookingResult.Success(
                        BookingDayData(
                            date = date,
                            bookWay = 2,
                            courtResources = filtered,
                        ),
                    )
                }
                is BookingResult.NotLoggedIn -> res
                is BookingResult.NetworkError -> res
                is BookingResult.Error -> res
            }
        }
    }

    suspend fun submitBooking(selection: BookingSlotSelection): BookingResult<BookingSubmitResult> {
        if (!isPortalBound()) {
            return BookingResult.NotLoggedIn("尚未绑定南信大统一门户")
        }
        return client.submitBooking(selection)
    }

    suspend fun fetchMyBookings(
        bookStatus: Int? = null,
        pageNum: Int = 1,
        pageSize: Int = 30,
    ): BookingResult<List<BookingMineItem>> {
        if (!isPortalBound()) {
            return BookingResult.NotLoggedIn("尚未绑定南信大统一门户")
        }
        return client.getMyBookings(bookStatus = bookStatus, pageNum = pageNum, pageSize = pageSize)
    }

    suspend fun fetchBookingDetail(bookMineId: String): BookingResult<BookingMineDetail> {
        if (!isPortalBound()) {
            return BookingResult.NotLoggedIn("尚未绑定南信大统一门户")
        }
        return client.getMyBookingDetail(bookMineId)
    }

    suspend fun cancelBooking(bookMineId: String): BookingResult<String> {
        if (!isPortalBound()) {
            return BookingResult.NotLoggedIn("尚未绑定南信大统一门户")
        }
        return client.cancelBooking(bookMineId)
    }
}
