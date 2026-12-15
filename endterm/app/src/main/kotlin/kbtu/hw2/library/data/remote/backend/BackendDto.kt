package kbtu.hw2.library.data.remote.backend

data class RegisterRequestDto(val email: String, val password: String, val name: String)

data class LoginRequestDto(val email: String, val password: String)

data class UserDto(val id: Long, val email: String, val name: String)

data class AuthResponseDto(val token: String, val user: UserDto)

data class ProfileDto(
    val user: UserDto,
    val activeLoans: Int,
    val overdueLoans: Int,
    val totalLoans: Int,
)

data class BookDto(
    val id: String,
    val title: String,
    val author: String,
    val genre: String,
    val pages: Int,
    val coverUrl: String? = null,
    val isDigital: Boolean = false,
    val borrowed: Boolean = false,
    val updatedAt: Long = 0L,
)

data class BookRequestDto(
    val id: String,
    val title: String,
    val author: String,
    val genre: String,
    val pages: Int,
    val coverUrl: String? = null,
    val isDigital: Boolean = false,
)

data class LoanDto(
    val id: Long,
    val bookId: String,
    val borrowerName: String = "",
    val borrowedAt: Long,
    val dueAt: Long,
    val returnedAt: Long? = null,
    val renewCount: Int = 0,
)

/** Error body returned by the backend: {"error": "..."}. */
data class ErrorDto(val error: String? = null)
