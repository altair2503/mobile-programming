package kbtu.hw2.library.data

import kbtu.hw2.library.data.remote.backend.AuthResponseDto
import kbtu.hw2.library.data.remote.backend.BackendApi
import kbtu.hw2.library.data.remote.backend.LoginRequestDto
import kbtu.hw2.library.data.remote.backend.ProfileDto
import kbtu.hw2.library.data.remote.backend.RegisterRequestDto
import kbtu.hw2.library.data.remote.backend.UserDto
import kbtu.hw2.library.data.remote.backend.backendCall
import kbtu.hw2.library.data.session.SessionStore
import kbtu.hw2.library.domain.CurrentUser
import kbtu.hw2.library.domain.Profile
import kbtu.hw2.library.domain.Session
import kbtu.hw2.library.domain.SessionState
import kotlinx.coroutines.flow.StateFlow

/** Sign-up, sign-in, sign-out and profile against the backend. Owns the session lifecycle. */
class AuthRepository(
    private val api: BackendApi,
    private val sessionStore: SessionStore,
) {
    val state: StateFlow<SessionState> = sessionStore.state

    suspend fun signUp(email: String, password: String, name: String) {
        val response = backendCall { api.register(RegisterRequestDto(email, password, name)) }
        sessionStore.save(response.toSession())
    }

    suspend fun signIn(email: String, password: String) {
        val response = backendCall { api.login(LoginRequestDto(email, password)) }
        sessionStore.save(response.toSession())
    }

    suspend fun signOut() = sessionStore.clear()

    suspend fun loadProfile(): Profile = backendCall { api.profile() }.toDomain()
}

private fun UserDto.toCurrentUser() = CurrentUser(id, email, name)

private fun AuthResponseDto.toSession() = Session(token, user.toCurrentUser())

private fun ProfileDto.toDomain() = Profile(
    user = user.toCurrentUser(),
    activeLoans = activeLoans,
    overdueLoans = overdueLoans,
    totalLoans = totalLoans,
)
