package kbtu.hw2.bookshelf.ui.detail

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kbtu.hw2.bookshelf.data.AuthRepository
import kbtu.hw2.bookshelf.data.BookshelfRepository
import kbtu.hw2.bookshelf.data.timer.ReadingTimerStore
import kbtu.hw2.bookshelf.domain.Book
import kbtu.hw2.bookshelf.domain.BusinessRuleException
import kbtu.hw2.bookshelf.domain.ReadingPolicy
import kbtu.hw2.bookshelf.domain.ReadingTimer
import kbtu.hw2.bookshelf.domain.ReadingTimerRules
import kbtu.hw2.bookshelf.domain.Review
import kbtu.hw2.bookshelf.domain.SessionState
import kbtu.hw2.bookshelf.domain.ShelfEntry
import kbtu.hw2.bookshelf.domain.ShelfStatus
import kbtu.hw2.bookshelf.domain.TimerPhase
import kbtu.hw2.bookshelf.domain.TimerView
import kbtu.hw2.bookshelf.notifications.ReadingNotifications
import kbtu.hw2.bookshelf.ui.common.EventfulViewModel
import kbtu.hw2.bookshelf.ui.common.UiEvent
import kbtu.hw2.bookshelf.ui.navigation.Routes
import kbtu.hw2.bookshelf.work.ReadingTimerWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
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

    // ---- Reading timer ----

    private val timerStore = ReadingTimerStore(appContext)

    /** Timer state. Null when this book has no timer. */
    private val timer = MutableStateFlow<ReadingTimer?>(null)

    /** Current time. Refreshed every second while the timer runs, so the display counts down. */
    private val now = MutableStateFlow(System.currentTimeMillis())

    private var tickJob: Job? = null

    /** What the timer card shows. Null when this book has no timer. */
    val timerView: StateFlow<TimerView?> = combine(timer, now) { current, time ->
        current?.let { TimerView(it.phase, it.remainingAt(time), it.totalMillis) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            try {
                repository.refreshReviews(bookId)
            } catch (e: Exception) {
                emit(UiEvent.Message("Showing saved reviews. ${e.message}"))
            }
        }
    }

    init {
        // Restores the timer saved before the screen was closed. If it ran out in the meantime, it is finished.
        timerStore.load(bookId)?.let { saved ->
            val settled = ReadingTimerRules.settle(saved, System.currentTimeMillis())
            timer.value = settled
            if (settled != saved) timerStore.save(bookId, settled)
            updateTicker()
        }
    }

    // ---- Shelf and reviews ----

    fun setShelf(status: ShelfStatus) = perform {
        repository.setShelf(bookId, status)
        // A timer only makes sense while the book is being read.
        if (status != ShelfStatus.CURRENTLY_READING) commit(null)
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
        commit(null)
        "Removed from shelf."
    }

    fun onGoalInputChange(text: String) {
        goalInput.value = text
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
        commit(null)
        emit(UiEvent.NavigateBack)
        "Book deleted."
    }

    // ---- Timer actions ----

    /** Creates a new timer from the minutes typed in the goal field and starts it. */
    fun scheduleReadingGoal() = perform {
        val minutes = ReadingPolicy.parseGoalMinutes(goalInput.value)
            ?: throw BusinessRuleException(GOAL_ERROR)
        if (uiState.value.book == null) throw BusinessRuleException("Book not found.")
        val started = ReadingTimerRules.start(
            ReadingTimerRules.newTimer(minutes),
            System.currentTimeMillis(),
        )
        commit(started)
        if (ReadingNotifications.canNotify(appContext)) {
            "Timer started: $minutes min."
        } else {
            "Timer started: $minutes min, but notifications are disabled."
        }
    }

    /** Starts again from the full duration (from Idle or after the time is up). */
    fun startTimer() = changeTimer { ReadingTimerRules.start(it, System.currentTimeMillis()) }

    fun pauseTimer() = changeTimer { ReadingTimerRules.pause(it, System.currentTimeMillis()) }

    fun resumeTimer() = changeTimer { ReadingTimerRules.resume(it, System.currentTimeMillis()) }

    /** Returns to the full duration without running. */
    fun resetTimer() = changeTimer { ReadingTimerRules.reset(it) }

    fun addFiveMinutes() = changeTimer { ReadingTimerRules.addFiveMinutes(it) }

    /** Removes the timer completely. The goal field appears again. */
    fun closeTimer() = commit(null)

    /**
     * Applies [transform] to the current timer. An expired timer is settled first,
     * so pause or resume always act on the real state.
     */
    private fun changeTimer(transform: (ReadingTimer) -> ReadingTimer) {
        val current = timer.value ?: return
        val settled = ReadingTimerRules.settle(current, System.currentTimeMillis())
        val next = transform(settled)
        if (next != current) commit(next)
    }

    /** Saves a new timer state and updates the background notification and the ticker. */
    private fun commit(next: ReadingTimer?) {
        val nowMillis = System.currentTimeMillis()
        timer.value = next
        now.value = nowMillis
        if (next == null) {
            timerStore.clear(bookId)
            ReadingTimerWorker.cancel(appContext, bookId)
        } else {
            timerStore.save(bookId, next)
            if (next.phase == TimerPhase.RUNNING) {
                ReadingTimerWorker.schedule(
                    appContext,
                    bookId,
                    uiState.value.book?.title ?: "Book",
                    next.endsAtMillis - nowMillis,
                )
            } else {
                ReadingTimerWorker.cancel(appContext, bookId)
            }
        }
        updateTicker()
    }

    /** Updates [now] every second while the timer runs, and finishes the timer when time is up. */
    private fun updateTicker() {
        tickJob?.cancel()
        tickJob = null
        if (timer.value?.phase != TimerPhase.RUNNING) return
        tickJob = viewModelScope.launch {
            while (isActive) {
                val time = System.currentTimeMillis()
                now.value = time
                val current = timer.value ?: break
                val settled = ReadingTimerRules.settle(current, time)
                if (settled != current) {
                    commit(settled)
                    break
                }
                delay(TICK_MILLIS)
            }
        }
    }

    companion object {
        /** Shown inline under the goal field and as feedback when the minutes are invalid. */
        val GOAL_ERROR = "Enter a whole number of minutes from ${ReadingPolicy.MIN_GOAL_MINUTES} to ${ReadingPolicy.MAX_GOAL_MINUTES}."

        private const val TICK_MILLIS = 1_000L
    }
}
