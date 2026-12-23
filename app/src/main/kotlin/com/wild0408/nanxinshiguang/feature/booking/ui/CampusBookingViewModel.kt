package com.wild0408.nanxinshiguang.feature.booking.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.booking.data.CampusBookingPreferences
import com.wild0408.nanxinshiguang.feature.booking.data.createAndroidBookingRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class CampusBookingViewModel(
    portalSession: PortalSession,
    credentials: PortalCredentialRepository,
    preferences: CampusBookingPreferences,
) : ViewModel() {
    private val repository = createAndroidBookingRepository(portalSession, credentials, preferences)
    val controller = CampusBookingController(viewModelScope, repository)

    override fun onCleared() = repository.close()
}
