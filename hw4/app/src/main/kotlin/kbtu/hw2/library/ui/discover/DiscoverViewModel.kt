package kbtu.hw2.library.ui.discover

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kbtu.hw2.library.data.LibraryRepository
import kbtu.hw2.library.domain.Book
import kbtu.hw2.library.ui.common.EventfulViewModel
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
import retrofit2.HttpException
import java.io.IOException

class DiscoverViewModel(
    private val repository: LibraryRepository,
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
            } catch (e: IOException) {
                DiscoverResult.Error("No internet connection. Check your network and try again.")
            } catch (e: HttpException) {
                DiscoverResult.Error("Server error (${e.code()}). Please try again later.")
            } catch (e: Exception) {
                DiscoverResult.Error("Something went wrong: ${e.message ?: "unknown error"}")
            }
        }
    }

    private companion object {
        const val KEY_QUERY = "discover_query"
        const val DEFAULT_QUERY = "kotlin"
        const val DEBOUNCE_MS = 500L
    }
}
