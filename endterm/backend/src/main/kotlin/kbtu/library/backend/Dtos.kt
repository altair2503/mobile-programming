package kbtu.library.backend

import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable

class ApiException(val status: HttpStatusCode, message: String) : RuntimeException(message)

@Serializable
data class ErrorResponse(val error: String)

enum class ShelfStatus { WANT_TO_READ, CURRENTLY_READING, READ }

// ---- Auth and profile ----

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
    val readingGoal: Int,
    val readThisYear: Int,
    val pagesReadThisYear: Int,
    val currentlyReading: Int,
    val wantToRead: Int,
    val reviewsCount: Int,
)

@Serializable
data class GoalRequest(val goal: Int)

// ---- Books and reviews ----

@Serializable
data class BookDto(
    val id: String,
    val title: String,
    val author: String,
    val genre: String,
    val pages: Int,
    val coverUrl: String? = null,
    val averageRating: Double,
    val ratingsCount: Int,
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
)

@Serializable
data class ReviewDto(
    val id: Long,
    val bookId: String,
    val userId: Long,
    val userName: String,
    val rating: Int,
    val text: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class ReviewRequest(val rating: Int, val text: String = "")

// ---- Shelf ----

@Serializable
data class ShelfEntryDto(
    val bookId: String,
    val bookTitle: String,
    val bookAuthor: String,
    val bookCoverUrl: String? = null,
    val bookPages: Int,
    val status: String,
    val currentPage: Int,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val updatedAt: Long,
)

/** [currentPage] is used only for CURRENTLY_READING; when omitted the saved page is kept. */
@Serializable
data class ShelfRequest(val status: String, val currentPage: Int? = null)
