package kbtu.hw2.bookshelf.ui.detail

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kbtu.hw2.bookshelf.data.AuthRepository
import kbtu.hw2.bookshelf.data.BookshelfRepository
import kbtu.hw2.bookshelf.domain.Book
import kbtu.hw2.bookshelf.domain.BusinessRuleException
import kbtu.hw2.bookshelf.domain.ReadingPolicy
import kbtu.hw2.bookshelf.domain.Review
import kbtu.hw2.bookshelf.domain.SessionState
import kbtu.hw2.bookshelf.domain.ShelfEntry
import kbtu.hw2.bookshelf.domain.ShelfStatus
import kbtu.hw2.bookshelf.notifications.ReadingNotifications
import kbtu.hw2.bookshelf.ui.common.EventfulViewModel
import kbtu.hw2.bookshelf.ui.common.UiEvent
import kbtu.hw2.bookshelf.ui.navigation.Routes
import kbtu.hw2.bookshelf.work.ReadingTimerWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BookDetailUiState(
    val book: Book? = null,
    /** The signed-in user's shelf entry for this book, or null. */
    val shelfEntry: ShelfEntry? = null,
    val reviews: List<Review> = emptyList(),
    /** Id of the signed-in user, or null for guests. */
    val currentUserId: Long? = null,
    /** The signed-in user's review of this book, or null. */
    val myReview: Review? = null,
    val isLoading: Boolean = true,
)

class BookDetailViewModel(
    private val repository: BookshelfRepository,
    authRepository: AuthRepository,
    savedStateHandle: SavedStateHandle,
    private val appContext: Context,
) : EventfulViewModel() {

    private val bookId: String = checkNotNull(savedStateHandle.get<String>(Routes.ARG_BOOK_ID))

    private val goalInput = MutableStateFlow(ReadingPolicy.DEFAULT_GOAL_MINUTES.toString())
    /** Text of the "Set goal to read" minutes field; survives rotation with the ViewModel. */
    val goalInputText: StateFlow<String> = goalInput.asStateFlow()

    val uiState: StateFlow<BookDetailUiState> = combine(
        repository.observeBook(bookId),
        repository.observeShelfEntry(bookId),
        repository.observeReviews(bookId),
        authRepository.state,
    ) { book, entry, reviews, session ->
        val currentUserId = (session as? SessionState.SignedIn)?.session?.user?.id
        BookDetailUiState(
            book = book,
            shelfEntry = entry,
            reviews = reviews,
            currentUserId = currentUserId,
            myReview = reviews.firstOrNull { it.userId == currentUserId },
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookDetailUiState())

    init {
        viewModelScope.launch {
            try {
                repository.refreshReviews(bookId)
            } catch (e: Exception) {
                emit(UiEvent.Message("Showing saved reviews. ${e.message}"))
            }
        }
    }

    fun setShelf(status: ShelfStatus) = perform {
        repository.setShelf(bookId, status)
        when (status) {
            ShelfStatus.WANT_TO_READ -> "Added to Want to read."
            ShelfStatus.CURRENTLY_READING -> "Started reading."
            ShelfStatus.READ -> "Marked as read."
        }
    }

    fun updateProgress(page: Int) = perform {
        repository.updateProgress(bookId, page)
        "Progress saved."
    }

    fun removeFromShelf() = perform {
        repository.removeFromShelf(bookId)
        "Removed from shelf."
    }

    fun onGoalInputChange(text: String) {
        goalInput.value = text
    }

    fun scheduleReadingGoal() = perform {
        val minutes = ReadingPolicy.parseGoalMinutes(goalInput.value)
            ?: throw BusinessRuleException(GOAL_ERROR)
        val book = uiState.value.book ?: throw BusinessRuleException("Book not found.")
        ReadingTimerWorker.schedule(appContext, bookId, book.title, minutes)
        if (ReadingNotifications.canNotify(appContext)) {
            "Goal set: reminder in $minutes min."
        } else {
            "Goal set: reminder in $minutes min, but notifications are disabled."
        }
    }

    fun saveReview(rating: Int, text: String) = perform {
        if (rating !in ReadingPolicy.MIN_RATING..ReadingPolicy.MAX_RATING) {
            throw BusinessRuleException("Choose a rating from ${ReadingPolicy.MIN_RATING} to ${ReadingPolicy.MAX_RATING}.")
        }
        if (text.length > ReadingPolicy.MAX_REVIEW_LENGTH) {
            throw BusinessRuleException("A review can have at most ${ReadingPolicy.MAX_REVIEW_LENGTH} characters.")
        }
        repository.saveReview(bookId, rating, text.trim())
        "Review saved."
    }

    fun deleteReview() = perform {
        repository.deleteReview(bookId)
        "Review deleted."
    }

    fun deleteBook() = perform {
        repository.deleteBook(bookId)
        emit(UiEvent.NavigateBack)
        "Book deleted."
    }

    companion object {
        /** Shown inline under the goal field and as feedback when the minutes are invalid. */
        val GOAL_ERROR = "Enter a whole number of minutes from ${ReadingPolicy.MIN_GOAL_MINUTES} to ${ReadingPolicy.MAX_GOAL_MINUTES}."
    }
}
