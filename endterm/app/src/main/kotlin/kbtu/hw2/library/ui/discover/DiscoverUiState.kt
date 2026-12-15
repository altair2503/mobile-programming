package kbtu.hw2.library.ui.discover

import kbtu.hw2.library.domain.Book

/** State of the remote request: Loading -> Success | Error. */
sealed interface DiscoverResult {
    data object Loading : DiscoverResult
    data class Success(val books: List<Book>) : DiscoverResult
    data class Error(val message: String) : DiscoverResult
}

data class DiscoverUiState(
    val query: String = "",
    val result: DiscoverResult = DiscoverResult.Loading,
    /** Ids of remote books that are already in the local catalog. */
    val addedIds: Set<String> = emptySet(),
)
