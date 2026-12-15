package kbtu.hw2.bookshelf.ui.discover

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kbtu.hw2.bookshelf.data.BookshelfRepository
import kbtu.hw2.bookshelf.domain.Book
import kbtu.hw2.bookshelf.domain.RemoteException
import kbtu.hw2.bookshelf.ui.common.EventfulViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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

class DiscoverViewModel(
    private val repository: BookshelfRepository,
    private val savedStateHandle: SavedStateHandle,
) : EventfulViewModel() {

    private val result = MutableStateFlow<DiscoverResult>(DiscoverResult.Loading)
    private var loadJob: Job? = null

    val uiState: StateFlow<DiscoverUiState> = combine(
        savedStateHandle.getStateFlow(KEY_QUERY, DEFAULT_QUERY),
        result,
        repository.observeBooks().map { books -> books.map { it.id }.toSet() },
    ) { query, state, ids ->
        DiscoverUiState(query = query, result = state, addedIds = ids)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DiscoverUiState())

    init {
        load(currentQuery(), debounce = false)
    }

    fun onQueryChange(query: String) {
        savedStateHandle[KEY_QUERY] = query
        load(query, debounce = true)
    }

    fun retry() = load(currentQuery(), debounce = false)

    fun addBook(book: Book) = perform {
        if (repository.importBooks(listOf(book)) > 0) {
            "\"${book.title}\" added to catalog."
        } else {
            "\"${book.title}\" is already in the catalog."
        }
    }

    private fun currentQuery(): String = savedStateHandle.get<String>(KEY_QUERY) ?: DEFAULT_QUERY

    /** Cancels the previous request, then loads on a coroutine (debounced while typing). */
    private fun load(query: String, debounce: Boolean) {
        loadJob?.cancel()
        if (query.isBlank()) {
            result.value = DiscoverResult.Success(emptyList())
            return
        }
        loadJob = viewModelScope.launch {
            result.value = DiscoverResult.Loading
            if (debounce) delay(DEBOUNCE_MS)
            result.value = try {
                DiscoverResult.Success(repository.searchRemoteBooks(query))
            } catch (e: CancellationException) {
                throw e
            } catch (e: RemoteException) {
                DiscoverResult.Error(e.message ?: "Request failed.")
            }
        }
    }

    private companion object {
        const val KEY_QUERY = "discover_query"
        const val DEFAULT_QUERY = "kotlin"
        const val DEBOUNCE_MS = 500L
    }
}
