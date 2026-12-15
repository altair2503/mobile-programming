package kbtu.hw2.library.domain

data class CurrentUser(val id: Long, val email: String, val name: String)

data class Session(val token: String, val user: CurrentUser)

data class Profile(
    val user: CurrentUser,
    val activeLoans: Int,
    val overdueLoans: Int,
    val totalLoans: Int,
)

/** Role of the current visitor: Guest (browse only) or SignedIn (full access). */
sealed interface SessionState {
    data object Loading : SessionState
    data object Guest : SessionState
    data class SignedIn(val session: Session) : SessionState
}
