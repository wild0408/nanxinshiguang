package com.wild0408.nanxinshiguang.feature.library.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.library.data.LibraryBookDetail
import com.wild0408.nanxinshiguang.feature.library.data.LibraryBookSummary
import com.wild0408.nanxinshiguang.feature.library.data.LibraryHolding
import com.wild0408.nanxinshiguang.feature.library.data.LibraryLoanItem
import com.wild0408.nanxinshiguang.feature.library.data.LibrarySearchField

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
    val coverCache: Map<String, ByteArray> = emptyMap(),
    val detailSheet: LibraryDetailSheetState? = null,
)
