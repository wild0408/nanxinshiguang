package com.wild0408.nanxinshiguang.feature.library.ui

import com.wild0408.nanxinshiguang.feature.library.data.LibraryBookDetail
import com.wild0408.nanxinshiguang.feature.library.data.LibraryBookSummary
import com.wild0408.nanxinshiguang.feature.library.data.LibraryHolding
import com.wild0408.nanxinshiguang.feature.library.data.LibraryLoanItem
import com.wild0408.nanxinshiguang.feature.library.data.LibraryPage
import com.wild0408.nanxinshiguang.feature.library.data.LibrarySearchField
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LibraryLoansOutcome {
    data class Success(val page: LibraryPage<LibraryLoanItem>) : LibraryLoansOutcome
    data class NotLoggedIn(val message: String? = null) : LibraryLoansOutcome
    data class Error(val message: String) : LibraryLoansOutcome
}

interface LibraryControllerDataSource {
    fun isLoansLoggedIn(): Boolean
    suspend fun search(
        keyword: String,
        field: LibrarySearchField,
        page: Int,
    ): Result<LibraryPage<LibraryBookSummary>>

    suspend fun fetchLoans(page: Int): LibraryLoansOutcome
    suspend fun fetchBookDetail(bibId: String): Result<LibraryBookDetail>
    suspend fun fetchHoldings(bibId: String): Result<List<LibraryHolding>>
    suspend fun fetchCover(bibId: String, isbns: List<String>): ByteArray?
    suspend fun fetchCoversBatch(items: List<Pair<String, String>>): Map<String, ByteArray> = emptyMap()
}

class LibraryController(
    private val scope: CoroutineScope,
    private val dataSource: LibraryControllerDataSource,
    initialLoansNotLoggedIn: Boolean = false,
    private val formatError: (Throwable?, String) -> String = { err, fallback -> err?.message ?: fallback },
) {
    private val _uiState = MutableStateFlow(LibraryUiState(loansNotLoggedIn = initialLoansNotLoggedIn))
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var submittedQuery: Pair<String, LibrarySearchField> = "" to LibrarySearchField.TITLE
    private var searchJob: Job? = null
    private var coverBatchJob: Job? = null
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
        if (_uiState.value.field == field) return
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
        submittedQuery = keyword to state.field
        searchJob?.cancel()
        searchJob = scope.launch {
            _uiState.update {
                it.copy(
                    hasSearched = true,
                    searching = true,
                    loadingMoreSearch = false,
                    searchError = null,
                    searchPage = 1,
                )
            }
            dataSource.search(keyword = keyword, field = state.field, page = 1)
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
                    prefetchCovers(page.items)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            searching = false,
                            searchError = formatError(err, "馆藏检索失败，请稍后重试"),
                        )
                    }
                }
        }
    }

    fun loadMoreSearch() {
        val state = _uiState.value
        if (state.searching || state.loadingMoreSearch || state.searchResults.size >= state.searchTotal) return
        val (keyword, field) = submittedQuery.let { (k, f) ->
            if (k.isNotBlank()) k to f else state.query.trim() to state.field
        }
        if (keyword.isEmpty()) return
        val nextPage = state.searchPage + 1
        searchJob?.cancel()
        searchJob = scope.launch {
            _uiState.update { it.copy(loadingMoreSearch = true, searchError = null) }
            dataSource.search(keyword = keyword, field = field, page = nextPage)
                .onSuccess { page ->
                    _uiState.update {
                        it.copy(
                            loadingMoreSearch = false,
                            searchResults = (it.searchResults + page.items).distinctBy { b ->
                                b.bibId.ifBlank { b.title + b.callNumber }
                            },
                            searchTotal = page.total,
                            searchPage = nextPage,
                        )
                    }
                    prefetchCovers(page.items)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            loadingMoreSearch = false,
                            searchError = formatError(err, "加载更多结果失败"),
                        )
                    }
                }
        }
    }

    fun refreshLoans() {
        if (!dataSource.isLoansLoggedIn()) {
            _uiState.update {
                it.copy(
                    loadingLoans = false,
                    loadingMoreLoans = false,
                    loansNotLoggedIn = true,
                    loansError = null,
                )
            }
            return
        }
        loansJob?.cancel()
        loansJob = scope.launch {
            loansLoadedOnce = true
            _uiState.update {
                it.copy(
                    loadingLoans = true,
                    loadingMoreLoans = false,
                    loansNotLoggedIn = false,
                    loansError = null,
                )
            }
            when (val res = dataSource.fetchLoans(page = 1)) {
                is LibraryLoansOutcome.Success -> _uiState.update {
                    it.copy(
                        loadingLoans = false,
                        loans = res.page.items,
                        loansTotal = res.page.total,
                        loansPage = 1,
                    )
                }
                is LibraryLoansOutcome.NotLoggedIn -> _uiState.update {
                    it.copy(
                        loadingLoans = false,
                        loansNotLoggedIn = true,
                        loansError = res.message,
                    )
                }
                is LibraryLoansOutcome.Error -> _uiState.update {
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
        loansJob = scope.launch {
            _uiState.update { it.copy(loadingMoreLoans = true, loansError = null) }
            when (val res = dataSource.fetchLoans(page = nextPage)) {
                is LibraryLoansOutcome.Success -> _uiState.update {
                    it.copy(
                        loadingMoreLoans = false,
                        loans = it.loans + res.page.items,
                        loansTotal = res.page.total,
                        loansPage = nextPage,
                    )
                }
                is LibraryLoansOutcome.NotLoggedIn -> _uiState.update {
                    it.copy(
                        loadingMoreLoans = false,
                        loansNotLoggedIn = true,
                        loansError = res.message,
                    )
                }
                is LibraryLoansOutcome.Error -> _uiState.update {
                    it.copy(loadingMoreLoans = false, loansError = res.message)
                }
            }
        }
    }

    private fun prefetchCovers(items: List<LibraryBookSummary>) {
        val pending = items
            .filter { it.bibId.isNotBlank() && it.isbn.isNotBlank() && it.bibId !in _uiState.value.coverCache }
            .map { it.bibId to it.isbn }
        if (pending.isEmpty()) return
        coverBatchJob?.cancel()
        coverBatchJob = scope.launch {
            val fetched = dataSource.fetchCoversBatch(pending)
            if (fetched.isNotEmpty()) {
                _uiState.update { state ->
                    state.copy(coverCache = state.coverCache + fetched)
                }
            }
        }
    }

    fun openBookDetail(bibId: String, title: String) {
        if (bibId.isBlank()) return
        detailJob?.cancel()
        val cachedCover = _uiState.value.coverCache[bibId]
        _uiState.update {
            it.copy(
                detailSheet = LibraryDetailSheetState(
                    bibId = bibId,
                    fallbackTitle = title,
                    loading = true,
                    coverBytes = cachedCover,
                ),
            )
        }
        detailJob = scope.launch {
            val detailDeferred = async { dataSource.fetchBookDetail(bibId) }
            val holdingsDeferred = async { dataSource.fetchHoldings(bibId) }
            val detailRes = detailDeferred.await()
            val holdingsRes = holdingsDeferred.await()
            val errorMsg = when {
                detailRes.isFailure && holdingsRes.isFailure ->
                    formatError(detailRes.exceptionOrNull(), "书目详情与馆藏加载失败")
                else -> null
            }
            val detail = detailRes.getOrNull()
            val existingCover = _uiState.value.coverCache[bibId]
            val coverIsbns = if (existingCover == null) detail?.isbns?.takeIf { it.isNotEmpty() } else null
            _uiState.update { state ->
                val sheet = state.detailSheet ?: return@update state
                if (sheet.bibId != bibId) return@update state
                state.copy(
                    detailSheet = sheet.copy(
                        loading = false,
                        detail = detail,
                        coverBytes = existingCover ?: sheet.coverBytes,
                        loadingCover = coverIsbns != null,
                        holdings = holdingsRes.getOrNull().orEmpty(),
                        error = errorMsg,
                    ),
                )
            }
            if (coverIsbns != null) {
                val cover = dataSource.fetchCover(bibId, coverIsbns)
                _uiState.update { state ->
                    val nextCache = if (cover != null) state.coverCache + (bibId to cover) else state.coverCache
                    val sheet = state.detailSheet
                    if (sheet == null || sheet.bibId != bibId) {
                        state.copy(coverCache = nextCache)
                    } else {
                        state.copy(
                            coverCache = nextCache,
                            detailSheet = sheet.copy(
                                coverBytes = cover,
                                loadingCover = false,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun dismissBookDetail() {
        detailJob?.cancel()
        _uiState.update { it.copy(detailSheet = null) }
    }
}
