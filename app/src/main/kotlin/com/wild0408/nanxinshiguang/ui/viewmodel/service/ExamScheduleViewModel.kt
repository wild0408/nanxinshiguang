package com.wild0408.nanxinshiguang.ui.viewmodel.service

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.data.repository.ExamScheduleRepository
import com.wild0408.nanxinshiguang.data.repository.ExamScheduleState
import com.wild0408.nanxinshiguang.data.repository.PortalBindingState
import com.wild0408.nanxinshiguang.data.repository.PortalCredentialRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class ExamScheduleViewModel(
    private val repository: ExamScheduleRepository,
    private val credentials: PortalCredentialRepository,
) : ViewModel() {

    val state: StateFlow<ExamScheduleState> = repository.state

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
