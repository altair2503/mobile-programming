package kbtu.hw2.bookshelf.data

import kbtu.hw2.bookshelf.data.remote.backend.AuthResponseDto
import kbtu.hw2.bookshelf.data.remote.backend.BackendApi
import kbtu.hw2.bookshelf.data.remote.backend.GoalRequestDto
import kbtu.hw2.bookshelf.data.remote.backend.LoginRequestDto
import kbtu.hw2.bookshelf.data.remote.backend.RegisterRequestDto
import kbtu.hw2.bookshelf.data.remote.backend.UserDto
import kbtu.hw2.bookshelf.data.remote.backend.backendCall
import kbtu.hw2.bookshelf.data.remote.backend.toDomain
import kbtu.hw2.bookshelf.data.session.SessionStore
import kbtu.hw2.bookshelf.domain.CurrentUser
import kbtu.hw2.bookshelf.domain.Profile
import kbtu.hw2.bookshelf.domain.Session
import kbtu.hw2.bookshelf.domain.SessionState
import kotlinx.coroutines.flow.StateFlow

/** Sign-up, sign-in, sign-out, profile and reading goal against the backend. Owns the session lifecycle. */
class AuthRepository(
    private val api: BackendApi,
    private val sessionStore: SessionStore,
    private val bookshelf: BookshelfRepository,
) {
    val state: StateFlow<SessionState> = sessionStore.state

    suspend fun signUp(email: String, password: String, name: String) {
        val response = backendCall { api.register(RegisterRequestDto(email, password, name)) }
        startSession(response.toSession())
    }

    suspend fun signIn(email: String, password: String) {
        val response = backendCall { api.login(LoginRequestDto(email, password)) }
        startSession(response.toSession())
    }

    suspend fun signOut() {
        bookshelf.clearShelfCache()
        sessionStore.clear()
    }

    /** The cached shelf belongs to the previous account (if any), so it is dropped before the new session starts. */
    private suspend fun startSession(session: Session) {
        bookshelf.clearShelfCache()
        sessionStore.save(session)
    }

    suspend fun loadProfile(): Profile = backendCall { api.profile() }.toDomain()

    suspend fun setReadingGoal(goal: Int): Profile =
        backendCall { api.setReadingGoal(GoalRequestDto(goal)) }.toDomain()
}

private fun UserDto.toCurrentUser() = CurrentUser(id, email, name)

private fun AuthResponseDto.toSession() = Session(token, user.toCurrentUser())
