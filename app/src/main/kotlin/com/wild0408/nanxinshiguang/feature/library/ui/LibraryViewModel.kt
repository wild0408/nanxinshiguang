package com.wild0408.nanxinshiguang.feature.library.ui

import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.core.ui.viewmodel.SharedLibraryViewModel
import com.wild0408.nanxinshiguang.feature.library.data.KtorLibraryClient
import com.wild0408.nanxinshiguang.feature.library.data.LibrarySearchField
import com.wild0408.nanxinshiguang.feature.portal.data.LibraryLoansResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import kotlinx.coroutines.flow.StateFlow
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class LibraryViewModel(
    session: PortalSession,
    credentials: PortalCredentialRepository,
    publicClient: KtorLibraryClient,
    campusVpnGateway: CampusVpnGateway,
) : SharedLibraryViewModel(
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
        override suspend fun fetchCoversBatch(items: List<Pair<String, String>>) = publicClient.fetchCoversBatch(items)
    },
) {
    val vpnState: StateFlow<CampusVpnGateway.State> = campusVpnGateway.stateFlow
}
