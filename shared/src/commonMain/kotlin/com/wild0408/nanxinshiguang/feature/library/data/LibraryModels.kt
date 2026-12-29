package com.wild0408.nanxinshiguang.feature.library.data

enum class LibrarySearchField(
    val label: String,
    val apiField: String,
    val apiOperator: String,
) {
    KEYWORD("关键词", "all", "*"),
    TITLE("书名", "titles", "*"),
    AUTHOR("作者", "authors", "*"),
    ISBN("ISBN", "isbns", "="),
}

data class LibraryPage<T>(
    val items: List<T>,
    val total: Int,
)

data class LibraryBookSummary(
    val bibId: String,
    val title: String,
    val author: String,
    val publisher: String,
    val pubYear: String,
    val callNumber: String,
    val totalCopies: Int?,
    val availableCopies: Int?,
    val isbn: String = "",
)

data class LibraryBookDetail(
    val bibId: String,
    val title: String,
    val author: String,
    val publisher: String,
    val isbns: List<String>,
    val price: String,
    val pageCount: String?,
    val summary: String,
    val fields: Map<String, String>,
)

data class LibraryHolding(
    val libraryName: String,
    val location: String,
    val callNumber: String,
    val shelfMark: String,
    val status: String,
) {
    val isAvailable: Boolean
        get() = status.contains("可借") || status.contains("在馆") || status.contains("在架")
}

data class LibraryLoanItem(
    val bibId: String,
    val title: String,
    val author: String,
    val location: String,
    val loanDate: String,
    val dueDate: String,
    val statusCode: String,
    val statusLabel: String,
)
