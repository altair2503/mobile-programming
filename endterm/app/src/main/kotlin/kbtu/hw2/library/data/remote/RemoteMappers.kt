package kbtu.hw2.library.data.remote

import kbtu.hw2.library.data.remote.dto.BookDocDto
import kbtu.hw2.library.domain.Book
import kbtu.hw2.library.ui.form.BookFormValidator

/** Maps an API item to a [Book]; returns null when required fields are missing. */
internal fun BookDocDto.toDomain(): Book? {
    val id = key?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: return null
    val title = title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val genres = subjects.orEmpty()
        .map { it.trim() }
        .filter { it.isNotEmpty() && it.length <= BookFormValidator.GENRE_MAX }
        .distinct()
        .take(3)
        .toSet()
        .ifEmpty { setOf("General") }
    val pages = pagesMedian?.coerceIn(1, BookFormValidator.PAGES_MAX)
    return Book(
        id = id,
        title = title.take(BookFormValidator.TITLE_MAX),
        author = authorNames?.firstOrNull()?.trim()?.take(BookFormValidator.AUTHOR_MAX)
            ?: "Unknown author",
        genres = genres,
        pages = pages ?: 0,
        isDigital = pages == null,
        available = true,
        coverUrl = coverId?.let { "https://covers.openlibrary.org/b/id/$it-M.jpg" },
    )
}
