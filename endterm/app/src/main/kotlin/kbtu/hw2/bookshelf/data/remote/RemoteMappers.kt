package kbtu.hw2.bookshelf.data.remote

import kbtu.hw2.bookshelf.data.remote.dto.BookDocDto
import kbtu.hw2.bookshelf.domain.Book
import kbtu.hw2.bookshelf.domain.BookLimits

private const val MAX_GENRES_FROM_SEARCH = 3
private const val UNKNOWN_AUTHOR = "Unknown author"
private const val DEFAULT_GENRE = "General"
private const val COVER_URL_TEMPLATE = "https://covers.openlibrary.org/b/id/%d-M.jpg"

/**
 * Maps an Open Library item to a [Book]. Returns null when the title or the page count is missing,
 * because shelves track progress in pages.
 */
internal fun BookDocDto.toDomain(): Book? {
    val id = key?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: return null
    val title = title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val pages = pagesMedian?.takeIf { it in 1..BookLimits.PAGES_MAX } ?: return null
    val genres = subjects.orEmpty()
        .map { it.trim() }
        .filter { it.isNotEmpty() && it.length <= BookLimits.GENRE_MAX }
        .distinct()
        .take(MAX_GENRES_FROM_SEARCH)
        .toSet()
        .ifEmpty { setOf(DEFAULT_GENRE) }
    return Book(
        id = id,
        title = title.take(BookLimits.TITLE_MAX),
        author = authorNames?.firstOrNull()?.trim()?.take(BookLimits.AUTHOR_MAX) ?: UNKNOWN_AUTHOR,
        genres = genres,
        pages = pages,
        coverUrl = coverId?.let { COVER_URL_TEMPLATE.format(it) },
    )
}
