package kbtu.hw2.bookshelf.domain

/** Limits for book fields. Used by the form, the Open Library mapper and the book id rules. */
object BookLimits {
    const val ID_MIN = 3
    const val ID_MAX = 64
    const val TITLE_MAX = 120
    const val AUTHOR_MAX = 80
    const val GENRE_MAX = 30
    const val MAX_GENRES = 5
    const val COVER_URL_MAX = 500
    const val PAGES_MAX = 10_000
}

/** Book as shown in the UI. Ratings are aggregated by the backend from all reviews. */
data class Book(
    val id: String,
    val title: String,
    val author: String,
    val genres: Set<String>,
    val pages: Int,
    val coverUrl: String? = null,
    val averageRating: Double = 0.0,
    val ratingsCount: Int = 0,
)

/** A review of a book by any user. */
data class Review(
    val id: Long,
    val bookId: String,
    val userId: Long,
    val userName: String,
    val rating: Int,
    val text: String,
    val createdAt: Long,
    val updatedAt: Long,
)
