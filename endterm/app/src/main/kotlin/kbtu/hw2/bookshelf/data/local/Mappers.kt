package kbtu.hw2.bookshelf.data.local

import kbtu.hw2.bookshelf.domain.Book
import kbtu.hw2.bookshelf.domain.Review
import kbtu.hw2.bookshelf.domain.ShelfEntry
import kbtu.hw2.bookshelf.domain.ShelfStatus

internal fun BookEntity.toDomain(): Book = Book(
    id = id,
    title = title,
    author = author,
    genres = genres.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
    pages = pages,
    coverUrl = coverUrl,
    averageRating = averageRating,
    ratingsCount = ratingsCount,
)

internal fun ShelfWithBook.toDomain(): ShelfEntry = ShelfEntry(
    bookId = entry.bookId,
    bookTitle = bookTitle,
    bookAuthor = bookAuthor,
    bookCoverUrl = bookCoverUrl,
    bookPages = bookPages,
    status = ShelfStatus.valueOf(entry.status),
    currentPage = entry.currentPage,
    startedAt = entry.startedAt,
    finishedAt = entry.finishedAt,
    updatedAt = entry.updatedAt,
)

internal fun ReviewEntity.toDomain(): Review = Review(
    id = id,
    bookId = bookId,
    userId = userId,
    userName = userName,
    rating = rating,
    text = text,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
