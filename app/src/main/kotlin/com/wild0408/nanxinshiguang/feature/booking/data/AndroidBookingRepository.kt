package com.wild0408.nanxinshiguang.feature.booking.data

import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalLoginResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalService
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession

internal fun createAndroidBookingRepository(
    portalSession: PortalSession,
    credentials: PortalCredentialRepository,
    preferences: CampusBookingPreferences,
): CampusBookingRepository {
    val client = CampusBookingClient { force ->
        val service = PortalService.BOOKING
        val login = if (force) portalSession.verifyCredential(service) else portalSession.ensureLoggedIn(service)
        when (login) {
            is PortalLoginResult.Success -> BookingResult.Success(login.landingUrl)
            is PortalLoginResult.CredentialInvalid -> BookingResult.NotLoggedIn(login.message)
            is PortalLoginResult.MultiFactorRequired -> BookingResult.NotLoggedIn("请前往统一门户完成新设备验证")
            is PortalLoginResult.NetworkError -> BookingResult.NetworkError(login.message)
            is PortalLoginResult.LoginError -> BookingResult.Error(login.message)
        }
    }
    return CampusBookingRepository(client, credentials, preferences)
}
