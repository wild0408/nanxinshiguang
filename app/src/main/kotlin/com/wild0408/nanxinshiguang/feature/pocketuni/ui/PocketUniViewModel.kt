package com.wild0408.nanxinshiguang.feature.pocketuni.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class PocketUniViewModel(
    repository: PocketUniRepository,
    portalRepository: PortalCredentialRepository,
) : ViewModel() {
    val controller = PocketUniController(viewModelScope, repository, portalRepository)
}
