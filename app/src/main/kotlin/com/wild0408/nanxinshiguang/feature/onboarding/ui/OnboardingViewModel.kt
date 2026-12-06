package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.feature.onboarding.data.OnboardingBackgroundSyncer
import com.wild0408.nanxinshiguang.feature.onboarding.data.OnboardingSyncSnapshot
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

/**
 * 首次启动引导流 ViewModel：集中托管门户绑定状态与后台数据同步触发，避免 Composable 直接注入仓库。
 */
@KoinViewModel
class OnboardingViewModel(
    private val syncer: OnboardingBackgroundSyncer,
    private val credentialRepo: PortalCredentialRepository,
) : ViewModel() {

    val syncSnapshot: StateFlow<OnboardingSyncSnapshot> = syncer.snapshot
    val portalState: StateFlow<PortalBindingState> = credentialRepo.state
    val portalProfile: StateFlow<PortalUserProfile?> = credentialRepo.profile

    fun loadCredentials() {
        viewModelScope.launch {
            credentialRepo.load()
        }
    }

    fun startFullSync(forceRestart: Boolean) {
        syncer.startFullSync(forceRestart = forceRestart)
    }

    fun warmupPublicOnly() {
        syncer.warmupPublicOnly()
    }
}
