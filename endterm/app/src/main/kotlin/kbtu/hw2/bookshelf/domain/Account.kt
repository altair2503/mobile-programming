package kbtu.hw2.bookshelf.domain

data class CurrentUser(val id: Long, val email: String, val name: String)

data class Session(val token: String, val user: CurrentUser)

data class Profile(
    val user: CurrentUser,
    val readingGoal: Int,
    val readThisYear: Int,
    val pagesReadThisYear: Int,
    val currentlyReading: Int,
    val wantToRead: Int,
    val reviewsCount: Int,
)

/** Role of the current visitor: Guest (browse only) or SignedIn (shelf, reviews, editing). */
sealed interface SessionState {
    data object Loading : SessionState
    data object Guest : SessionState
    data class SignedIn(val session: Session) : SessionState
}
