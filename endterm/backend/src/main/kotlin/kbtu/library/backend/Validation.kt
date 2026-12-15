package kbtu.library.backend

import io.ktor.http.HttpStatusCode

// Limits shared with the Android app's forms; keep them in sync with BookLimits / AccountLimits there.
const val GOAL_MIN = 1
const val GOAL_MAX = 365
const val RATING_MIN = 1
const val RATING_MAX = 5
const val MAX_REVIEW_TEXT = 2000
const val MAX_NAME = 100
const val MAX_EMAIL = 255
// bcrypt only uses the first 72 bytes, so longer passwords are rejected.
const val PASSWORD_MIN = 6
const val PASSWORD_MAX = 72
const val MAX_BOOK_TEXT = 200
const val MAX_GENRE_TEXT = 200
const val MAX_COVER_URL = 500
const val PAGES_MIN = 1
const val PAGES_MAX = 10_000

private const val BOOK_ID_MIN = 3
private const val BOOK_ID_MAX = 64

private val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
private val BOOK_ID_PATTERN = Regex("^[A-Za-z0-9_-]{$BOOK_ID_MIN,$BOOK_ID_MAX}$")

private fun invalid(message: String): Nothing =
    throw ApiException(HttpStatusCode.UnprocessableEntity, message)

fun validateEmail(email: String) {
    if (email.length > MAX_EMAIL || !EMAIL_PATTERN.matches(email)) invalid("Invalid email")
}

fun validatePassword(password: String) {
    if (password.length !in PASSWORD_MIN..PASSWORD_MAX) {
        invalid("Password must be $PASSWORD_MIN-$PASSWORD_MAX characters")
    }
}

fun validateName(name: String) {
    if (name.isEmpty() || name.length > MAX_NAME) invalid("Name must be 1-$MAX_NAME characters")
}

fun validateGoal(goal: Int) {
    if (goal !in GOAL_MIN..GOAL_MAX) invalid("Goal must be between $GOAL_MIN and $GOAL_MAX books")
}

fun validateReview(rating: Int, text: String) {
    if (rating !in RATING_MIN..RATING_MAX) invalid("Rating must be between $RATING_MIN and $RATING_MAX")
    if (text.length > MAX_REVIEW_TEXT) invalid("Review must be at most $MAX_REVIEW_TEXT characters")
}

fun BookRequest.validate() {
    if (!BOOK_ID_PATTERN.matches(id)) {
        invalid("Book id must be $BOOK_ID_MIN-$BOOK_ID_MAX characters: letters, digits, _ or -")
    }
    if (title.isBlank() || title.length > MAX_BOOK_TEXT) invalid("Title must be 1-$MAX_BOOK_TEXT characters")
    if (author.isBlank() || author.length > MAX_BOOK_TEXT) invalid("Author must be 1-$MAX_BOOK_TEXT characters")
    if (genre.isBlank() || genre.length > MAX_GENRE_TEXT) invalid("Genre must be 1-$MAX_GENRE_TEXT characters")
    if (pages !in PAGES_MIN..PAGES_MAX) invalid("Pages must be between $PAGES_MIN and $PAGES_MAX")
    if (coverUrl != null && coverUrl.length > MAX_COVER_URL) invalid("Cover URL is too long")
}
