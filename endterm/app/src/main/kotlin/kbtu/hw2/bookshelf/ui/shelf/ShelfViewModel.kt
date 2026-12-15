package kbtu.hw2.bookshelf.ui.shelf

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kbtu.hw2.bookshelf.data.BookshelfRepository
import kbtu.hw2.bookshelf.domain.ShelfEntry
import kbtu.hw2.bookshelf.domain.ShelfStatus
import kbtu.hw2.bookshelf.ui.common.EventfulViewModel
import kbtu.hw2.bookshelf.ui.common.SyncStatus
import kbtu.hw2.bookshelf.ui.components.ChartBar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class ShelfFilter(val label: String, val status: ShelfStatus?) {
    ALL("All", null),
    WANT_TO_READ("Want to read", ShelfStatus.WANT_TO_READ),
    CURRENTLY_READING("Reading", ShelfStatus.CURRENTLY_READING),
    READ("Read", ShelfStatus.READ),
}

/** Books of one shelf, shown under a header. */
data class ShelfSection(val status: ShelfStatus, val entries: List<ShelfEntry>)

data class ShelfUiState(
    /** Books after the filter, grouped by shelf in shelf order. */
    val sections: List<ShelfSection> = emptyList(),
    val filter: ShelfFilter = ShelfFilter.ALL,
    /** Number of books per shelf, ignoring the filter. */
    val counts: Map<ShelfStatus, Int> = emptyMap(),
    val chartBars: List<ChartBar> = emptyList(),
    val totalCount: Int = 0,
    val isSyncing: Boolean = false,
    val syncError: String? = null,
)

/** "All" groups the books by shelf; a single shelf gives one section. Empty shelves are left out. */
internal fun shelfSections(entries: List<ShelfEntry>, filter: ShelfFilter): List<ShelfSection> =
    ShelfStatus.entries
        .filter { filter.status == null || it == filter.status }
        .map { status -> ShelfSection(status, entries.filter { it.status == status }) }
        .filter { it.entries.isNotEmpty() }

/** Turns per-shelf counts into chart bars: height relative to the largest shelf, percent of all books. */
internal fun shelfChartBars(counts: Map<ShelfStatus, Int>): List<ChartBar> {
    val total = counts.values.sum()
    val max = counts.values.maxOrNull() ?: 0
    return ShelfStatus.entries.map { status ->
        val count = counts[status] ?: 0
        ChartBar(
            label = status.label,
            count = count,
            fraction = if (max == 0) 0f else count / max.toFloat(),
            percent = if (total == 0) 0 else count * 100 / total,
        )
    }
}

class ShelfViewModel(
    private val repository: BookshelfRepository,
    private val savedStateHandle: SavedStateHandle,
) : EventfulViewModel() {

    private val sync = MutableStateFlow(SyncStatus(isLoading = true))

    val uiState: StateFlow<ShelfUiState> = combine(
        repository.observeShelf(),
        savedStateHandle.getStateFlow(KEY_FILTER, ShelfFilter.ALL),
        sync,
    ) { entries, filter, status ->
        val counts = ShelfStatus.entries.associateWith { s -> entries.count { it.status == s } }
        ShelfUiState(
            sections = shelfSections(entries, filter),
            filter = filter,
            counts = counts,
            chartBars = shelfChartBars(counts),
            totalCount = entries.size,
            isSyncing = status.isLoading,
            syncError = status.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShelfUiState())

    init {
        syncShelf()
    }

    fun setFilter(filter: ShelfFilter) {
        savedStateHandle[KEY_FILTER] = filter
    }

    fun retry() = syncShelf(force = true)

    fun moveTo(bookId: String, status: ShelfStatus) = perform {
        repository.setShelf(bookId, status)
        when (status) {
            ShelfStatus.WANT_TO_READ -> "Moved to Want to read."
            ShelfStatus.CURRENTLY_READING -> "Started reading."
            ShelfStatus.READ -> "Marked as read."
        }
    }

    fun updateProgress(bookId: String, page: Int) = perform {
        repository.updateProgress(bookId, page)
        "Progress saved."
    }

    fun remove(bookId: String) = perform {
        repository.removeFromShelf(bookId)
        "Removed from shelf."
    }

    private fun syncShelf(force: Boolean = false) = runSync(sync, "Showing saved shelf.") {
        repository.refreshShelf(force)
    }

    private companion object {
        const val KEY_FILTER = "shelfFilter"
    }
}
