package com.wild0408.nanxinshiguang.feature.grade.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditRepository
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class InnovationCreditViewModel(
    private val repository: InnovationCreditRepository,
    private val credentials: PortalCredentialRepository,
    campusVpnGateway: CampusVpnGateway,
) : ViewModel() {

    val state: StateFlow<InnovationCreditState> = repository.state
    val vpnState: StateFlow<CampusVpnGateway.State> = campusVpnGateway.stateFlow

    init {
        viewModelScope.launch {
            credentials.load()
            credentials.state.collect { binding ->
                val bundle = (binding as? PortalBindingState.Bound)?.bundle
                val studentId = bundle?.studentId ?: bundle?.userId
                repository.initialize(studentId, legacyStudentId = bundle?.userId)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            repository.refresh()
        }
    }
}
