package com.wild0408.nanxinshiguang.feature.library.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.library.data.LibraryPublicClient
import com.wild0408.nanxinshiguang.feature.library.data.LibrarySearchField
import com.wild0408.nanxinshiguang.feature.portal.data.LibraryLoansResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import kotlinx.coroutines.flow.StateFlow
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class LibraryViewModel(
    private val session: PortalSession,
    private val credentials: PortalCredentialRepository,
    private val publicClient: LibraryPublicClient,
    campusVpnGateway: CampusVpnGateway,
) : ViewModel() {
    val vpnState: StateFlow<CampusVpnGateway.State> = campusVpnGateway.stateFlow

    private val controller = LibraryController(
        scope = viewModelScope,
        dataSource = object : LibraryControllerDataSource {
            override fun isLoansLoggedIn(): Boolean = credentials.state.value is PortalBindingState.Bound

            override suspend fun search(keyword: String, field: LibrarySearchField, page: Int) =
                publicClient.search(keyword = keyword, field = field, page = page)

            override suspend fun fetchLoans(page: Int): LibraryLoansOutcome =
                when (val res = session.fetchLibraryLoans(page = page)) {
                    is LibraryLoansResult.Success -> LibraryLoansOutcome.Success(res.page)
                    is LibraryLoansResult.NotLoggedIn -> LibraryLoansOutcome.NotLoggedIn(res.message)
                    is LibraryLoansResult.NetworkError -> LibraryLoansOutcome.Error(res.message)
                    is LibraryLoansResult.Error -> LibraryLoansOutcome.Error(res.message)
                }

            override suspend fun fetchBookDetail(bibId: String) = publicClient.fetchBookDetail(bibId)
            override suspend fun fetchHoldings(bibId: String) = publicClient.fetchHoldings(bibId)
            override suspend fun fetchCover(bibId: String, isbns: List<String>) = publicClient.fetchCover(bibId, isbns)
        },
    )

    val uiState: StateFlow<LibraryUiState> = controller.uiState

    fun selectTab(tab: LibraryTab) = controller.selectTab(tab)
    fun updateQuery(value: String) = controller.updateQuery(value)
    fun selectField(field: LibrarySearchField) = controller.selectField(field)
    fun submitSearch() = controller.submitSearch()
    fun loadMoreSearch() = controller.loadMoreSearch()
    fun refreshLoans() = controller.refreshLoans()
    fun loadMoreLoans() = controller.loadMoreLoans()
    fun openBookDetail(bibId: String, title: String) = controller.openBookDetail(bibId, title)
    fun dismissBookDetail() = controller.dismissBookDetail()
}
