package kbtu.hw2.bookshelf.ui.browse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kbtu.hw2.bookshelf.data.BookshelfRepository
import kbtu.hw2.bookshelf.domain.Book
import kbtu.hw2.bookshelf.domain.ShelfStatus
import kbtu.hw2.bookshelf.domain.readShareOf
import kbtu.hw2.bookshelf.ui.common.EventfulViewModel
import kbtu.hw2.bookshelf.ui.common.SyncStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class BrowseUiState(
    /** Books after search and genre filter. */
    val books: List<Book> = emptyList(),
    /** Shelf status of each book the signed-in user has shelved. Empty for guests. */
    val shelfStatuses: Map<String, ShelfStatus> = emptyMap(),
    /** Share of the signed-in user's shelf marked READ, from 0.0 to 1.0. */
    val readFraction: Float = 0f,
    val genres: Set<String> = emptySet(),
    val query: String = "",
    val selectedGenre: String? = null,
    val bookCount: Int = 0,
    /** True only when the whole catalog is empty (not when a filter hides everything). */
    val isCatalogEmpty: Boolean = false,
    val isSyncing: Boolean = false,
    val syncError: String? = null,
)

class BrowseViewModel(
    private val repository: BookshelfRepository,
    private val savedStateHandle: SavedStateHandle,
) : EventfulViewModel() {

    /** Starts as loading, so the first frame shows a spinner instead of "No books yet". */
    private val sync = MutableStateFlow(SyncStatus(isLoading = true))

    val uiState: StateFlow<BrowseUiState> = combine(
        repository.observeBooks(),
        repository.observeShelf(),
        savedStateHandle.getStateFlow(KEY_QUERY, ""),
        savedStateHandle.getStateFlow<String?>(KEY_GENRE, null),
        sync,
    ) { books, shelf, query, genre, status ->
        BrowseUiState(
            books = books.filter { matches(it, query, genre) },
            shelfStatuses = shelf.associate { it.bookId to it.status },
            readFraction = readShareOf(shelf),
            genres = books.flatMap { it.genres }.toSet(),
            query = query,
            selectedGenre = genre,
            bookCount = books.size,
            isCatalogEmpty = books.isEmpty(),
            isSyncing = status.isLoading,
            syncError = status.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BrowseUiState())

    init {
        syncCatalog()
    }

    /** Called by the retry button. Ignores the cache freshness window. */
    fun retryCatalog() {
        syncCatalog(force = true)
    }

    fun onQueryChange(query: String) {
        savedStateHandle[KEY_QUERY] = query
    }

    fun onGenreClick(genre: String) {
        val current = savedStateHandle.get<String>(KEY_GENRE)
        savedStateHandle[KEY_GENRE] = if (current == genre) null else genre
    }

    fun onAllGenresClick() {
        savedStateHandle[KEY_GENRE] = null
    }

    private fun syncCatalog(force: Boolean = false) = runSync(sync, "Showing saved books.") {
        repository.refreshCatalog(force)
        repository.refreshShelf()
    }

    private fun matches(book: Book, query: String, genre: String?): Boolean {
        val matchesQuery = query.isBlank() ||
            book.title.contains(query, ignoreCase = true) ||
            book.author.contains(query, ignoreCase = true)
        val matchesGenre = genre == null || book.genres.any { it.equals(genre, ignoreCase = true) }
        return matchesQuery && matchesGenre
    }

    private companion object {
        const val KEY_QUERY = "query"
        const val KEY_GENRE = "genre"
    }
}
