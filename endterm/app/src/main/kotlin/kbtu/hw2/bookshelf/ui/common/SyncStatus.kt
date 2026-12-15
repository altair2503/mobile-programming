package kbtu.hw2.bookshelf.ui.common

/** Loading and error state of a background sync, observed by the screens that depend on it. */
data class SyncStatus(
    val isLoading: Boolean = false,
    val error: String? = null,
)
