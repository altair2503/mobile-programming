package kbtu.library.backend

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable

class ApiException(val status: HttpStatusCode, message: String) : RuntimeException(message)

@Serializable
data class ErrorResponse(val error: String)

// ---- Auth ----

@Serializable
data class RegisterRequest(val email: String, val password: String, val name: String)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class UserDto(val id: Long, val email: String, val name: String)

@Serializable
data class AuthResponse(val token: String, val user: UserDto)

@Serializable
data class ProfileDto(
    val user: UserDto,
    val activeLoans: Int,
    val overdueLoans: Int,
    val totalLoans: Int,
)

// ---- Books ----

@Serializable
data class BookDto(
    val id: String,
    val title: String,
    val author: String,
    val genre: String,
    val pages: Int,
    val coverUrl: String? = null,
    val isDigital: Boolean = false,
    val borrowed: Boolean,
    val updatedAt: Long,
)

@Serializable
data class BookRequest(
    val id: String,
    val title: String,
    val author: String,
    val genre: String,
    val pages: Int,
    val coverUrl: String? = null,
    val isDigital: Boolean = false,
)

// ---- Loans ----

@Serializable
data class LoanDto(
    val id: Long,
    val bookId: String,
    val bookTitle: String,
    val borrowedAt: Long,
    val dueAt: Long,
    val returnedAt: Long?,
    val renewCount: Int,
    val borrowerName: String = "",
    val lateDays: Int,
    val overdue: Boolean,
)
