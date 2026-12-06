package com.wild0408.nanxinshiguang.feature.grade.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.grade.data.latestGradeSemester
import com.wild0408.nanxinshiguang.feature.grade.data.orderedGradeSemesters
import com.wild0408.nanxinshiguang.feature.grade.data.summarizeGradeRecords
import com.wild0408.nanxinshiguang.feature.portal.data.GradeQueryResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.feature.grade.data.GradeRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@Immutable
data class GradeSyncUiState(
    val loading: Boolean = false,
    val errorMessage: String? = null,
)

@KoinViewModel
class GradeSyncViewModel(
    private val repository: GradeRepository,
    private val credentials: PortalCredentialRepository,
    private val session: PortalSession,
) : ViewModel() {
    private val _uiState = MutableStateFlow(GradeSyncUiState())
    val uiState: StateFlow<GradeSyncUiState> = _uiState.asStateFlow()

    /** 以 Room 持久化仓库为唯一真相源，实时派生学期汇总与课程列表。 */
    val gradeCenterState: StateFlow<GradeCenterUiState> = repository.observeAll()
        .map { savedRecords ->
            if (savedRecords.isEmpty()) {
                GradeCenterUiState()
            } else {
                val ordered = orderedGradeSemesters(savedRecords.map { it.semester })
                val summaries = ordered.associateWith { sem ->
                    summarizeGradeRecords(savedRecords, sem)
                }
                GradeCenterUiState(
                    semesters = ordered,
                    selectedSemester = latestGradeSemester(ordered),
                    summary = ordered.firstOrNull()?.let { summaries[it] },
                    records = savedRecords,
                    semesterSummaries = summaries,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GradeCenterUiState())

    fun refresh() {
        if (_uiState.value.loading) return
        viewModelScope.launch {
            _uiState.value = GradeSyncUiState(loading = true)
            try {
                credentials.load()
                if (credentials.state.value !is PortalBindingState.Bound) {
                    _uiState.value = GradeSyncUiState(errorMessage = "请先绑定统一门户")
                    return@launch
                }
                when (val result = session.fetchGrades()) {
                    is GradeQueryResult.Success -> {
                        repository.replaceAll(result.records)
                        _uiState.value = GradeSyncUiState()
                    }
                    is GradeQueryResult.NotLoggedIn -> {
                        _uiState.value = GradeSyncUiState(errorMessage = result.message)
                    }
                    is GradeQueryResult.NetworkError -> {
                        _uiState.value = GradeSyncUiState(errorMessage = result.message)
                    }
                    is GradeQueryResult.Error -> {
                        _uiState.value = GradeSyncUiState(errorMessage = result.message)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = GradeSyncUiState(errorMessage = "成绩保存失败，请重试")
            } finally {
                if (_uiState.value.loading) {
                    _uiState.value = _uiState.value.copy(loading = false)
                }
            }
        }
    }
}
