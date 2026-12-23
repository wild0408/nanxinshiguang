package com.wild0408.nanxinshiguang.feature.booking.data

import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalLoginOutcome
import com.wild0408.nanxinshiguang.feature.portal.data.MultiplatformPortalService
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.builtins.serializer

fun MultiplatformRuntime.createBookingRepository(): CampusBookingRepository {
    val client = CampusBookingClient { force ->
        val service = MultiplatformPortalService.BOOKING
        val login = if (force) portalSession.verifyCredential(service) else portalSession.ensureLoggedIn(service)
        when (login) {
            is KtorPortalLoginOutcome.Success -> BookingResult.Success(login.landingUrl)
            is KtorPortalLoginOutcome.CredentialInvalid -> BookingResult.NotLoggedIn(login.message)
            is KtorPortalLoginOutcome.MultiFactorRequired -> BookingResult.NotLoggedIn(login.message)
            is KtorPortalLoginOutcome.NetworkError -> BookingResult.NetworkError("统一门户网络连接失败")
            is KtorPortalLoginOutcome.Error -> BookingResult.Error(login.message)
        }
    }
    val preferences = object : BookingViewPreferences {
        private val store = JsonFileStore(filesDir / "booking_view_mode.json", String.serializer())

        override fun observePreferredViewMode() = flow {
            val saved = store.readOrNull()
            emit(VenueViewMode.entries.firstOrNull { it.name == saved } ?: VenueViewMode.BY_TIME)
        }

        override suspend fun savePreferredViewMode(mode: VenueViewMode) = store.write(mode.name)
    }
    return CampusBookingRepository(client, portalCredentialRepository, preferences)
}
