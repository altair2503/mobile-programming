package kbtu.hw2.library.data.remote.backend

import kbtu.hw2.library.data.local.BookEntity
import kbtu.hw2.library.data.local.LoanEntity
import kbtu.hw2.library.domain.Book

internal fun BookDto.toEntity(syncedAt: Long) = BookEntity(
    id = id,
    title = title,
    author = author,
    genres = genre,
    pages = pages,
    isDigital = isDigital,
    coverUrl = coverUrl,
    borrowed = borrowed,
    syncedAt = syncedAt,
)

internal fun LoanDto.toEntity(syncedAt: Long) = LoanEntity(
    id = id,
    bookId = bookId,
    borrowerName = borrowerName,
    borrowedAt = borrowedAt,
    dueAt = dueAt,
    returnedAt = returnedAt,
    renewCount = renewCount,
    syncedAt = syncedAt,
)

internal fun Book.toRequest() = BookRequestDto(
    id = id,
    title = title,
    author = author,
    genre = genres.sorted().joinToString(","),
    pages = if (isDigital) 0 else pages,
    coverUrl = coverUrl,
    isDigital = isDigital,
)
