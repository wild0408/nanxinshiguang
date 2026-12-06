package com.wild0408.nanxinshiguang.feature.library.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.library.data.LibraryBookDetail
import com.wild0408.nanxinshiguang.feature.library.data.LibraryBookSummary
import com.wild0408.nanxinshiguang.feature.library.data.LibraryHolding
import com.wild0408.nanxinshiguang.feature.library.data.LibraryLoanItem
import com.wild0408.nanxinshiguang.feature.library.data.LibrarySearchField
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.portal.data.LibraryLoansResult
import com.wild0408.nanxinshiguang.feature.library.data.LibraryPublicClient
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

enum class LibraryTab(val label: String) {
    SEARCH("馆藏检索"),
    LOANS("我的借阅"),
}

@Immutable
data class LibraryDetailSheetState(
    val bibId: String,
    val fallbackTitle: String,
    val loading: Boolean = true,
    val detail: LibraryBookDetail? = null,
    val coverBytes: ByteArray? = null,
    val loadingCover: Boolean = false,
    val holdings: List<LibraryHolding> = emptyList(),
    val error: String? = null,
)

@Immutable
data class LibraryUiState(
    val activeTab: LibraryTab = LibraryTab.SEARCH,
    val query: String = "",
    val field: LibrarySearchField = LibrarySearchField.KEYWORD,
    val hasSearched: Boolean = false,
    val searching: Boolean = false,
    val loadingMoreSearch: Boolean = false,
    val searchResults: List<LibraryBookSummary> = emptyList(),
    val searchTotal: Int = 0,
    val searchPage: Int = 1,
    val searchError: String? = null,
    val loadingLoans: Boolean = false,
    val loadingMoreLoans: Boolean = false,
    val loans: List<LibraryLoanItem> = emptyList(),
    val loansTotal: Int = 0,
    val loansPage: Int = 1,
    val loansNotLoggedIn: Boolean = false,
    val loansError: String? = null,
    val detailSheet: LibraryDetailSheetState? = null,
)

@KoinViewModel
class LibraryViewModel(
    private val session: PortalSession,
    private val credentials: PortalCredentialRepository,
    private val publicClient: LibraryPublicClient,
    campusVpnGateway: CampusVpnGateway,
) : ViewModel() {
    val vpnState: StateFlow<CampusVpnGateway.State> = campusVpnGateway.stateFlow

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var loansJob: Job? = null
    private var detailJob: Job? = null
    private var loansLoadedOnce = false

    fun selectTab(tab: LibraryTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == LibraryTab.LOANS && !loansLoadedOnce) {
            refreshLoans()
        }
    }

    fun updateQuery(value: String) {
        _uiState.update { it.copy(query = value) }
    }

    fun selectField(field: LibrarySearchField) {
        _uiState.update { it.copy(field = field) }
        if (_uiState.value.hasSearched && _uiState.value.query.isNotBlank()) {
            submitSearch()
        }
    }

    fun submitSearch() {
        val state = _uiState.value
        val keyword = state.query.trim()
        if (keyword.isEmpty()) {
            _uiState.update { it.copy(searchError = "请输入书名、作者或 ISBN 关键词") }
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    hasSearched = true,
                    searching = true,
                    loadingMoreSearch = false,
                    searchError = null,
                    searchPage = 1,
                )
            }
            publicClient.search(keyword = keyword, field = state.field, page = 1)
                .onSuccess { page ->
                    _uiState.update {
                        it.copy(
                            searching = false,
                            searchResults = page.items,
                            searchTotal = page.total,
                            searchPage = 1,
                            searchError = null,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            searching = false,
                            searchError = err.message ?: "馆藏检索失败，请稍后重试",
                        )
                    }
                }
        }
    }

    fun loadMoreSearch() {
        val state = _uiState.value
        if (state.searching || state.loadingMoreSearch || state.searchResults.size >= state.searchTotal) return
        val nextPage = state.searchPage + 1
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(loadingMoreSearch = true, searchError = null) }
            publicClient.search(keyword = state.query.trim(), field = state.field, page = nextPage)
                .onSuccess { page ->
                    _uiState.update {
                        it.copy(
                            loadingMoreSearch = false,
                            searchResults = (it.searchResults + page.items).distinctBy { b -> b.bibId.ifBlank { b.title + b.callNumber } },
                            searchTotal = page.total,
                            searchPage = nextPage,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            loadingMoreSearch = false,
                            searchError = err.message ?: "加载更多结果失败",
                        )
                    }
                }
        }
    }

    fun refreshLoans() {
        if (credentials.state.value !is PortalBindingState.Bound) {
            _uiState.update {
                it.copy(
                    loadingLoans = false,
                    loansNotLoggedIn = true,
                    loansError = null,
                )
            }
            return
        }
        loansJob?.cancel()
        loansJob = viewModelScope.launch {
            loansLoadedOnce = true
            _uiState.update {
                it.copy(
                    loadingLoans = true,
                    loadingMoreLoans = false,
                    loansNotLoggedIn = false,
                    loansError = null,
                )
            }
            when (val res = session.fetchLibraryLoans(page = 1)) {
                is LibraryLoansResult.Success -> _uiState.update {
                    it.copy(
                        loadingLoans = false,
                        loans = res.page.items,
                        loansTotal = res.page.total,
                        loansPage = 1,
                    )
                }
                is LibraryLoansResult.NotLoggedIn -> _uiState.update {
                    it.copy(
                        loadingLoans = false,
                        loansNotLoggedIn = true,
                        loansError = res.message,
                    )
                }
                is LibraryLoansResult.NetworkError -> _uiState.update {
                    it.copy(loadingLoans = false, loansError = res.message)
                }
                is LibraryLoansResult.Error -> _uiState.update {
                    it.copy(loadingLoans = false, loansError = res.message)
                }
            }
        }
    }

    fun loadMoreLoans() {
        val state = _uiState.value
        if (state.loadingLoans || state.loadingMoreLoans || state.loans.size >= state.loansTotal) return
        val nextPage = state.loansPage + 1
        loansJob?.cancel()
        loansJob = viewModelScope.launch {
            _uiState.update { it.copy(loadingMoreLoans = true, loansError = null) }
            when (val res = session.fetchLibraryLoans(page = nextPage)) {
                is LibraryLoansResult.Success -> _uiState.update {
                    it.copy(
                        loadingMoreLoans = false,
                        loans = it.loans + res.page.items,
                        loansTotal = res.page.total,
                        loansPage = nextPage,
                    )
                }
                is LibraryLoansResult.NotLoggedIn -> _uiState.update {
                    it.copy(loadingMoreLoans = false, loansNotLoggedIn = true, loansError = res.message)
                }
                is LibraryLoansResult.NetworkError -> _uiState.update {
                    it.copy(loadingMoreLoans = false, loansError = res.message)
                }
                is LibraryLoansResult.Error -> _uiState.update {
                    it.copy(loadingMoreLoans = false, loansError = res.message)
                }
            }
        }
    }

    fun openBookDetail(bibId: String, title: String) {
        if (bibId.isBlank()) return
        detailJob?.cancel()
        _uiState.update {
            it.copy(
                detailSheet = LibraryDetailSheetState(
                    bibId = bibId,
                    fallbackTitle = title,
                    loading = true,
                ),
            )
        }
        detailJob = viewModelScope.launch {
            val detailDeferred = async { publicClient.fetchBookDetail(bibId) }
            val holdingsDeferred = async { publicClient.fetchHoldings(bibId) }
            val detailRes = detailDeferred.await()
            val holdingsRes = holdingsDeferred.await()
            val errorMsg = when {
                detailRes.isFailure && holdingsRes.isFailure ->
                    detailRes.exceptionOrNull()?.message ?: "书目详情与馆藏加载失败"
                else -> null
            }
            val detail = detailRes.getOrNull()
            val hasIsbns = !detail?.isbns.isNullOrEmpty()
            _uiState.update { state ->
                val sheet = state.detailSheet ?: return@update state
                if (sheet.bibId != bibId) return@update state
                state.copy(
                    detailSheet = sheet.copy(
                        loading = false,
                        detail = detail,
                        loadingCover = hasIsbns,
                        holdings = holdingsRes.getOrNull().orEmpty(),
                        error = errorMsg,
                    ),
                )
            }
            if (detail != null && detail.isbns.isNotEmpty()) {
                val cover = publicClient.fetchCover(bibId, detail.isbns)
                _uiState.update { state ->
                    val sheet = state.detailSheet ?: return@update state
                    if (sheet.bibId != bibId) return@update state
                    state.copy(
                        detailSheet = sheet.copy(
                            coverBytes = cover,
                            loadingCover = false,
                        ),
                    )
                }
            }
        }
    }

    fun dismissBookDetail() {
        detailJob?.cancel()
        _uiState.update { it.copy(detailSheet = null) }
    }
}
