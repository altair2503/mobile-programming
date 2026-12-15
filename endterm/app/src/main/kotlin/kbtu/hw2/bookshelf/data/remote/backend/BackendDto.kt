package kbtu.hw2.bookshelf.data.remote.backend

data class RegisterRequestDto(val email: String, val password: String, val name: String)

data class LoginRequestDto(val email: String, val password: String)

data class UserDto(val id: Long, val email: String, val name: String)

data class AuthResponseDto(val token: String, val user: UserDto)

data class ProfileDto(
    val user: UserDto,
    val readingGoal: Int = 0,
    val readThisYear: Int = 0,
    val pagesReadThisYear: Int = 0,
    val currentlyReading: Int = 0,
    val wantToRead: Int = 0,
    val reviewsCount: Int = 0,
)

data class GoalRequestDto(val goal: Int)

data class BookDto(
    val id: String,
    val title: String,
    val author: String,
    val genre: String,
    val pages: Int,
    val coverUrl: String? = null,
    val averageRating: Double = 0.0,
    val ratingsCount: Int = 0,
    val updatedAt: Long = 0L,
)

data class BookRequestDto(
    val id: String,
    val title: String,
    val author: String,
    val genre: String,
    val pages: Int,
    val coverUrl: String? = null,
)

data class ReviewDto(
    val id: Long,
    val bookId: String,
    val userId: Long,
    val userName: String = "",
    val rating: Int,
    val text: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

data class ReviewRequestDto(val rating: Int, val text: String)

data class ShelfEntryDto(
    val bookId: String,
    val bookTitle: String = "",
    val bookAuthor: String = "",
    val bookCoverUrl: String? = null,
    val bookPages: Int = 0,
    val status: String,
    val currentPage: Int = 0,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val updatedAt: Long = 0L,
)

data class ShelfRequestDto(val status: String, val currentPage: Int? = null)

/** Error body returned by the backend: {"error": "..."}. */
data class ErrorDto(val error: String? = null)
